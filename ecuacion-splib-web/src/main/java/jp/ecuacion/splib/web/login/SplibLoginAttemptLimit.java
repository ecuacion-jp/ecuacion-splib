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
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

/**
 * Provides the limit of wrong passwords of the login ({@code SplibWebSecurityConfig}).
 *
 * <p>It's a bean registered by {@code SplibWebSecurityConfig}, and does nothing unless
 *     {@code jp.ecuacion.splib.web.login.attempt-limit.enabled} is {@code true}. When enabled,
 *     a login ID with too many wrong passwords is rejected without checking the password. The
 *     page is the same as other login failures. The count is removed when the login succeeds,
 *     or by {@link #resetPasswordFailures(String)}.</p>
 *
 * <p>The number of attempts and the window are set by
 *     {@code jp.ecuacion.splib.web.login.password-failure.max-attempts} and
 *     {@code jp.ecuacion.splib.web.login.password-failure.window-minutes} (default: 10 times in
 *     15 minutes). They are counted in memory, so they are lost when the app restarts, and counted
 *     per server when the app runs on more than one server.</p>
 *
 * <p>Only the wrong passwords of the existing accounts are counted (see
 *     {@link SplibPasswordFailureLimit}). Whether an account exists is told by the app's
 *     {@code UserDetailsService}: it exists unless {@code loadUserByUsername} throws
 *     {@code UsernameNotFoundException}. When there's not a single {@code UserDetailsService}
 *     bean, every login ID is counted.</p>
 *
 * <p>The admin login ({@code SplibWebSecurityConfigForAdmin}) has its own limit
 *     ({@code jp.ecuacion.splib.web.admin-login.attempt-limit.enabled}), counted separately.
 *     Without this limit, if the app's {@code UserDetailsService} doesn't tell the admins from
 *     the others by the path of the request, the password of an admin can be guessed on the
 *     login page without the limit of the admin login.</p>
 *
 * <p>Apps call {@link #resetPasswordFailures(String)} after a password is set by a link sent by
 *     mail (the owner is verified by mail).</p>
 */
public class SplibLoginAttemptLimit {

  private static final String PROPERTY_PREFIX = "jp.ecuacion.splib.web.login.";

  /** The property to enable the attempt limit of wrong passwords. */
  public static final String PROPERTY_ATTEMPT_LIMIT_ENABLED =
      PROPERTY_PREFIX + "attempt-limit.enabled";

  /** The parameter of the username on the login page. */
  public static final String USERNAME_PARAMETER = "login.username";

  private final boolean enabled;
  private final SplibPasswordFailureLimit passwordFailureLimit;

  /**
   * Constructs a new instance with {@code environment} and {@code userDetailsService}.
   *
   * @param environment the environment to read the properties from
   * @param userDetailsService supplies the app's {@code UserDetailsService}, or {@code null}
   *     when there isn't a single one. It's called when a wrong password is counted.
   */
  public SplibLoginAttemptLimit(Environment environment,
      Supplier<@Nullable UserDetailsService> userDetailsService) {
    this(environment, userDetailsService, Clock.systemUTC());
  }

  SplibLoginAttemptLimit(Environment environment,
      Supplier<@Nullable UserDetailsService> userDetailsService, Clock clock) {
    this.enabled = environment.getProperty(PROPERTY_ATTEMPT_LIMIT_ENABLED, Boolean.class, false);
    this.passwordFailureLimit = new SplibPasswordFailureLimit(SplibPasswordFailureLimit
        .limiter(environment, PROPERTY_PREFIX, "password-failure", 10, 15, clock),
        loginId -> exists(userDetailsService.get(), loginId));
  }

  private static boolean exists(@Nullable UserDetailsService userDetailsService,
      String loginId) {
    if (userDetailsService == null) {
      return true;
    }

    try {
      userDetailsService.loadUserByUsername(loginId);
      return true;

    } catch (UsernameNotFoundException ex) {
      return false;

    } catch (RuntimeException ex) {
      // Counted when it's unknown, so that an error doesn't make the limit ineffective.
      return true;
    }
  }

  /**
   * Returns whether the attempt limit of wrong passwords is enabled.
   *
   * @return {@code true} if the attempt limit is enabled
   */
  public boolean isEnabled() {
    return enabled;
  }

  /**
   * Removes the count of wrong passwords of {@code loginId}.
   *
   * <p>Call it after a password is set by a link sent by mail, since the owner of the account is
   *     verified by mail.</p>
   *
   * @param loginId the login ID
   */
  public void resetPasswordFailures(String loginId) {
    passwordFailureLimit.reset(loginId);
  }

  /**
   * Creates the {@code AuthenticationProvider} which rejects a login ID with too many wrong
   *     passwords. See {@link SplibPasswordFailureLimit#createAuthenticationProvider()}.
   *
   * @return the provider
   */
  public AuthenticationProvider createAuthenticationProvider() {
    return passwordFailureLimit.createAuthenticationProvider();
  }

  /**
   * Creates the {@code AuthenticationSuccessHandler}, which removes the count of wrong passwords
   *     and redirects to {@code defaultSuccessUrl}.
   *
   * @param defaultSuccessUrl the url when the login procedure successfully ended
   * @return the handler
   */
  public AuthenticationSuccessHandler createSuccessHandler(String defaultSuccessUrl) {
    SimpleUrlAuthenticationSuccessHandler defaultHandler =
        new SimpleUrlAuthenticationSuccessHandler(defaultSuccessUrl);
    defaultHandler.setAlwaysUseDefaultTargetUrl(true);

    return (request, response, authentication) -> {
      passwordFailureLimit.reset(authentication.getName());
      defaultHandler.onAuthenticationSuccess(request, response, authentication);
    };
  }

  /**
   * Creates the {@code AuthenticationFailureHandler}, which counts the wrong password and
   *     redirects to {@code failureUrl}.
   *
   * @param failureUrl the url when the login failed
   * @return the handler
   */
  public AuthenticationFailureHandler createFailureHandler(String failureUrl) {
    SimpleUrlAuthenticationFailureHandler defaultHandler =
        new SimpleUrlAuthenticationFailureHandler(failureUrl);

    return (request, response, exception) -> {
      String username = request.getParameter(USERNAME_PARAMETER);
      if (exception instanceof BadCredentialsException && username != null) {
        // UsernamePasswordAuthenticationFilter trims the username too
        passwordFailureLimit.recordFailure(username.trim());
      }

      defaultHandler.onAuthenticationFailure(request, response, exception);
    };
  }
}
