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
package jp.ecuacion.splib.web.login;

import java.time.Clock;
import java.time.Duration;
import java.util.function.Predicate;
import jp.ecuacion.splib.core.util.SplibAttemptLimiter;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

/**
 * Limits the wrong passwords per login ID: a login ID with too many wrong passwords is rejected
 *     without checking the password.
 *
 * <p>Used by {@link SplibLoginAttemptLimit} (the login) and {@code SplibAdminLoginProtection}
 *     (the admin login). The wrong passwords are counted by {@link SplibAttemptLimiter}.</p>
 *
 * <p><strong>Only the existing accounts are counted.</strong> When {@code accountExists} is
 *     given, the wrong passwords of a login ID which doesn't exist are not counted. The number of
 *     login IDs kept by {@link SplibAttemptLimiter} is limited, and when it's full, a login ID not
 *     kept yet is rejected. Without this, failing with many random login IDs would fill it, and
 *     then no account could log in. When {@code accountExists} is {@code null}, every login ID is
 *     counted.</p>
 *
 * <p>A login ID of an existing account is rejected quickly (without checking the password) once
 *     it's locked, while the one which doesn't exist is never locked. This is a trade-off: the
 *     difference of the response time could tell whether a login ID exists, after failing with
 *     it many times.</p>
 */
public class SplibPasswordFailureLimit {

  private final SplibAttemptLimiter limiter;
  private final @Nullable Predicate<String> accountExists;

  /**
   * Constructs a new instance with {@code limiter} and {@code accountExists}.
   *
   * @param limiter the limiter which counts the wrong passwords
   * @param accountExists tells whether the account of a login ID exists, or {@code null} to count
   *     every login ID
   */
  public SplibPasswordFailureLimit(SplibAttemptLimiter limiter,
      @Nullable Predicate<String> accountExists) {
    this.limiter = limiter;
    this.accountExists = accountExists;
  }

  /**
   * Creates the limiter from {@code <propertyPrefix><name>.max-attempts} and
   *     {@code <propertyPrefix><name>.window-minutes}.
   *
   * @param environment environment
   * @param propertyPrefix the prefix of the properties, like {@code jp.ecuacion.splib.web.login.}
   * @param name the name of the limit, like {@code password-failure}
   * @param defaultMaxAttempts the default of {@code max-attempts}
   * @param defaultWindowMinutes the default of {@code window-minutes}
   * @param clock clock
   * @return the limiter
   */
  public static SplibAttemptLimiter limiter(Environment environment, String propertyPrefix,
      String name, int defaultMaxAttempts, int defaultWindowMinutes, Clock clock) {
    int maxAttempts = environment.getProperty(propertyPrefix + name + ".max-attempts",
        Integer.class, defaultMaxAttempts);
    int windowMinutes = environment.getProperty(propertyPrefix + name + ".window-minutes",
        Integer.class, defaultWindowMinutes);
    return new SplibAttemptLimiter(maxAttempts, Duration.ofMinutes(windowMinutes),
        SplibAttemptLimiter.DEFAULT_MAX_KEYS, clock);
  }

  /**
   * Counts a wrong password of {@code loginId}, unless the account of it doesn't exist.
   *
   * @param loginId the login ID
   */
  public void recordFailure(String loginId) {
    Predicate<String> exists = accountExists;
    if (exists != null && !exists.test(loginId)) {
      return;
    }

    limiter.record(loginId);
  }

  /**
   * Removes the count of wrong passwords of {@code loginId}.
   *
   * @param loginId the login ID
   */
  public void reset(String loginId) {
    limiter.reset(loginId);
  }

  /**
   * Creates the {@code AuthenticationProvider} which rejects a login ID with too many wrong
   *     passwords, without checking the password.
   *
   * <p>Add it to the filter chain, so that it's asked before the app's
   *     {@code UserDetailsService}. It throws {@link LockedException}, which stops the
   *     authentication, publishes the failure event (recorded by the audit log), and shows the
   *     same page as other login failures. It does nothing (returns {@code null}) otherwise.</p>
   *
   * @return the provider
   */
  public AuthenticationProvider createAuthenticationProvider() {
    return new AuthenticationProvider() {
      @Override
      public @Nullable Authentication authenticate(Authentication authentication) {
        if (limiter.isExceeded(authentication.getName())) {
          throw new LockedException("Too many wrong passwords.");
        }

        return null;
      }

      @Override
      public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
      }
    };
  }
}
