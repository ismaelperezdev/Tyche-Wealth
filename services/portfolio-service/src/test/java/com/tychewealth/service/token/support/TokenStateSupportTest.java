package com.tychewealth.service.token.support;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class TokenStateSupportTest {

  private static final Long USER_ID = 42L;
  private static final String TOKEN_ID = "access-jti";
  private static final String ACTIVE_TOKEN_KEY = "auth:access-token:active:user:" + USER_ID;

  private final RedisTemplate<String, String> redisTemplate = mock(RedisTemplate.class);
  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
  private final TokenStateSupport tokenStateSupport = new TokenStateSupport();

  @BeforeEach
  void setUp() {
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
  }

  @Test
  void isActiveAccessTokenRejectsTokenWhenNoActiveJtiIsStored() {
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenReturn(null);

    assertFalse(tokenStateSupport.isActiveAccessToken(redisTemplate, USER_ID, TOKEN_ID));
  }

  @Test
  void isActiveAccessTokenRejectsJtiDifferentFromStoredValue() {
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenReturn("another-jti");

    assertFalse(tokenStateSupport.isActiveAccessToken(redisTemplate, USER_ID, TOKEN_ID));
  }

  @Test
  void isActiveAccessTokenFailsClosedWhenRedisThrows() {
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenThrow(new IllegalStateException("unavailable"));

    assertFalse(tokenStateSupport.isActiveAccessToken(redisTemplate, USER_ID, TOKEN_ID));
  }
}
