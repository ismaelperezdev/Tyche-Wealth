package com.tychewealth.service.token;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tychewealth.service.token.support.AccessTokenSupport;
import com.tychewealth.service.token.support.TokenStateSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class TokenValidatorTest {

  private static final String AUTHORIZATION = "Bearer access-token";
  private static final String TOKEN_ID = "access-jti";
  private static final Long USER_ID = 42L;
  private static final String ACTIVE_TOKEN_KEY = "auth:access-token:active:user:" + USER_ID;

  private final AccessTokenSupport accessTokenSupport = mock(AccessTokenSupport.class);
  private final TokenStateSupport tokenStateSupport = new TokenStateSupport();
  private final RedisTemplate<String, String> redisTemplate = mock(RedisTemplate.class);
  private final ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
  private final TokenValidator tokenValidator =
      new TokenValidator(accessTokenSupport, tokenStateSupport, redisTemplate);

  @BeforeEach
  void setUp() {
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(accessTokenSupport.parseAccessToken("access-token"))
        .thenReturn(new AccessTokenSupport.ParsedAccessToken(USER_ID, TOKEN_ID));
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenReturn(TOKEN_ID);
    when(redisTemplate.hasKey("auth:access-token:blacklist:jti:" + TOKEN_ID)).thenReturn(false);
  }

  @Test
  void validateAndExtractUserIdAcceptsCurrentAccessToken() {
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenReturn(TOKEN_ID);

    assertEquals(USER_ID, tokenValidator.validateAndExtractUserId(AUTHORIZATION));
  }

  @Test
  void validateAndExtractUserIdRejectsSupersededAccessToken() {
    when(valueOperations.get(ACTIVE_TOKEN_KEY)).thenReturn("newer-jti");

    assertThrows(
        RuntimeException.class, () -> tokenValidator.validateAndExtractUserId(AUTHORIZATION));
  }
}
