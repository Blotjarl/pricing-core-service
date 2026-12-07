package com.marshall.pricing_core_service.Controller;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import tools.jackson.databind.ObjectMapper;
import com.marshall.pricing_core_service.domain.Actor;
import com.marshall.pricing_core_service.domain.EntityStatus;
import com.marshall.pricing_core_service.domain.Price;
import com.marshall.pricing_core_service.domain.Product;
import com.marshall.pricing_core_service.domain.Store;
import com.marshall.pricing_core_service.dto.CreatePriceRequest;
import com.marshall.pricing_core_service.repository.PriceRepository;
import com.marshall.pricing_core_service.repository.ProductRepository;
import com.marshall.pricing_core_service.repository.StoreRepository;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class PriceControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private PriceRepository priceRepository;

    private UUID productId;
    private UUID storeId;

    // Runs before every test, against the fresh, empty Testcontainers
    // database -- Price has FK columns to Product/Store, so both have to
    // exist before any Price row can be inserted.
    @BeforeEach
    void seedProductAndStore() {
        productId = productRepository.save(
                new Product("ABC123", "Test Product", new BigDecimal("5.00"), EntityStatus.ACTIVE))
                .getId();
        storeId = storeRepository.save(
                new Store("001", "Test Store", EntityStatus.ACTIVE))
                .getId();
    }

    // Call from within a test to seed a Price row for the ABC123/001
    // product+store seeded above. Times are relative to Instant.now()
    // rather than hardcoded calendar dates, so "currently active" stays
    // true no matter when the test suite actually runs (local machine
    // today, or a CI run months from now).
    private Price seedPrice(BigDecimal price, Instant effectiveFrom, Instant effectiveTo, Actor actor) {
        return priceRepository.save(
                new Price(productId, storeId, price, new BigDecimal("5.00"), effectiveFrom, effectiveTo, actor));
    }

    /*Tests for createPrice:
    1. happy path
    2. invalid sku (product not found)
    3. invalid storeNumber (store not found)
    4. invalid actor (not a real enum value) -- 400 from JSON deserialization,
       not one of our own exceptions
    5. new price's window overlaps an existing price on the effectiveFrom side
    6. new price's window overlaps an existing price on the effectiveTo side
    7. invalid body -- missing a required field, or price fails @Positive
       (a @Valid failure, distinct from 2/3's business-lookup failures)
    */
    @Test
    void createPrice_usingHappyPath() throws Exception {
        CreatePriceRequest request = new CreatePriceRequest(
                "ABC123", "001", new BigDecimal("9.99"), Actor.MERCHANT,
                Instant.now().plus(Duration.ofDays(60)),
                Instant.now().plus(Duration.ofDays(90)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(9.99));
    }

    @Test
    void createPrice_usingInvalidSku() throws Exception {
        CreatePriceRequest request = new CreatePriceRequest(
                "ZZZ123", "001", new BigDecimal("9.99"), Actor.MERCHANT,
                Instant.now().plus(Duration.ofDays(60)),
                Instant.now().plus(Duration.ofDays(90)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createPrice_usingInvalidStoreNumber() throws Exception {
        CreatePriceRequest request = new CreatePriceRequest(
                "ABC123", "999", new BigDecimal("9.99"), Actor.MERCHANT,
                Instant.now().plus(Duration.ofDays(60)),
                Instant.now().plus(Duration.ofDays(90)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void createPrice_usingInvalidActor() throws Exception {
        // Actor is a real Java enum, so an invalid value can't be expressed
        // through CreatePriceRequest's constructor -- this one needs raw JSON.
        String invalidActorJson = """
                {
                  "sku": "ABC123",
                  "storeNumber": "001",
                  "price": 5.00,
                  "actor": "NOT_A_REAL_ACTOR",
                  "effectiveFrom": "%s",
                  "effectiveTo": "%s"
                }
                """.formatted(
                        Instant.now().plus(Duration.ofDays(60)),
                        Instant.now().plus(Duration.ofDays(90)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidActorJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createPrice_overlapsExistingOnEffectiveFromSide() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(10)),
                Instant.now().plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        CreatePriceRequest request = new CreatePriceRequest(
                "ABC123", "001", new BigDecimal("7.00"), Actor.MERCHANT,
                Instant.now().plus(Duration.ofDays(5)),
                Instant.now().plus(Duration.ofDays(20)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void createPrice_overlapsExistingOnEffectiveToSide() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(10)),
                Instant.now().plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        CreatePriceRequest request = new CreatePriceRequest(
                "ABC123", "001", new BigDecimal("7.00"), Actor.MERCHANT,
                Instant.now().minus(Duration.ofDays(20)),
                Instant.now().minus(Duration.ofDays(5)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void createPrice_usingInvalidBody() throws Exception {
        CreatePriceRequest request = new CreatePriceRequest(
                "ABC123", "001", new BigDecimal("-5.00"), Actor.MERCHANT,
                Instant.now().plus(Duration.ofDays(60)),
                Instant.now().plus(Duration.ofDays(90)));

        mockMvc.perform(post("/api/v1/prices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    /*Tests for findCurrentPriceBySkuAndOrStoreNumber:
    1. by sku and storeNumber
    2. by sku only
    3. by storeNumber only
    4. nonexisting sku
    5. nonexisting storeNumber
    6. nonexisting sku and storeNumber
    7. no params at all -- returns every currently active price, unfiltered
    8. valid sku/storeNumber, but nothing currently active right now (only
       historic or future-dated) -- 200 with an empty list, not an error
    */
    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingGoodSkuAndStoreNumber() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(get("/api/v1/prices/current")
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].price").value(5.00));
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingGoodSkuOnly() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/current")
                .param("sku", "ABC123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingGoodStoreNumberOnly() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID productId2 = productRepository.save(
                new Product("XYZ123", "Test Product 2", new BigDecimal("4.00"), EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId2, storeId, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/current")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingNonExistingSkuOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/current")
                .param("sku", "ZZZ123"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingNonExistingStoreNumberOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/current")
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingNonExistingSkuAndStoreNumber() throws Exception {
        mockMvc.perform(get("/api/v1/prices/current")
                .param("sku", "ZZZ123")
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingNoParams() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findCurrentPriceBySkuAndOrStoreNumber_usingValidKeyWithNothingCurrentlyActive() throws Exception {
        // Fully expired -- no currently active row for this sku/storeNumber.
        priceRepository.save(new Price(productId, storeId, new BigDecimal("4.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/current")
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    /*Tests for findPriceHistoryBySkuAndOrStoreNumber:
    Same as findCurrentPriceBySkuAndOrStoreNumber's 1-7 above. No case 8 --
    history isn't time-filtered -- but add: a sku/storeNumber pair that
    exists with zero price rows at all still returns 200 with an empty
    list, not an error.
    */
    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingGoodSkuAndStoreNumber() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(get("/api/v1/prices/history")
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].price").value(5.00));
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingGoodSkuOnly() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/history")
                .param("sku", "ABC123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingGoodStoreNumberOnly() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID productId2 = productRepository.save(
                new Product("XYZ123", "Test Product 2", new BigDecimal("4.00"), EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId2, storeId, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/history")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingNonExistingSkuOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/history")
                .param("sku", "ZZZ123"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingNonExistingStoreNumberOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/history")
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingNonExistingSkuAndStoreNumber() throws Exception {
        mockMvc.perform(get("/api/v1/prices/history")
                .param("sku", "ZZZ123")
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingNoParams() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceHistoryBySkuAndOrStoreNumber_usingValidKeyWithZeroPriceRows() throws Exception {
        // No seedPrice call at all -- ABC123/001 exist (from @BeforeEach) but
        // have never had a single Price row.
        mockMvc.perform(get("/api/v1/prices/history")
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    /*Tests for findPriceAtPointInTimeBySkuAndOrStoreNumber:
    Same as history's cases above, plus:
    1. valid searchTime landing inside a real price's window -- returns it
    2. searchTime missing entirely -- 400
    3. searchTime present but not a parseable instant -- 400
    4. searchTime outside every price's window -- 200 with an empty list
    */
    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingGoodSkuAndStoreNumber() throws Exception {
        Instant searchTime = Instant.now();
        seedPrice(new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", searchTime.toString())
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].price").value(5.00));
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingGoodSkuOnly() throws Exception {
        Instant searchTime = Instant.now();
        seedPrice(new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", searchTime.toString())
                .param("sku", "ABC123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingGoodStoreNumberOnly() throws Exception {
        Instant searchTime = Instant.now();
        seedPrice(new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        UUID productId2 = productRepository.save(
                new Product("XYZ123", "Test Product 2", new BigDecimal("4.00"), EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId2, storeId, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", searchTime.toString())
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingNonExistingSkuOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", Instant.now().toString())
                .param("sku", "ZZZ123"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingNonExistingStoreNumberOnly() throws Exception {
        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", Instant.now().toString())
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingNonExistingSkuAndStoreNumber() throws Exception {
        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", Instant.now().toString())
                .param("sku", "ZZZ123")
                .param("storeNumber", "999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingSearchTimeOnly() throws Exception {
        Instant searchTime = Instant.now();
        seedPrice(new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT);

        UUID storeId2 = storeRepository.save(
                new Store("002", "Test Store 2", EntityStatus.ACTIVE))
                .getId();
        priceRepository.save(new Price(productId, storeId2, new BigDecimal("6.00"),
                new BigDecimal("5.00"),
                searchTime.minus(Duration.ofDays(10)),
                searchTime.plus(Duration.ofDays(10)),
                Actor.MERCHANT));

        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", searchTime.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].price", containsInAnyOrder(5.00, 6.00)));
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingValidKeyOutsideEveryWindow() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", Instant.now().toString())
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingMissingSearchTime() throws Exception {
        mockMvc.perform(get("/api/v1/prices/time"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findPriceAtPointInTimeBySkuAndOrStoreNumber_usingUnparseableSearchTime() throws Exception {
        mockMvc.perform(get("/api/v1/prices/time")
                .param("searchTime", "not-a-real-time"))
                .andExpect(status().isBadRequest());
    }

    /*Tests for changeCurrentPriceBySkuAndStoreNumber (pricechange):
    1. happy path -- price actually changes
    2. submitted price equals the current price (still succeeds)
    3. invalid sku
    4. invalid storeNumber
    5. valid sku/storeNumber, but nothing currently active right now -- 404
    6. price param missing entirely -- 400
    7. price zero or negative -- 400 (@Positive)
    */
    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingHappyPath() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "001")
                .param("price", "7.50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(7.50));
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingSamePrice() throws Exception {
        seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "001")
                .param("price", "5.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(5.00));
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingInvalidSku() throws Exception {
        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ZZZ123")
                .param("storeNumber", "001")
                .param("price", "7.50"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingInvalidStoreNumber() throws Exception {
        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "999")
                .param("price", "7.50"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingNoCurrentlyActivePrice() throws Exception {
        priceRepository.save(new Price(productId, storeId, new BigDecimal("4.00"),
                new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT));

        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "001")
                .param("price", "7.50"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingMissingPrice() throws Exception {
        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "001"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changeCurrentPriceBySkuAndStoreNumber_usingNegativePrice() throws Exception {
        mockMvc.perform(post("/api/v1/prices/pricechange")
                .param("sku", "ABC123")
                .param("storeNumber", "001")
                .param("price", "-5.00"))
                .andExpect(status().isBadRequest());
    }

    /*Tests for changePriceIntervalById (intervalchange):
    1. both newEffectiveFrom and newEffectiveTo omitted -- 400
    2. unknown priceId -- 404
    3. target price already fully expired (effectiveTo passed) -- 409
    4. newEffectiveFrom given, but that price already started
       (effectiveFrom in the past) -- 409
    5. newEffectiveTo earlier than effectiveFrom -- currently unguarded;
       this test documents today's real behavior rather than a confirmed
       rule, pending a decision on whether to add a check
    6. happy path -- extend effectiveTo on a currently active price
    7. happy path -- move newEffectiveFrom on a not-yet-started (future)
       price
    8. happy path -- both newEffectiveFrom and newEffectiveTo given together
    9. regression test for the stale-cache bug (D43) -- the response body
       itself reflects the new value immediately, not the pre-update one
    */
    @Test
    void changePriceIntervalById_usingBothFieldsOmitted() throws Exception {
        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePriceIntervalById_usingUnknownPriceId() throws Exception {
        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", UUID.randomUUID().toString())
                .param("newEffectiveTo", Instant.now().plus(Duration.ofDays(60)).toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void changePriceIntervalById_usingAlreadyExpiredPrice() throws Exception {
        Price expired = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", expired.getId().toString())
                .param("newEffectiveTo", Instant.now().plus(Duration.ofDays(10)).toString()))
                .andExpect(status().isConflict());
    }

    @Test
    void changePriceIntervalById_usingNewEffectiveFromOnAlreadyStartedPrice() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", active.getId().toString())
                .param("newEffectiveFrom", Instant.now().minus(Duration.ofDays(5)).toString()))
                .andExpect(status().isConflict());
    }

    // There's no app-level check against this, but it's not actually a gap:
    // the UPDATE recomputes tstzrange(effective_from, effective_to) for
    // D36's GiST exclusion constraint, and Postgres itself rejects a range
    // whose upper bound is before its lower bound. That surfaces through the
    // same DataIntegrityViolationException handler as a normal overlap, so
    // it 409s -- with the generic "overlapping" message, even though an
    // invalid range is a different problem than an actual overlap.
    @Test
    void changePriceIntervalById_usingNewEffectiveToEarlierThanEffectiveFrom() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", active.getId().toString())
                .param("newEffectiveTo", Instant.now().minus(Duration.ofDays(10)).toString()))
                .andExpect(status().isConflict());
    }

    @Test
    void changePriceIntervalById_usingHappyPathExtendEffectiveToOnActivePrice() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", active.getId().toString())
                .param("newEffectiveTo", Instant.now().plus(Duration.ofDays(60)).toString()))
                .andExpect(status().isOk());
    }

    @Test
    void changePriceIntervalById_usingHappyPathMoveEffectiveFromOnFuturePrice() throws Exception {
        Price future = priceRepository.save(new Price(productId, storeId, new BigDecimal("5.00"),
                new BigDecimal("5.00"),
                Instant.now().plus(Duration.ofDays(10)),
                Instant.now().plus(Duration.ofDays(40)),
                Actor.MERCHANT));

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", future.getId().toString())
                .param("newEffectiveFrom", Instant.now().plus(Duration.ofDays(5)).toString()))
                .andExpect(status().isOk());
    }

    @Test
    void changePriceIntervalById_usingHappyPathBothFieldsTogether() throws Exception {
        Price future = priceRepository.save(new Price(productId, storeId, new BigDecimal("5.00"),
                new BigDecimal("5.00"),
                Instant.now().plus(Duration.ofDays(10)),
                Instant.now().plus(Duration.ofDays(40)),
                Actor.MERCHANT));

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", future.getId().toString())
                .param("newEffectiveFrom", Instant.now().plus(Duration.ofDays(5)).toString())
                .param("newEffectiveTo", Instant.now().plus(Duration.ofDays(50)).toString()))
                .andExpect(status().isOk());
    }

    @Test
    void changePriceIntervalById_regressionTestForStaleCacheBug() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);
        String oldEffectiveTo = active.getEffectiveTo().toString();

        mockMvc.perform(post("/api/v1/prices/intervalchange")
                .param("priceId", active.getId().toString())
                .param("newEffectiveTo", Instant.now().plus(Duration.ofDays(90)).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectiveTo", not(equalTo(oldEffectiveTo))));
    }

    /*Tests for deleteNonPastPriceById:
    1. priceId missing entirely -- 400
    2. unknown priceId -- 404
    3. delete the one fully-expired price -- 409
    4. delete a future-dated price -- 204 (D42's intentional allowance)
    5. delete a currently-active price -- 204 (D42's intentional allowance)
    6. delete that same id again after it's already gone -- 404, confirms
       the row-count check actually drives the response rather than
       always succeeding
    */
    // YOUR TURN: priceId missing entirely -- expect 400. No seeding needed --
    // just DELETE /api/v1/prices with no priceId param and assert
    // isBadRequest().
    @Test
    void deleteNonPastPriceById_usingMissingPriceId() throws Exception {
        mockMvc.perform(delete("/api/v1/prices"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteNonPastPriceById_usingUnknownPriceId() throws Exception {
        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteNonPastPriceById_usingExpiredPrice() throws Exception {
        Price expired = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(60)),
                Instant.now().minus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", expired.getId().toString()))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteNonPastPriceById_usingFutureDatedPrice() throws Exception {
        Price future = priceRepository.save(new Price(productId, storeId, new BigDecimal("5.00"),
                new BigDecimal("5.00"),
                Instant.now().plus(Duration.ofDays(10)),
                Instant.now().plus(Duration.ofDays(40)),
                Actor.MERCHANT));

        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", future.getId().toString()))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteNonPastPriceById_usingCurrentlyActivePrice() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", active.getId().toString()))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteNonPastPriceById_usingAlreadyDeletedPriceId() throws Exception {
        Price active = seedPrice(new BigDecimal("5.00"),
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(30)),
                Actor.MERCHANT);

        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", active.getId().toString()))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/prices")
                .param("priceId", active.getId().toString()))
                .andExpect(status().isNotFound());
    }
}
