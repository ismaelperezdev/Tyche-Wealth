package com.tychewealth.shared.logging;

public final class LogConstants {
  public static final String USER = "[user]";
  public static final String PORTFOLIO = "[portfolio]";
  public static final String LIST_PORTFOLIOS_ACTION = "[list-portfolios]";
  public static final String RETRIEVE_PORTFOLIO_ACTION = "[retrieve-portfolio]";
  public static final String PORTFOLIO_VALUATION_ACTION = "[portfolio-valuation]";
  public static final String CREATE_PORTFOLIO_ACTION = "[create-portfolio]";
  public static final String UPDATE_PORTFOLIO_ACTION = "[update-portfolio]";
  public static final String DELETE_PORTFOLIO_ACTION = "[delete-portfolio]";
  public static final String ASSET = "[asset]";
  public static final String CREATE_ASSET_ACTION = "[create-asset]";
  public static final String LIST_ASSETS_ACTION = "[list-assets]";
  public static final String RETRIEVE_ASSET_ACTION = "[retrieve-asset]";
  public static final String UPDATE_ASSET_ACTION = "[update-asset]";
  public static final String DELETE_ASSET_ACTION = "[delete-asset]";
  public static final String IMPORT_ASSETS_ACTION = "[import-assets]";
  public static final String RETRIEVE_IMPORTED_ASSETS_ACTION = "[retrieve-imported-assets]";
  public static final String CREATE_ASSET_BATCH_ACTION = "[create-asset-batch]";
  public static final String MARKET_DATA = "[market-data]";
  public static final String LATEST_PRICES_ACTION = "[latest-prices]";
  public static final String PRICE_HISTORY_ACTION = "[price-history]";
  public static final String RETRIEVE_ACTION = "[retrieve]";
  public static final String RETRIEVE_TRUSTED_DEVICES_ACTION = "[retrieve-trusted-devices]";
  public static final String DELETE_TRUSTED_DEVICE_ACTION = "[delete-trusted-device]";
  public static final String UPDATE_ACTION = "[update]";
  public static final String UPDATE_PASSWORD_ACTION = "[update-password]";
  public static final String DELETE_ACTION = "[delete]";
  public static final String REQUEST_START = "{} {} Request started";
  public static final String REQUEST_SUCCESS = "{} {} Request succeeded";
  public static final String AUTH = "[auth]";
  public static final String LOGIN_ACTION = "[login]";
  public static final String REGISTER_ACTION = "[register]";
  public static final String VERIFY_REGISTRATION_ACTION = "[verify-registration]";
  public static final String VERIFY_LOGIN_DEVICE_ACTION = "[verify-login-device]";
  public static final String FORGOT_PASSWORD_ACTION = "[forgot-password]";
  public static final String RESET_PASSWORD_ACTION = "[reset-password]";
  public static final String RESEND_VERIFICATION_ACTION = "[resend-verification]";
  public static final String DOWNSTREAM = "Downstream";
  public static final String LOGOUT_ACTION = "[logout]";
  public static final String REFRESH_ACTION = "[refresh]";
  public static final String REQUEST_FAILURE = "{} {} Request failed: {} ({})";
  public static final String GENERIC_BFF_ERROR_FALLBACK = "using generic BFF error";
  public static final String TOKEN_REVOCATION_FAILURE_MESSAGE =
      "User Service token revocation failed";
  public static final String SESSION_ALREADY_INVALIDATED = "{} {} Session was already invalidated";

  private LogConstants() {}
}
