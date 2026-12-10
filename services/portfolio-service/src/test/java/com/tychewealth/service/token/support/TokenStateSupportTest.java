package com.tychewealth.service.token.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;

class TokenStateSupportTest {

  private static final String TOKEN_ID = "access-jti";
  private static final String REVOCATION_KEY = "auth:access-token:blacklist:jti:" + TOKEN_ID;

  private final RedisTemplate<String, String> redisTemplate = mock(RedisTemplate.class);
  private final TokenStateSupport tokenStateSupport = new TokenStateSupport();

  @Test
  void isAccessTokenRevokedReturnsFalseWhenNotBlacklisted() {
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenReturn(false);

    assertFalse(tokenStateSupport.isAccessTokenRevoked(redisTemplate, TOKEN_ID));
  }

  @Test
  void isAccessTokenRevokedReturnsTrueWhenBlacklisted() {
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenReturn(true);

    assertTrue(tokenStateSupport.isAccessTokenRevoked(redisTemplate, TOKEN_ID));
  }

  @Test
  void isAccessTokenRevokedFailsClosedWhenRedisThrows() {
    when(redisTemplate.hasKey(REVOCATION_KEY)).thenThrow(new IllegalStateException("unavailable"));

    assertTrue(tokenStateSupport.isAccessTokenRevoked(redisTemplate, TOKEN_ID));
  }
}
