/*
 * Copyright © 2012 ecuacion.jp (info@ecuacion.jp)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package jp.ecuacion.splib.rest.apikey;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import jp.ecuacion.lib.core.logging.DetailLogger;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;

/**
 * Per-source-IP failure-count lockout, shared by {@link SplibApiKeyAuthenticationFilter} and
 * {@link SplibBuiltinApiKeyAuthenticationFilter} to blunt two things a bare generic-401 rejection
 * doesn't stop on its own: unlimited key-guessing attempts, and (when the comparison mode is
 * {@code BCRYPT}) the CPU an attacker can burn by forcing a bcrypt comparison against every
 * registered key on every single guess.
 *
 * <p>Entirely in-memory (JVM heap) — no external store is used. That means the count resets on
 *     restart and is not shared across instances behind a load balancer, but for this module's
 *     usual single-instance deployment that's an acceptable trade-off for not requiring a
 *     database this module otherwise has no use for.</p>
 *
 * <p>The client IP is read from {@link jakarta.servlet.ServletRequest#getRemoteAddr()}, which is
 *     the immediate TCP peer — if the app sits behind a reverse proxy, that's the proxy's own
 *     address for every request unless the proxy is explicitly trusted to rewrite it. Rather than
 *     parsing {@code X-Forwarded-For} here (a header any direct caller can also set, so trusting
 *     it blindly would let an attacker spoof a fresh IP on every request and bypass this
 *     entirely), deployments behind a trusted reverse proxy should enable Spring Boot's own
 *     {@code server.request.header.forwarded.strategy=web-server} instead, so
 *     {@code getRemoteAddr()} itself already reflects the real client IP by the time it reaches
 *     here. {@code web-server} (Tomcat's {@code RemoteIpValve}) trusts the header only from
 *     the internal proxies and takes the address from the right. Don't use {@code framework}
 *     ({@code ForwardedHeaderFilter}): it takes the left-most address of the header from any
 *     caller, which the client can choose when the proxy appends to the header.</p>
 *
 * <p>At most {@link #DEFAULT_MAX_IPS} IPs are kept. When it's full even after removing the stale
 *     ones (many IPs are failing in a short time, which means an attack), the failures of an IP
 *     not kept yet are not counted, and a warning is logged. Rejecting such IPs instead would
 *     lock out every new legitimate client during the attack, while API keys are long enough
 *     not to be guessed even without this limit.</p>
 *
 * <p>A successful authentication doesn't clear the failures of the IP. Otherwise a client with a
 *     key of its own could try the keys of the other clients without limit, by succeeding once
 *     every few failures. The failures are forgotten when the window passes.</p>
 *
 * <p>While an IP is locked out, its requests are rejected without being counted, and the caller
 *     logs the rejection only once per lockout ({@link #markLockoutWarned(String)}), so that the
 *     rejected requests do not fill the log.</p>
 */
final class SplibApiKeyRateLimiter {

  private static final int DEFAULT_MAX_FAILURES = 10;
  private static final long DEFAULT_WINDOW_SECONDS = 60;
  private static final long DEFAULT_LOCKOUT_SECONDS = 300;

  /** Sweep the map for stale entries every this many recorded failures, to bound its size. */
  private static final long SWEEP_INTERVAL = 1000;

  /** The maximum number of IPs kept by default. */
  static final int DEFAULT_MAX_IPS = 10000;

  private final DetailLogger detailLog = new DetailLogger(this);

  private final int maxFailures;
  private final long windowMillis;
  private final long lockoutMillis;
  private final int maxIps;

  private final ConcurrentHashMap<String, FailureRecord> recordsByIp = new ConcurrentHashMap<>();
  private final AtomicLong failureCallCount = new AtomicLong();

  /** The time when the warning that the IPs kept are full was logged last. */
  private final AtomicLong lastFullWarningMillis = new AtomicLong();

  SplibApiKeyRateLimiter(int maxFailures, long windowSeconds, long lockoutSeconds, int maxIps) {
    this.maxFailures = maxFailures;
    this.windowMillis = TimeUnit.SECONDS.toMillis(windowSeconds);
    this.lockoutMillis = TimeUnit.SECONDS.toMillis(lockoutSeconds);
    this.maxIps = maxIps;
  }

  /**
   * Builds an instance from {@code propertyPrefix + ".rate-limit.*"} properties on {@code env},
   * falling back to sensible defaults for whichever of them (or {@code env} itself) is
   * {@code null}/unset — so this always returns a working, if permissively-defaulted, limiter
   * rather than requiring every caller (including tests constructing a filter directly) to
   * configure it.
   *
   * @param env the environment to read {@code <propertyPrefix>.rate-limit.max-failures} /
   *     {@code .window-seconds} / {@code .lockout-seconds} from, or {@code null} to use defaults
   *     for all three
   * @param propertyPrefix e.g. {@code "jp.ecuacion.splib.rest.api-key"}
   * @throws IllegalStateException if any configured value is not a positive number
   */
  static SplibApiKeyRateLimiter fromEnvironment(@Nullable Environment env,
      String propertyPrefix) {
    int maxFailures = env == null ? DEFAULT_MAX_FAILURES
        : env.getProperty(propertyPrefix + ".rate-limit.max-failures", Integer.class,
            DEFAULT_MAX_FAILURES);
    long windowSeconds = env == null ? DEFAULT_WINDOW_SECONDS
        : env.getProperty(propertyPrefix + ".rate-limit.window-seconds", Long.class,
            DEFAULT_WINDOW_SECONDS);
    long lockoutSeconds = env == null ? DEFAULT_LOCKOUT_SECONDS
        : env.getProperty(propertyPrefix + ".rate-limit.lockout-seconds", Long.class,
            DEFAULT_LOCKOUT_SECONDS);

    if (maxFailures <= 0) {
      throw new IllegalStateException("'" + propertyPrefix + ".rate-limit.max-failures' must be "
          + "a positive number, but was " + maxFailures + ".");
    }

    if (windowSeconds <= 0) {
      throw new IllegalStateException("'" + propertyPrefix + ".rate-limit.window-seconds' must "
          + "be a positive number of seconds, but was " + windowSeconds + ".");
    }

    if (lockoutSeconds <= 0) {
      throw new IllegalStateException("'" + propertyPrefix + ".rate-limit.lockout-seconds' must "
          + "be a positive number of seconds, but was " + lockoutSeconds + ".");
    }

    return new SplibApiKeyRateLimiter(maxFailures, windowSeconds, lockoutSeconds,
        DEFAULT_MAX_IPS);
  }

  /**
   * Whether {@code ip} is currently locked out and should be rejected without even attempting a
   * key comparison.
   */
  boolean isLockedOut(String ip) {
    FailureRecord record = recordsByIp.get(ip);
    return record != null && record.lockedUntilMillis > System.currentTimeMillis();
  }

  /**
   * Returns whether {@code ip} is locked out and its rejection has not been logged yet during
   * the lockout, marking it as logged.
   *
   * @param ip the IP
   * @return {@code true} only for the first call during a lockout
   */
  boolean markLockoutWarned(String ip) {
    long now = System.currentTimeMillis();
    boolean[] marked = new boolean[1];
    recordsByIp.computeIfPresent(ip, (key, existing) -> {
      if (existing.lockedUntilMillis <= now || existing.lockoutWarned) {
        return existing;
      }

      marked[0] = true;
      return new FailureRecord(existing.windowStartMillis, existing.lastActivityMillis,
          existing.failureCount, existing.lockedUntilMillis, true);
    });
    return marked[0];
  }

  /**
   * Records one failed key-comparison attempt from {@code ip}, locking it out once
   * {@code maxFailures} accumulate within {@code windowSeconds}.
   */
  void recordFailure(String ip) {
    long now = System.currentTimeMillis();

    // Bounds the number of IPs kept. The check and the compute below are not atomic,
    // so the number can exceed the maximum slightly under concurrent requests.
    if (!recordsByIp.containsKey(ip) && recordsByIp.size() >= maxIps) {
      sweepStaleEntries(now);
      if (recordsByIp.size() >= maxIps) {
        warnFull(now);
        return;
      }
    }

    recordsByIp.compute(ip, (key, existing) -> {
      if (existing == null || now - existing.windowStartMillis > windowMillis) {
        long lockedUntilMillis = 1 >= maxFailures ? now + lockoutMillis : 0;
        return new FailureRecord(now, now, 1, lockedUntilMillis, false);
      }

      int failureCount = existing.failureCount + 1;
      boolean lockedNow = failureCount >= maxFailures;
      long lockedUntilMillis = lockedNow ? now + lockoutMillis : existing.lockedUntilMillis;
      boolean lockoutWarned = !lockedNow && existing.lockoutWarned;
      return new FailureRecord(existing.windowStartMillis, now, failureCount, lockedUntilMillis,
          lockoutWarned);
    });

    // Piggybacks the cleanup on the same calls that grow the map (an attacker's own failed
    // guesses), rather than a scheduled background task, so a burst of failures both drives
    // growth and drives the sweep that bounds it.
    if (failureCallCount.incrementAndGet() % SWEEP_INTERVAL == 0) {
      sweepStaleEntries(now);
    }
  }

  /** Logs that the IPs kept are full, at most once per the window. */
  private void warnFull(long now) {
    long last = lastFullWarningMillis.get();
    if (now - last >= windowMillis && lastFullWarningMillis.compareAndSet(last, now)) {
      detailLog.warn("The IPs kept by the rate limit of API keys are full (" + maxIps
          + "), so the failures of new IPs are not counted. Many IPs may be failing.");
    }
  }

  /**
   * Removes entries that can no longer affect either {@link #isLockedOut} or the window logic in
   * {@link #recordFailure} — both the failure window and any lockout have long since expired.
   */
  private void sweepStaleEntries(long now) {
    long staleBefore = now - windowMillis - lockoutMillis;
    recordsByIp.entrySet().removeIf(
        entry -> entry.getValue().lastActivityMillis < staleBefore
            && entry.getValue().lockedUntilMillis < now);
  }

  /**
   * Immutable — {@link #recordFailure} replaces a key's value with a new instance (via
   * {@link ConcurrentHashMap#compute}) rather than mutating one in place. Relies on
   * {@link ConcurrentHashMap}'s own happens-before guarantee (a value read back via {@code get()}
   * reflects whatever {@code put}/{@code compute} last stored for that key) for cross-thread
   * visibility, so none of these fields need to be {@code volatile}.
   */
  private static final class FailureRecord {
    final long windowStartMillis;
    final long lastActivityMillis;
    final int failureCount;
    final long lockedUntilMillis;
    final boolean lockoutWarned;

    FailureRecord(long windowStartMillis, long lastActivityMillis, int failureCount,
        long lockedUntilMillis, boolean lockoutWarned) {
      this.windowStartMillis = windowStartMillis;
      this.lastActivityMillis = lastActivityMillis;
      this.failureCount = failureCount;
      this.lockedUntilMillis = lockedUntilMillis;
      this.lockoutWarned = lockoutWarned;
    }
  }
}
