package com.tychewealth.ratelimit;

import static com.tychewealth.redis.RedisScripts.INCREMENT_WITH_TTL_SCRIPT;
import static com.tychewealth.testdata.RateLimitTestData.CLIENT_KEY;
import static com.tychewealth.testdata.RateLimitTestData.NAMESPACE;
import static com.tychewealth.testdata.RateLimitTestData.WINDOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;

class RedisRateLimitStoreTest {

  private static final String REDIS_KEY = NAMESPACE + ":" + CLIENT_KEY;

  private final RedisTemplate<String, String> redisTemplate = mock(RedisTemplate.class);
  private final RedisRateLimitStore rateLimitStore = new RedisRateLimitStore(redisTemplate);

  @Test
  void incrementExecutesScriptWithNamespacedKeyAndWindowInMilliseconds() {
    when(redisTemplate.execute(
            INCREMENT_WITH_TTL_SCRIPT, List.of(REDIS_KEY), String.valueOf(WINDOW.toMillis())))
        .thenReturn(2L);

    long count = rateLimitStore.increment(NAMESPACE, CLIENT_KEY, WINDOW);

    assertEquals(2L, count);
    verify(redisTemplate)
        .execute(INCREMENT_WITH_TTL_SCRIPT, List.of(REDIS_KEY), String.valueOf(WINDOW.toMillis()));
  }

  @Test
  void incrementThrowsWhenRedisScriptReturnsNull() {
    when(redisTemplate.execute(
            INCREMENT_WITH_TTL_SCRIPT, List.of(REDIS_KEY), String.valueOf(WINDOW.toMillis())))
        .thenReturn(null);

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () -> rateLimitStore.increment(NAMESPACE, CLIENT_KEY, WINDOW));

    assertEquals("Failed to increment Redis rate-limit counter", exception.getMessage());
  }

  @Test
  void clearDeletesNamespacedClientKey() {
    rateLimitStore.clear(NAMESPACE, CLIENT_KEY);

    verify(redisTemplate).delete(REDIS_KEY);
  }

  @Test
  void resetNamespaceDeletesAllKeysWithinNamespace() {
    Set<String> keys = Set.of(NAMESPACE + ":client:1", NAMESPACE + ":client:2");
    when(redisTemplate.keys(NAMESPACE + ":*")).thenReturn(keys);

    rateLimitStore.resetNamespace(NAMESPACE);

    verify(redisTemplate).keys(NAMESPACE + ":*");
    verify(redisTemplate).delete(keys);
  }

  @Test
  void resetNamespaceDoesNotDeleteWhenKeyScanReturnsNull() {
    when(redisTemplate.keys(NAMESPACE + ":*")).thenReturn(null);

    rateLimitStore.resetNamespace(NAMESPACE);

    verify(redisTemplate, never()).delete(org.mockito.ArgumentMatchers.<String>anySet());
  }

  @Test
  void resetNamespaceDoesNotDeleteWhenNoKeysMatch() {
    when(redisTemplate.keys(NAMESPACE + ":*")).thenReturn(Set.of());

    rateLimitStore.resetNamespace(NAMESPACE);

    verify(redisTemplate, never()).delete(org.mockito.ArgumentMatchers.<String>anySet());
  }
}
