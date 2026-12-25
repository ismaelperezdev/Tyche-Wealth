package com.tychewealth.asset.controller;

import static com.tychewealth.asset.AssetTestData.ASSET_ID;
import static com.tychewealth.asset.AssetTestData.IMPORT_ID;
import static com.tychewealth.asset.AssetTestData.LIMIT;
import static com.tychewealth.asset.AssetTestData.PAGE;
import static com.tychewealth.asset.AssetTestData.PORTFOLIO_ID;
import static com.tychewealth.asset.AssetTestData.assetResponseDto;
import static com.tychewealth.asset.AssetTestData.batchRequestDto;
import static com.tychewealth.asset.AssetTestData.createRequestDto;
import static com.tychewealth.asset.AssetTestData.importResponseDto;
import static com.tychewealth.asset.AssetTestData.updateRequestDto;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tychewealth.asset.controller.impl.AssetApiController;
import com.tychewealth.asset.mapper.AssetMapper;
import com.tychewealth.asset.service.impl.BffAssetServiceImpl;
import com.tychewealth.portfolio.PortfolioTestHelper;
import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      AssetApiController.class,
      BffAssetServiceImpl.class,
      BffMvcTestConfiguration.class,
      AssetApiIntegrationTest.MapperConfiguration.class
    })
@AutoConfigureMockMvc
class AssetApiIntegrationTest {
  private static final String ASSETS = "/api/portfolio/me/" + PORTFOLIO_ID + "/assets";
  private static final String ASSET = ASSETS + "/" + ASSET_ID;
  private static final String IMPORTS = "/api/assets/import";

  @Autowired private MockMvc mockMvc;
  @Autowired private BffSessionLifetime sessionLifetime;
  @MockitoBean private PortfolioClient portfolioClient;

  @TestConfiguration(proxyBeanMethods = false)
  static class MapperConfiguration {
    @Bean
    AssetMapper assetMapper() {
      return Mappers.getMapper(AssetMapper.class);
    }
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void createAndListAssetsExposeMappedResponseAndPaginationMetadata() throws Exception {
    when(portfolioClient.createAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, createRequestDto()))
        .thenReturn(ResponseEntity.status(201).body(assetResponseDto()));
    when(portfolioClient.listAssets(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, PAGE, LIMIT))
        .thenReturn(
            ResponseEntity.ok()
                .header("X-Total-Count", "12")
                .header("X-Page", Integer.toString(PAGE))
                .header("X-Limit", Integer.toString(LIMIT))
                .header("X-Has-Next", "true")
                .body(java.util.List.of(assetResponseDto())));

    mockMvc
        .perform(
            post(ASSETS)
                .with(csrf())
                .session(authenticatedSession())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Apple","symbol":"AAPL","assetType":"STOCK","quantity":2.50,
                     "averagePrice":100.00,"currency":"USD"}
                    """))
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.id").value(ASSET_ID))
        .andExpect(jsonPath("$.symbol").value("AAPL"));

    mockMvc
        .perform(
            get(ASSETS)
                .param("page", Integer.toString(PAGE))
                .param("limit", Integer.toString(LIMIT))
                .session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string("X-Total-Count", "12"))
        .andExpect(header().string("X-Page", Integer.toString(PAGE)))
        .andExpect(header().string("X-Limit", Integer.toString(LIMIT)))
        .andExpect(header().string("X-Has-Next", "true"))
        .andExpect(jsonPath("$[0].symbol").value("AAPL"));

    verify(portfolioClient).createAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, createRequestDto());
    verify(portfolioClient).listAssets(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, PAGE, LIMIT);
  }

  @Test
  void retrieveUpdateAndDeleteAssetUsePortfolioClient() throws Exception {
    when(portfolioClient.retrieveAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID))
        .thenReturn(ResponseEntity.ok(assetResponseDto()));
    when(portfolioClient.updateAsset(
            TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID, updateRequestDto()))
        .thenReturn(ResponseEntity.ok(assetResponseDto()));
    when(portfolioClient.deleteAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID))
        .thenReturn(ResponseEntity.noContent().build());

    mockMvc
        .perform(get(ASSET).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(ASSET_ID))
        .andExpect(jsonPath("$.currency").value("USD"));
    mockMvc
        .perform(
            patch(ASSET)
                .with(csrf())
                .session(authenticatedSession())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"name":"Apple Inc.","symbol":"AAPL","assetType":"STOCK","quantity":3.00,
                     "averagePrice":105.00,"currency":"USD"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(ASSET_ID));
    mockMvc
        .perform(delete(ASSET).with(csrf()).session(authenticatedSession()))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(content().string(""));

    verify(portfolioClient).retrieveAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID);
    verify(portfolioClient)
        .updateAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID, updateRequestDto());
    verify(portfolioClient).deleteAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID);
  }

  @Test
  void importedAssetsCanBeCreatedImportedAndRetrieved() throws Exception {
    when(portfolioClient.createBatchFromImportedAssets(
            TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, batchRequestDto()))
        .thenReturn(ResponseEntity.status(201).body(java.util.List.of(assetResponseDto())));
    when(portfolioClient.importAssets(any(String.class), any(Resource.class)))
        .thenReturn(ResponseEntity.ok(importResponseDto()));
    when(portfolioClient.retrieveImportedAssets(TEST_USER_ACCESS_TOKEN, IMPORT_ID))
        .thenReturn(ResponseEntity.ok(importResponseDto()));

    mockMvc
        .perform(
            post(ASSETS + "/batch")
                .with(csrf())
                .session(authenticatedSession())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"action":"CREATE","importId":"import-abc","assets":[
                      {"name":"Apple","symbol":"AAPL","assetType":"STOCK","quantity":2.50,
                       "averagePrice":100.00,"currency":"USD"}]}
                    """))
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$[0].symbol").value("AAPL"));

    var file = new MockMultipartFile("file", "assets.csv", "text/csv", "data".getBytes());
    mockMvc
        .perform(multipart(IMPORTS).file(file).with(csrf()).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.importId").value(IMPORT_ID))
        .andExpect(jsonPath("$.assets[0].symbol").value("AAPL"));
    mockMvc
        .perform(get(IMPORTS + "/" + IMPORT_ID).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importId").value(IMPORT_ID))
        .andExpect(jsonPath("$.assets[0].currency").value("USD"));

    verify(portfolioClient)
        .createBatchFromImportedAssets(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, batchRequestDto());
    verify(portfolioClient)
        .importAssets(org.mockito.ArgumentMatchers.eq(TEST_USER_ACCESS_TOKEN), any(Resource.class));
    verify(portfolioClient).retrieveImportedAssets(TEST_USER_ACCESS_TOKEN, IMPORT_ID);
  }

  @Test
  void unauthenticatedAssetRequestIsRejected() throws Exception {
    mockMvc
        .perform(get(ASSETS))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"));
  }

  @Test
  void downstreamConnectionFailureUsesSafeBffError() throws Exception {
    when(portfolioClient.retrieveAsset(TEST_USER_ACCESS_TOKEN, PORTFOLIO_ID, ASSET_ID))
        .thenThrow(new ResourceAccessException("private downstream details"));

    mockMvc
        .perform(get(ASSET).session(authenticatedSession()))
        .andExpect(status().isServiceUnavailable())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-006"));
  }

  private org.springframework.mock.web.MockHttpSession authenticatedSession() {
    return PortfolioTestHelper.authenticatedSession(sessionLifetime);
  }
}
