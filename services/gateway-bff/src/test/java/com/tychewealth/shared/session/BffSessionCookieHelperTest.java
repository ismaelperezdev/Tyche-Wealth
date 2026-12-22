package com.tychewealth.shared.session;

import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.auth.controller.AuthApiConstants;
import org.junit.jupiter.api.Test;

class BffSessionCookieHelperTest {

  @Test
  void expiredSecureSessionCookieHasEmptyValueAndRequiredAttributes() {
    BffSessionCookieHelper cookieHelper = new BffSessionCookieHelper(true);

    assertThat(cookieHelper.expiredSessionCookie())
        .isEqualTo(
            AuthApiConstants.SESSION_COOKIE
                + "=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT;"
                + " Secure; HttpOnly; SameSite=Lax");
  }

  @Test
  void expiredInsecureSessionCookieHasEmptyValueAndRequiredAttributesWithoutSecure() {
    BffSessionCookieHelper cookieHelper = new BffSessionCookieHelper(false);

    assertThat(cookieHelper.expiredSessionCookie())
        .isEqualTo(
            AuthApiConstants.SESSION_COOKIE
                + "=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT;"
                + " HttpOnly; SameSite=Lax");
  }
}
