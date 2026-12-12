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

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SplibApiKeyRateLimiter")
class SplibApiKeyRateLimiterTest {

  @Test
  @DisplayName("locks out an IP after the maximum number of failures")
  void lockout() {
    SplibApiKeyRateLimiter limiter = new SplibApiKeyRateLimiter(3, 60, 300, 10);
    limiter.recordFailure("10.0.0.1");
    limiter.recordFailure("10.0.0.1");
    assertThat(limiter.isLockedOut("10.0.0.1")).isFalse();

    limiter.recordFailure("10.0.0.1");
    assertThat(limiter.isLockedOut("10.0.0.1")).isTrue();
  }

  @Test
  @DisplayName("doesn't count the failures of a new IP when the IPs kept are full, "
      + "and keeps counting the IPs already kept")
  void full() {
    SplibApiKeyRateLimiter limiter = new SplibApiKeyRateLimiter(2, 60, 300, 2);
    limiter.recordFailure("10.0.0.1");
    limiter.recordFailure("10.0.0.2");

    // New IP: not counted, so never locked out (and not rejected).
    for (int i = 0; i < 5; i++) {
      limiter.recordFailure("10.0.0.3");
    }
    assertThat(limiter.isLockedOut("10.0.0.3")).isFalse();

    // IP already kept: still counted.
    limiter.recordFailure("10.0.0.1");
    assertThat(limiter.isLockedOut("10.0.0.1")).isTrue();
  }

  @Test
  @DisplayName("marks the lockout warned only once per lockout")
  void markLockoutWarned() {
    SplibApiKeyRateLimiter limiter = new SplibApiKeyRateLimiter(2, 60, 300, 10);
    limiter.recordFailure("10.0.0.1");
    assertThat(limiter.markLockoutWarned("10.0.0.1")).isFalse();

    limiter.recordFailure("10.0.0.1");
    assertThat(limiter.markLockoutWarned("10.0.0.1")).isTrue();
    assertThat(limiter.markLockoutWarned("10.0.0.1")).isFalse();

    // An IP never failed is not locked out.
    assertThat(limiter.markLockoutWarned("10.0.0.2")).isFalse();
  }
}
