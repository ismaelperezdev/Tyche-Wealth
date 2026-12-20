package com.tychewealth.testhelper;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Objects;

public final class ConcurrentTestHelper {
  private ConcurrentTestHelper() {}

  public static void awaitBlocked(Thread thread, Duration timeout) throws InterruptedException {
    Objects.requireNonNull(thread);
    Objects.requireNonNull(timeout);
    long deadline = System.nanoTime() + timeout.toNanos();
    while (thread.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
      Thread.sleep(1);
    }
    assertTrue(thread.getState() == Thread.State.BLOCKED);
  }
}
