package com.tychewealth.service.token.support;

import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER_PREFIX;
import static com.tychewealth.constants.LogConstants.ACCESS_TOKEN_ACTION;
import static com.tychewealth.constants.LogConstants.AUTH;
import static com.tychewealth.constants.LogConstants.INVALID_AUTHORIZATION_HEADER_MESSAGE;
import static com.tychewealth.constants.LogConstants.REDIS_UNAVAILABLE_MESSAGE;
import static com.tychewealth.constants.LogConstants.REQUEST_CONFLICT;

import com.tychewealth.utils.Utils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Provides shared access-token state and Bearer-header operations.
 *
 * <p>Validates authorization headers, builds access-token revocation keys, and checks Redis for
 * revoked tokens. Redis failures fail closed so an unavailable state store cannot authorize a
 * potentially revoked access token.
 */
@Slf4j
@Component
public class TokenStateSupport {

  private static final String ACCESS_TOKEN_REVOCATION_KEY_PREFIX =
      "auth:access-token:blacklist:jti:";
  private static final String ACTIVE_ACCESS_TOKEN_KEY_PREFIX = "auth:access-token:active:user:";

  public boolean isAccessTokenRevoked(RedisTemplate<String, String> redisTemplate, String tokenId) {
    try {
      return redisTemplate.hasKey(buildAccessTokenRevocationKey(tokenId));
    } catch (RuntimeException ex) {
      log.error(
          REQUEST_CONFLICT + " tokenId={}",
          AUTH,
          ACCESS_TOKEN_ACTION,
          REDIS_UNAVAILABLE_MESSAGE,
          tokenId,
          ex);
      return true;
    }
  }

  public boolean isActiveAccessToken(
      RedisTemplate<String, String> redisTemplate, Long userId, String tokenId) {
    try {
      String activeTokenId =
          redisTemplate.opsForValue().get(ACTIVE_ACCESS_TOKEN_KEY_PREFIX + userId);
      return tokenId.equals(activeTokenId);
    } catch (RuntimeException ex) {
      log.error(
          REQUEST_CONFLICT + " userId={}",
          AUTH,
          ACCESS_TOKEN_ACTION,
          REDIS_UNAVAILABLE_MESSAGE,
          userId,
          ex);
      return false;
    }
  }

  public String extractBearerToken(String authorizationHeader) {
    if (authorizationHeader == null
        || !authorizationHeader.regionMatches(
            true, 0, TOKEN_TYPE_BEARER_PREFIX, 0, TOKEN_TYPE_BEARER_PREFIX.length())) {
      log.warn(REQUEST_CONFLICT, AUTH, ACCESS_TOKEN_ACTION, INVALID_AUTHORIZATION_HEADER_MESSAGE);
      throw Utils.unauthorized();
    }

    String token = authorizationHeader.substring(TOKEN_TYPE_BEARER_PREFIX.length()).trim();
    if (token.isEmpty()) {
      log.warn(REQUEST_CONFLICT, AUTH, ACCESS_TOKEN_ACTION, INVALID_AUTHORIZATION_HEADER_MESSAGE);
      throw Utils.unauthorized();
    }

    return token;
  }

  private String buildAccessTokenRevocationKey(String tokenId) {
    return ACCESS_TOKEN_REVOCATION_KEY_PREFIX + tokenId;
  }
}
