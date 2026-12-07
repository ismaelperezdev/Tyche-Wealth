package com.tychewealth.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tychewealth.dto.marketprice.LatestPriceResponseDto;
import com.tychewealth.error.ErrorDefinition;
import com.tychewealth.listing.filter.ListQuery;
import com.tychewealth.ratelimit.RateLimitStore;
import com.tychewealth.service.ExchangeRateReadService;
import com.tychewealth.service.LatestPricesResult;
import com.tychewealth.service.MarketPriceReadService;
import com.tychewealth.store.MarketQuoteStore;
import com.tychewealth.testdata.MarketDataRateLimitScenario;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:market-data-rate-limit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "spring.datasource.driver-class-name=org.h2.Driver",
      "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.liquibase.enabled=false",
      "kafka.enabled=false",
      "app.market-price.scheduler.enabled=false",
      "app.exchange-rate-ingestion.scheduler.enabled=false",
      "app.service-auth.resource-server.enabled=true",
      "app.service-auth.resource-server.issuer=http://localhost:8080",
      "app.service-auth.resource-server.jwk-set-uri=http://localhost:8080/oauth2/jwks",
      "app.service-auth.resource-server.audience=market-data-service",
      "app.rate-limit.latest-max-requests=1",
      "app.rate-limit.checkpoints-max-requests=1",
      "app.rate-limit.sampled-history-max-requests=1",
      "app.rate-limit.exchange-rates-max-requests=1"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class MarketDataRateLimitIntegrationTest {

  private static final String SERVICE_TOKEN = "portfolio-service-token";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private RateLimitStore rateLimitStore;

  @MockitoBean private JwtDecoder jwtDecoder;

  @MockitoBean private MarketPriceReadService marketPriceReadService;

  @MockitoBean private ExchangeRateReadService exchangeRateReadService;

  @MockitoBean private MarketQuoteStore marketQuoteStore;

  private final AtomicLong requestCount = new AtomicLong();

  @BeforeEach
  void setUp() {
    requestCount.set(0);
    when(rateLimitStore.increment(anyString(), anyString(), any(Duration.class)))
        .thenAnswer(ignored -> requestCount.incrementAndGet());
    when(jwtDecoder.decode(SERVICE_TOKEN)).thenReturn(serviceJwt());
    when(marketPriceReadService.getLatestPrices(any(ListQuery.class)))
        .thenReturn(new LatestPricesResult(List.<LatestPriceResponseDto>of(), 0));
    when(exchangeRateReadService.retrieveExchangeRates(anyList(), anyList())).thenReturn(List.of());
  }

  @ParameterizedTest(name = "{0} endpoint enforces the configured rate limit")
  @MethodSource("com.tychewealth.testdata.MarketDataRateLimitTestData#rateLimitedEndpoints")
  void rateLimitedEndpointReturnsStandardError(MarketDataRateLimitScenario scenario)
      throws Exception {
    var requestBuilder = get(scenario.path()).header("Authorization", "Bearer " + SERVICE_TOKEN);
    scenario.params().forEach(requestBuilder::param);

    int firstStatus = mockMvc.perform(requestBuilder).andReturn().getResponse().getStatus();
    assertTrue(
        firstStatus < 500 && firstStatus != 429,
        () -> scenario.operation() + " failed before reaching its quota with " + firstStatus);

    requestBuilder = get(scenario.path()).header("Authorization", "Bearer " + SERVICE_TOKEN);
    scenario.params().forEach(requestBuilder::param);
    mockMvc
        .perform(requestBuilder)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMIT_EXCEEDED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMIT_EXCEEDED.getType()))
        .andExpect(
            jsonPath("$.description").value(ErrorDefinition.RATE_LIMIT_EXCEEDED.getDescription()));
  }

  private static Jwt serviceJwt() {
    Instant now = Instant.now();
    return Jwt.withTokenValue(SERVICE_TOKEN)
        .header("alg", "RS256")
        .issuer("http://localhost:8080")
        .subject("portfolio-service")
        .issuedAt(now.minusSeconds(1))
        .expiresAt(now.plusSeconds(900))
        .claim("token_type", "service")
        .claim("aud", List.of("market-data-service"))
        .claim("scope", "market-prices:read")
        .build();
  }
}
