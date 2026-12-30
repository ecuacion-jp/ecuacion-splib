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

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Objects;
import jp.ecuacion.lib.core.logging.DetailLogger;
import jp.ecuacion.splib.web.util.internal.SessionStampUtil;
import jp.ecuacion.splib.webmvc.util.SwitchUserUtil;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

/**
 * Logs out the sessions of the login ({@code SplibWebSecurityConfig}) whose account has changed
 *     since the login.
 *
 * <p>Roles are kept in the session from the login, so without it, invalidating an account or
 *     changing its role or password does not affect the sessions already logged in.</p>
 *
 * <p>It's a bean registered by {@code SplibWebSecurityConfig}, and enabled by
 *     {@code jp.ecuacion.splib.web.login.session-check.enabled} (default: {@code false}). It
 *     needs a {@link SplibLoginAccountProvider} bean. It covers both the login by ID and
 *     password, and the OAuth2 login of {@code SplibOauth2WebSecurityConfig}.</p>
 *
 * <p>On every request of a logged-in user to {@code /account/**} and {@code /public/**}, the
 *     session is logged out when the account cannot log in anymore or its stamp has changed since
 *     the login, and the user is redirected to the login page with a message (the page can be
 *     changed by {@code SplibWebSecurityConfig#getSessionInvalidatedPage()}). The request itself
 *     is not processed.</p>
 *
 * <p>While switched to another user, the user switched to is not checked, since admins may switch
 *     to users who cannot log in. The admin who started it is checked by the session check of the
 *     admin login ({@code jp.ecuacion.splib.web.admin-login.session-check.enabled}), which also
 *     checks {@code /admin/**}.</p>
 *
 * <p>Apps call {@link #recordSessionStamp(HttpServletRequest)} after a user changes the own
 *     values used in the stamp, like the password, to keep the session.</p>
 */
public class SplibLoginSessionCheck {

  /** The property to enable the session check. */
  public static final String PROPERTY_SESSION_CHECK_ENABLED =
      "jp.ecuacion.splib.web.login.session-check.enabled";

  private static final String SESSION_KEY_PREFIX = "jp.ecuacion.splib.web.login.";
  private static final String SESSION_KEY_LOGIN_ID = SESSION_KEY_PREFIX + "loginId";
  private static final String SESSION_KEY_STAMP = SESSION_KEY_PREFIX + "stamp";

  private final DetailLogger detailLog = new DetailLogger(this);

  private final boolean enabled;
  private final @Nullable SplibLoginAccountProvider accountProvider;

  /**
   * Constructs a new instance with {@code environment} and {@code accountProvider}.
   *
   * @param environment the environment to read the property from
   * @param accountProvider the provider of accounts, may be {@code null} when it's not enabled
   * @throws IllegalStateException if it's enabled without {@code accountProvider}
   */
  public SplibLoginSessionCheck(Environment environment,
      @Nullable SplibLoginAccountProvider accountProvider) {
    this.enabled = environment.getProperty(PROPERTY_SESSION_CHECK_ENABLED, Boolean.class, false);
    if (enabled && accountProvider == null) {
      throw new IllegalStateException("A bean of SplibLoginAccountProvider is needed when "
          + PROPERTY_SESSION_CHECK_ENABLED + " is true.");
    }

    this.accountProvider = accountProvider;
  }

  /**
   * Returns whether the session check is enabled.
   *
   * @return {@code true} if the session check is enabled
   */
  public boolean isEnabled() {
    return enabled;
  }

  // ---------------------------------------------------------------------------------------------
  // called by apps
  // ---------------------------------------------------------------------------------------------

  /**
   * Records the current state of the logged-in user to the session again.
   *
   * <p>Call it after the user changes the own password, so that the session of the user is not
   *     logged out by the session check (the other sessions of the user are logged out). Does
   *     nothing unless the session check is enabled, or when the request is not of the user who
   *     logged in on the login page (like the admins and while switched to another user).</p>
   *
   * @param request the request of the user
   */
  public void recordSessionStamp(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (!enabled || !isLoggedIn(authentication)) {
      return;
    }

    String loginId = Objects.requireNonNull(authentication).getName();
    HttpSession session = request.getSession(false);
    if (session == null || !loginId.equals(session.getAttribute(SESSION_KEY_LOGIN_ID))) {
      return;
    }

    String stampSource = requireAccountProvider().findStampSource(loginId);
    if (stampSource != null) {
      session.setAttribute(SESSION_KEY_STAMP, SessionStampUtil.stamp(stampSource));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // called by splib
  // ---------------------------------------------------------------------------------------------

  /**
   * Records the state of the user who has just logged in to the session. Does nothing unless the
   *     session check is enabled.
   *
   * @param request the request of the login
   * @param loginId the login ID
   * @return {@code false} if the session check is enabled and the account is not found or cannot
   *     log in, in which case the session is logged out on the next request
   */
  public boolean recordLogin(HttpServletRequest request, String loginId) {
    if (!enabled) {
      return true;
    }

    HttpSession session = request.getSession();
    session.setAttribute(SESSION_KEY_LOGIN_ID, loginId);
    String stampSource = requireAccountProvider().findStampSource(loginId);
    if (stampSource == null) {
      // The login accepted the account, but SplibLoginAccountProvider did not.
      session.removeAttribute(SESSION_KEY_STAMP);
      detailLog.warn("The account which logged in was not found by SplibLoginAccountProvider, "
          + "so the session is logged out.");
      return false;
    }

    session.setAttribute(SESSION_KEY_STAMP, SessionStampUtil.stamp(stampSource));
    return true;
  }

  /**
   * Creates the {@code AuthenticationSuccessHandler}, which records the state to the session and
   *     calls {@code delegate}.
   *
   * @param delegate the handler to redirect to the page after the login
   * @param failureUrl the url when the account is not found or cannot log in
   * @return the handler
   */
  public AuthenticationSuccessHandler createSuccessHandler(AuthenticationSuccessHandler delegate,
      String failureUrl) {
    return (request, response, authentication) -> {
      if (!recordLogin(request, authentication.getName())) {
        logoutAndRedirect(request, response, authentication, failureUrl);
        return;
      }

      delegate.onAuthenticationSuccess(request, response, authentication);
    };
  }

  /**
   * Creates the filter of the session check.
   *
   * <p>Registered by {@code SplibWebSecurityConfig} after the Spring Security filters.</p>
   *
   * @param invalidatedPage the page to redirect to after the logout
   * @return the filter
   */
  public Filter createFilter(String invalidatedPage) {
    return new LoginSessionCheckFilter(this, invalidatedPage);
  }

  // ---------------------------------------------------------------------------------------------
  // called by LoginSessionCheckFilter
  // ---------------------------------------------------------------------------------------------

  /** Returns whether the request is of a logged-in user, not while switched to another user. */
  static boolean isLoggedIn(@Nullable Authentication authentication) {
    return authentication != null && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken)
        && !SwitchUserUtil.isSwitchedUser(authentication);
  }

  /** Returns whether the user of {@code loginId} logged in on the login page. */
  boolean isRecorded(HttpServletRequest request, String loginId) {
    HttpSession session = request.getSession(false);
    return session != null && loginId.equals(session.getAttribute(SESSION_KEY_LOGIN_ID));
  }

  /** Returns whether the session of the user of {@code loginId} can still be used. */
  boolean isSessionValid(HttpServletRequest request, String loginId) {
    if (!isRecorded(request, loginId)) {
      return false;
    }

    String stampSource = requireAccountProvider().findStampSource(loginId);
    return stampSource != null && SessionStampUtil.stamp(stampSource)
        .equals(request.getSession().getAttribute(SESSION_KEY_STAMP));
  }

  void logoutAndRedirect(HttpServletRequest request, HttpServletResponse response,
      @Nullable Authentication authentication, String path) throws IOException {
    new SecurityContextLogoutHandler().logout(request, response, authentication);
    response.sendRedirect(request.getContextPath() + path);
  }

  private SplibLoginAccountProvider requireAccountProvider() {
    return Objects.requireNonNull(accountProvider);
  }
}
