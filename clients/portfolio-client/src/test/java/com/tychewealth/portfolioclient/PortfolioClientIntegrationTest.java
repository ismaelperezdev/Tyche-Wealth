package com.tychewealth.portfolioclient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tychewealth.portfolioclient.dto.asset.request.AssetBatchCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetCreateRequestDto;
import com.tychewealth.portfolioclient.dto.asset.request.AssetUpdateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioCreateRequestDto;
import com.tychewealth.portfolioclient.dto.portfolio.request.PortfolioUpdateRequestDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PortfolioClientIntegrationTest {

  private MockRestServiceServer server;
  private PortfolioClient portfolioClient;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://portfolio-service.test");
    server = MockRestServiceServer.bindTo(builder).build();
    portfolioClient = new PortfolioClient(builder.build());
  }

  @Test
  void listPortfoliosPreservesPaginationHeadersAndForwardsBearerToken() {
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/portfolio/me?page=1&limit=5"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                    """
                    [{"id":7,"name":"Long-term","baseCurrency":"EUR"}]
                    """,
                    MediaType.APPLICATION_JSON)
                .header("X-Total-Count", "9")
                .header("X-Page", "1")
                .header("X-Limit", "5")
                .header("X-Has-Next", "true"));

    var response = portfolioClient.listPortfolios("access-token", 1, 5);

    assertThat(response.getBody()).hasSize(1);
    assertThat(response.getBody().getFirst().baseCurrency()).isEqualTo("EUR");
    assertThat(response.getHeaders().getFirst("X-Total-Count")).isEqualTo("9");
    assertThat(response.getHeaders().getFirst("X-Has-Next")).isEqualTo("true");
    server.verify();
  }

  @Test
  void importAssetsSendsMultipartFileAndReturnsParsedCandidates() {
    var file =
        new ByteArrayResource("asset data".getBytes(StandardCharsets.UTF_8)) {
          @Override
          public String getFilename() {
            return "holdings.csv";
          }
        };
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/assets/import"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
        .andExpect(content().string(containsString("name=\"file\"")))
        .andExpect(content().string(containsString("filename=\"holdings.csv\"")))
        .andExpect(content().string(containsString("asset data")))
        .andRespond(
            withSuccess(
                """
                {
                  "importId":"import-123",
                  "assets":[{"name":"Example","symbol":"EXM","assetType":"STOCK"}]
                }
                """,
                MediaType.APPLICATION_JSON));

    var response = portfolioClient.importAssets("access-token", file);

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().importId()).isEqualTo("import-123");
    assertThat(response.getBody().assets()).hasSize(1);
    server.verify();
  }

  @Test
  void portfolioEndpointsUseExpectedMethodsAndForwardBearerToken() {
    expectAuthenticated(
        HttpMethod.GET,
        "/tyche-wealth/portfolio-service/v1/portfolio/me/7",
        "access-token",
        """
        {"id":7,"name":"Long-term","baseCurrency":"EUR"}
        """);
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/portfolio/me/7/valuation?from=2026-01-01T00:00:00Z&to=2026-01-31T00:00:00Z"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                {"baseCurrency":"EUR","points":[],"fxRates":[]}
                """,
                MediaType.APPLICATION_JSON));
    expectAuthenticatedRequest(
        HttpMethod.POST,
        "/tyche-wealth/portfolio-service/v1/portfolio",
        "access-token",
        """
        {"name":"Long-term","description":"Retirement","baseCurrency":"EUR","riskProfile":"MEDIUM","investmentHorizon":"LONG","strategyType":"INDEX","maxRisk":0.20}
        """,
        """
        {"id":7,"name":"Long-term","baseCurrency":"EUR"}
        """);
    expectAuthenticatedRequest(
        HttpMethod.PATCH,
        "/tyche-wealth/portfolio-service/v1/portfolio/me/7",
        "access-token",
        """
        {"name":"Updated","description":null,"baseCurrency":"EUR","riskProfile":null,"investmentHorizon":null,"strategyType":null,"maxRisk":null}
        """,
        """
        {"id":7,"name":"Updated","baseCurrency":"EUR"}
        """);
    expectAuthenticated(
        HttpMethod.DELETE, "/tyche-wealth/portfolio-service/v1/portfolio/me/7", "access-token");

    var retrieved = portfolioClient.retrievePortfolio("access-token", 7L);
    var valuation =
        portfolioClient.getPortfolioValuation(
            "access-token",
            7L,
            Instant.parse("2026-01-01T00:00:00Z"),
            Instant.parse("2026-01-31T00:00:00Z"));
    var created =
        portfolioClient.createPortfolio(
            "access-token",
            new PortfolioCreateRequestDto(
                "Long-term",
                "Retirement",
                "EUR",
                "MEDIUM",
                "LONG",
                "INDEX",
                new BigDecimal("0.20")));
    var updateRequest =
        new PortfolioUpdateRequestDto("Updated", null, "EUR", null, null, null, null);
    updateRequest.setDescription(null);
    updateRequest.setRiskProfile(null);
    updateRequest.setInvestmentHorizon(null);
    updateRequest.setStrategyType(null);
    updateRequest.setMaxRisk(null);
    var updated = portfolioClient.updatePortfolio("access-token", 7L, updateRequest);
    portfolioClient.deletePortfolio("access-token", 7L);

    assertThat(retrieved.getBody()).isNotNull();
    assertThat(retrieved.getBody().name()).isEqualTo("Long-term");
    assertThat(valuation.getBody()).isNotNull();
    assertThat(valuation.getBody().baseCurrency()).isEqualTo("EUR");
    assertThat(created.getBody()).isNotNull();
    assertThat(updated.getBody()).isNotNull();
    assertThat(updated.getBody().name()).isEqualTo("Updated");
    server.verify();
  }

  @Test
  void assetEndpointsUseExpectedMethodsPathsAndPaginationParameters() {
    expectAuthenticatedRequest(
        HttpMethod.POST,
        "/tyche-wealth/portfolio-service/v1/me/7/assets",
        "access-token",
        """
        {"name":"Example","symbol":"EXM","assetType":"STOCK","quantity":1,"averagePrice":10,"currency":"EUR"}
        """,
        """
        {"id":11,"name":"Example","symbol":"EXM","assetType":"STOCK","currency":"EUR"}
        """);
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/me/7/assets?page=2&limit=10"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                [{"id":11,"name":"Example","symbol":"EXM","assetType":"STOCK","currency":"EUR"}]
                """,
                MediaType.APPLICATION_JSON));
    expectAuthenticated(
        HttpMethod.GET,
        "/tyche-wealth/portfolio-service/v1/me/7/assets/11",
        "access-token",
        """
        {"id":11,"name":"Example","symbol":"EXM","assetType":"STOCK","currency":"EUR"}
        """);
    expectAuthenticatedRequest(
        HttpMethod.PATCH,
        "/tyche-wealth/portfolio-service/v1/me/7/assets/11",
        "access-token",
        """
        {"name":"Updated","symbol":"EXM","assetType":"STOCK","quantity":1,"averagePrice":10,"currency":"EUR"}
        """,
        """
        {"id":11,"name":"Updated","symbol":"EXM","assetType":"STOCK","currency":"EUR"}
        """);
    expectAuthenticated(
        HttpMethod.DELETE, "/tyche-wealth/portfolio-service/v1/me/7/assets/11", "access-token");
    expectAuthenticatedRequest(
        HttpMethod.POST,
        "/tyche-wealth/portfolio-service/v1/me/7/assets/batch",
        "access-token",
        """
        {"action":"CREATE","importId":"import-123","assets":[{"name":"Example","symbol":"EXM","assetType":"STOCK","quantity":1,"averagePrice":10,"currency":"EUR"}]}
        """,
        """
        [{"id":12,"name":"Example","symbol":"EXM","assetType":"STOCK","currency":"EUR"}]
        """);

    var created =
        portfolioClient.createAsset(
            "access-token",
            7L,
            new AssetCreateRequestDto(
                "Example", "EXM", "STOCK", BigDecimal.ONE, BigDecimal.TEN, "EUR"));
    var listed = portfolioClient.listAssets("access-token", 7L, 2, 10);
    var retrieved = portfolioClient.retrieveAsset("access-token", 7L, 11L);
    var updated =
        portfolioClient.updateAsset(
            "access-token",
            7L,
            11L,
            new AssetUpdateRequestDto(
                "Updated", "EXM", "STOCK", BigDecimal.ONE, BigDecimal.TEN, "EUR"));
    portfolioClient.deleteAsset("access-token", 7L, 11L);
    var batch =
        portfolioClient.createBatchFromImportedAssets(
            "access-token",
            7L,
            new AssetBatchCreateRequestDto(
                "CREATE",
                "import-123",
                List.of(
                    new AssetCreateRequestDto(
                        "Example", "EXM", "STOCK", BigDecimal.ONE, BigDecimal.TEN, "EUR"))));

    assertThat(created.getBody()).isNotNull();
    assertThat(created.getBody().id()).isEqualTo(11L);
    assertThat(listed.getBody()).hasSize(1);
    assertThat(retrieved.getBody()).isNotNull();
    assertThat(updated.getBody()).isNotNull();
    assertThat(updated.getBody().name()).isEqualTo("Updated");
    assertThat(batch.getBody()).hasSize(1);
    server.verify();
  }

  @Test
  void importedAssetLookupAndMarketDataEndpointsBuildExpectedRequests() {
    expectAuthenticated(
        HttpMethod.GET,
        "/tyche-wealth/portfolio-service/v1/assets/import/import-123",
        "access-token",
        """
        {"importId":"import-123","assets":[]}
        """);
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/portfolio/market-data/latest?portfolioIds=7&portfolioIds=8&assetIds=11"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                [{"assetId":11,"portfolioId":7,"symbol":"EXM","quantity":2,"averagePrice":10,"marketPrice":12,"capturedAt":"2026-01-01T00:00:00Z"}]
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(
            requestTo(
                "http://portfolio-service.test/tyche-wealth/portfolio-service/v1/portfolio/market-data/history?portfolioIds=7&assetIds=11&from=2026-01-01T00:00:00Z&to=2026-01-31T00:00:00Z"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                [{"assetId":11,"portfolioId":7,"symbol":"EXM","price":12,"capturedAt":"2026-01-01T00:00:00Z","bucketStart":"2026-01-01T00:00:00Z"}]
                """,
                MediaType.APPLICATION_JSON));

    var imported = portfolioClient.retrieveImportedAssets("access-token", "import-123");
    var latest = portfolioClient.getLatestPrices("access-token", List.of(7L, 8L), List.of(11L));
    var history =
        portfolioClient.getPriceHistory(
            "access-token",
            List.of(7L),
            List.of(11L),
            Instant.parse("2026-01-01T00:00:00Z"),
            Instant.parse("2026-01-31T00:00:00Z"));

    assertThat(imported.getBody()).isNotNull();
    assertThat(imported.getBody().importId()).isEqualTo("import-123");
    assertThat(latest.getBody()).hasSize(1);
    assertThat(latest.getBody().getFirst().marketPrice()).isEqualByComparingTo("12");
    assertThat(history.getBody()).hasSize(1);
    assertThat(history.getBody().getFirst().price()).isEqualByComparingTo("12");
    server.verify();
  }

  private void expectAuthenticated(HttpMethod method, String path, String token) {
    server
        .expect(requestTo("http://portfolio-service.test" + path))
        .andExpect(method(method))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer " + token))
        .andRespond(withSuccess());
  }

  private void expectAuthenticated(
      HttpMethod method, String path, String token, String responseBody) {
    server
        .expect(requestTo("http://portfolio-service.test" + path))
        .andExpect(method(method))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer " + token))
        .andRespond(withSuccess(responseBody, MediaType.APPLICATION_JSON));
  }

  private void expectAuthenticatedRequest(
      HttpMethod method, String path, String token, String requestBody, String responseBody) {
    server
        .expect(requestTo("http://portfolio-service.test" + path))
        .andExpect(method(method))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer " + token))
        .andExpect(content().json(requestBody, true))
        .andRespond(withSuccess(responseBody, MediaType.APPLICATION_JSON));
  }
}
