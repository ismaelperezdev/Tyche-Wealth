package com.tychewealth.service.token;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.tychewealth.error.exception.AuthException;
import com.tychewealth.service.token.support.AccessTokenSupport;
import com.tychewealth.service.token.support.TokenStateSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;

class TokenValidatorTest {

  private static final String AUTHORIZATION = "Bearer access-token";
  private static final String TOKEN_ID = "access-jti";
  private static final Long USER_ID = 42L;
  private static final String REVOCATION_KEY = "auth:access-token:blacklist:jti:" + TOKEN_ID;

  private final AccessTokenSupport accessTokenSupport = mock(AccessTokenSupport.class);
  private final TokenStateSupport tokenStateSupport = new TokenStateSupport();
  private final RedisTemplate<String, String> redisTemplate = mock(RedisTemplate.class);
  private final TokenValidator tokenValidator =
      new TokenValidator(accessTokenSupport, tokenStateSupport, redisTemplate);

  @BeforeEach
  void setUp() {
    when(accessTokenSupport.parseAccessToken("access-token"))
        .thenReturn(new AccessTokenSupport.ParsedAccessToken(USER_ID, TOKEN_ID));
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenReturn(false);
  }

  @Test
  void validateAndExtractUserIdAcceptsAccessTokenWithoutStoredActiveJti() {
    assertEquals(USER_ID, tokenValidator.validateAndExtractUserId(AUTHORIZATION));
    verify(accessTokenSupport).parseAccessToken("access-token");
    verify(redisTemplate).hasKey(REVOCATION_KEY);
    verifyNoMoreInteractions(accessTokenSupport, redisTemplate);
  }

  @Test
  void validateAndExtractUserIdRejectsRevokedAccessToken() {
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenReturn(true);

    assertThrows(AuthException.class, () -> tokenValidator.validateAndExtractUserId(AUTHORIZATION));
  }

  @Test
  void validateAndExtractUserIdRejectsAccessTokenWhenRedisThrows() {
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenThrow(new IllegalStateException("unavailable"));

    assertThrows(AuthException.class, () -> tokenValidator.validateAndExtractUserId(AUTHORIZATION));
  }
}
