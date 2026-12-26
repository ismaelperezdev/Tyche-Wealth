package com.tychewealth.asset.controller;

public final class AssetApiConstants {
  public static final String ASSET_IMPORT_PATH = "/api/assets/import";
  public static final String ASSET_IMPORT_BY_ID_PATH = ASSET_IMPORT_PATH + "/{importId}";
  public static final String PORTFOLIO_ASSET_PATH = "/api/portfolio/me/{portfolioId}/assets";
  public static final String PORTFOLIO_ASSET_BY_ID_PATH = PORTFOLIO_ASSET_PATH + "/{assetId}";
  public static final String PORTFOLIO_ASSET_BATCH_PATH = PORTFOLIO_ASSET_PATH + "/batch";
  public static final String PORTFOLIO_ID_PATH_VARIABLE = "portfolioId";
  public static final String ASSET_ID_PATH_VARIABLE = "assetId";
  public static final String IMPORT_ID_PATH_VARIABLE = "importId";
  public static final String PAGE_PARAM = "page";
  public static final String LIMIT_PARAM = "limit";
  public static final String FILE_PART = "file";

  private AssetApiConstants() {}
}
