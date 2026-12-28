package com.tychewealth.asset.controller;

import static com.tychewealth.asset.AssetTestData.ASSET_ID;
import static com.tychewealth.asset.AssetTestData.IMPORT_ID;
import static com.tychewealth.asset.AssetTestData.LIMIT;
import static com.tychewealth.asset.AssetTestData.PAGE;
import static com.tychewealth.asset.AssetTestData.PORTFOLIO_ID;
import static com.tychewealth.asset.AssetTestData.assetResponse;
import static com.tychewealth.asset.AssetTestData.assetResponseDto;
import static com.tychewealth.asset.AssetTestData.batchRequest;
import static com.tychewealth.asset.AssetTestData.batchRequestDto;
import static com.tychewealth.asset.AssetTestData.createRequest;
import static com.tychewealth.asset.AssetTestData.createRequestDto;
import static com.tychewealth.asset.AssetTestData.importResponse;
import static com.tychewealth.asset.AssetTestData.importResponseDto;
import static com.tychewealth.asset.AssetTestData.precisionAssetResponse;
import static com.tychewealth.asset.AssetTestData.updateRequest;
import static com.tychewealth.asset.AssetTestData.updateRequestDto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tychewealth.asset.controller.impl.AssetApiController;
import com.tychewealth.asset.dto.AssetCreateRequest;
import com.tychewealth.asset.dto.AssetUpdateRequest;
import com.tychewealth.asset.mapper.AssetMapper;
import com.tychewealth.asset.service.AssetListResult;
import com.tychewealth.asset.service.BffAssetService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

class AssetApiControllerTest {
  private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
  private final BffAssetService service = mock(BffAssetService.class);
  private final AssetMapper mapper = mock(AssetMapper.class);
  private final AssetApiController controller = new AssetApiController(service, mapper);
  private final HttpServletRequest servletRequest = mock(HttpServletRequest.class);

  @Test
  void createAssetMapsRequestAndReturnsCreatedWithoutCaching() {
    when(mapper.toAssetCreateRequestDto(createRequest())).thenReturn(createRequestDto());
    when(service.createAsset(servletRequest, PORTFOLIO_ID, createRequestDto()))
        .thenReturn(assetResponseDto());
    when(mapper.toAssetResponse(assetResponseDto())).thenReturn(assetResponse());

    var response = controller.createAsset(PORTFOLIO_ID, createRequest(), servletRequest);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(response.getBody()).isEqualTo(assetResponse());
  }

  @Test
  void listAssetsMapsBodyAndForwardsPaginationHeaders() {
    when(service.listAssets(servletRequest, PORTFOLIO_ID, PAGE, LIMIT))
        .thenReturn(new AssetListResult(List.of(assetResponseDto()), "12", "2", "5", "true"));
    when(mapper.toAssetResponse(assetResponseDto())).thenReturn(assetResponse());

    var response = controller.listAssets(PORTFOLIO_ID, PAGE, LIMIT, servletRequest);

    assertThat(response.getBody()).containsExactly(assetResponse());
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
    assertThat(response.getHeaders().getFirst(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
    assertThat(response.getHeaders().getFirst("X-Total-Count")).isEqualTo("12");
    assertThat(response.getHeaders().getFirst("X-Page")).isEqualTo("2");
    assertThat(response.getHeaders().getFirst("X-Limit")).isEqualTo("5");
    assertThat(response.getHeaders().getFirst("X-Has-Next")).isEqualTo("true");
  }

  @Test
  void retrieveUpdateAndDeleteForwardIdsAndMapResults() {
    when(service.retrieveAsset(servletRequest, PORTFOLIO_ID, ASSET_ID))
        .thenReturn(assetResponseDto());
    when(service.updateAsset(servletRequest, PORTFOLIO_ID, ASSET_ID, updateRequestDto()))
        .thenReturn(assetResponseDto());
    when(mapper.toAssetResponse(assetResponseDto())).thenReturn(assetResponse());
    when(mapper.toAssetUpdateRequestDto(updateRequest())).thenReturn(updateRequestDto());

    assertThat(controller.retrieveAsset(PORTFOLIO_ID, ASSET_ID, servletRequest).getBody())
        .isEqualTo(assetResponse());
    assertThat(
            controller
                .updateAsset(PORTFOLIO_ID, ASSET_ID, updateRequest(), servletRequest)
                .getBody())
        .isEqualTo(assetResponse());

    var deletion = controller.deleteAsset(PORTFOLIO_ID, ASSET_ID, servletRequest);
    assertThat(deletion.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(deletion.getHeaders().getCacheControl()).isEqualTo("no-store");
    verify(service).deleteAsset(servletRequest, PORTFOLIO_ID, ASSET_ID);
  }

  @Test
  void batchAndImportEndpointsMapResults() {
    var file = new MockMultipartFile("file", "assets.csv", "text/csv", "data".getBytes());
    when(mapper.toAssetBatchCreateRequestDto(batchRequest())).thenReturn(batchRequestDto());
    when(service.createBatchFromImportedAssets(servletRequest, PORTFOLIO_ID, batchRequestDto()))
        .thenReturn(List.of(assetResponseDto()));
    when(service.importAssets(servletRequest, file.getResource())).thenReturn(importResponseDto());
    when(service.retrieveImportedAssets(servletRequest, IMPORT_ID)).thenReturn(importResponseDto());
    when(mapper.toAssetResponse(assetResponseDto())).thenReturn(assetResponse());
    when(mapper.toAssetImportResponse(importResponseDto())).thenReturn(importResponse());

    assertThat(
            controller
                .createBatchFromImportedAssets(PORTFOLIO_ID, batchRequest(), servletRequest)
                .getStatusCode())
        .isEqualTo(HttpStatus.CREATED);
    assertThat(controller.importAssets(file, servletRequest).getBody()).isEqualTo(importResponse());
    assertThat(controller.retrieveImportedAssets(IMPORT_ID, servletRequest).getBody())
        .isEqualTo(importResponse());

    verify(mapper, times(2)).toAssetImportResponse(importResponseDto());
  }

  @Test
  void assetDecimalsKeepPrecisionAndBindFromJsonStrings() throws Exception {
    var responseJson =
        objectMapper.readTree(objectMapper.writeValueAsString(precisionAssetResponse()));

    assertThat(responseJson.get("quantity").isTextual()).isTrue();
    assertThat(responseJson.get("quantity").textValue()).isEqualTo("99999999999.12345678");
    assertThat(responseJson.get("averagePrice").isTextual()).isTrue();
    assertThat(responseJson.get("averagePrice").textValue()).isEqualTo("999999999999999.1234");

    var requestJson = resourceBody("asset/precision-request.json");
    var create = objectMapper.readValue(requestJson, AssetCreateRequest.class);
    var update = objectMapper.readValue(requestJson, AssetUpdateRequest.class);

    assertThat(create.quantity()).isEqualByComparingTo("99999999999.12345678");
    assertThat(create.averagePrice()).isEqualByComparingTo("999999999999999.1234");
    assertThat(update.quantity()).isEqualByComparingTo("99999999999.12345678");
    assertThat(update.averagePrice()).isEqualByComparingTo("999999999999999.1234");
  }

  private static String resourceBody(String resourceName) throws IOException {
    try (var input =
        AssetApiControllerTest.class.getClassLoader().getResourceAsStream(resourceName)) {
      if (input == null) {
        throw new IllegalStateException("Test resource not found: " + resourceName);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
