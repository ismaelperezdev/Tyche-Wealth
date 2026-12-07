package com.tychewealth.ratelimit;

import java.util.Objects;
import java.util.function.Consumer;

/** Optional service callbacks invoked for rate-limited operations. */
public record RateLimitCallbacks(
    Consumer<String> requestRecorder,
    Consumer<String> rejectionRecorder,
    Consumer<String> storeFailureRecorder) {
  private static final Consumer<String> NO_OP = ignored -> {};

  public RateLimitCallbacks {
    requestRecorder = Objects.requireNonNullElse(requestRecorder, NO_OP);
    rejectionRecorder = Objects.requireNonNullElse(rejectionRecorder, NO_OP);
    storeFailureRecorder = Objects.requireNonNullElse(storeFailureRecorder, NO_OP);
  }

  public static RateLimitCallbacks none() {
    return new RateLimitCallbacks(null, null, null);
  }
}
