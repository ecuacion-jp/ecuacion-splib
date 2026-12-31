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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Checks the session of the logged-in user on every request to {@code /account/**} and
 *     {@code /public/**}. See {@link SplibLoginSessionCheck}.
 *
 * <p>{@code /public/**} is also checked since the pages there show the logged-in account too. The
 *     users who didn't log in on the login page (like the admins) are not checked there.</p>
 *
 * <p>It runs after the Spring Security filters, so the requests reaching it have passed the
 *     authorization.</p>
 */
class LoginSessionCheckFilter extends OncePerRequestFilter {

  private static final RequestMatcher ACCOUNT_MATCHER =
      PathPatternRequestMatcher.withDefaults().matcher("/account/**");
  private static final RequestMatcher PUBLIC_MATCHER =
      PathPatternRequestMatcher.withDefaults().matcher("/public/**");

  private final SplibLoginSessionCheck sessionCheck;
  private final String invalidatedPage;

  LoginSessionCheckFilter(SplibLoginSessionCheck sessionCheck, String invalidatedPage) {
    this.sessionCheck = sessionCheck;
    this.invalidatedPage = invalidatedPage;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
      FilterChain filterChain) throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (SplibLoginSessionCheck.isLoggedIn(authentication)) {
      String loginId = Objects.requireNonNull(authentication).getName();
      if (isTarget(request, loginId) && !sessionCheck.isSessionValid(request, loginId)) {
        sessionCheck.logoutAndRedirect(request, response, authentication, invalidatedPage);
        return;
      }
    }

    filterChain.doFilter(request, response);
  }

  private boolean isTarget(HttpServletRequest request, String loginId) {
    return ACCOUNT_MATCHER.matches(request)
        || (PUBLIC_MATCHER.matches(request) && sessionCheck.isRecorded(request, loginId));
  }
}
