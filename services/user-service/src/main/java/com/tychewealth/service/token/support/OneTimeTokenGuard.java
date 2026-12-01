package com.tychewealth.service.token.support;

import static com.tychewealth.constants.AuthConstants.FORGOT_PASSWORD_TOKEN_PURPOSE;

import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.handler.ErrorDefinition;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Atomically prevents a purpose-specific token from being accepted more than once. */
@Component
public class OneTimeTokenGuard {

  private static final String KEY_PREFIX = "auth:consumed-token:";
  private static final String RECOVERY_TOKEN_KEY_PREFIX = FORGOT_PASSWORD_TOKEN_PURPOSE + ":";
  private static final DefaultRedisScript<Long> CONSUME_RECOVERY_TOKEN_SCRIPT =
      new DefaultRedisScript<>(
          """
          if redis.call('GET', KEYS[1]) ~= ARGV[1] then
            return 0
          end
          local consumed = redis.call('SET', KEYS[2], '1', 'PX', ARGV[2], 'NX')
          if not consumed then
            return 0
          end
          redis.call('DEL', KEYS[1])
          return 1
          """,
          Long.class);

  private final StringRedisTemplate redisTemplate;

  public OneTimeTokenGuard(StringRedisTemplate redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  public void consume(String purpose, String tokenId, Instant expiresAt) {
    Duration ttl = Duration.between(Instant.now(), expiresAt);
    if (ttl.isZero() || ttl.isNegative()) {
      throw unauthorizedException();
    }

    Boolean consumed =
        redisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + purpose + ":" + tokenId, "1", ttl);
    if (!Boolean.TRUE.equals(consumed)) {
      throw unauthorizedException();
    }
  }

  public void consumeRecoveryToken(Long userId, String token, String tokenId, Instant expiresAt) {
    Duration ttl = Duration.between(Instant.now(), expiresAt);
    if (ttl.isZero() || ttl.isNegative()) {
      throw unauthorizedException();
    }

    Long consumed =
        redisTemplate.execute(
            CONSUME_RECOVERY_TOKEN_SCRIPT,
            List.of(
                RECOVERY_TOKEN_KEY_PREFIX + userId,
                KEY_PREFIX + FORGOT_PASSWORD_TOKEN_PURPOSE + ":" + tokenId),
            token,
            Long.toString(ttl.toMillis()));
    if (!Long.valueOf(1).equals(consumed)) {
      throw unauthorizedException();
    }
  }

  private AuthException unauthorizedException() {
    return new AuthException(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED);
  }
}
