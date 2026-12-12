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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

@DisplayName("SplibLoginAttemptLimit")
class SplibLoginAttemptLimitTest {

  private static final String USER = "user@example.com";
  private static final String FAILURE_URL = "/public/login/page?error";

  private final UserDetailsService userDetailsService = new InMemoryUserDetailsManager(
      User.withUsername(USER).password("{noop}password").roles("USER").build());

  private SplibLoginAttemptLimit limit(boolean enabled,
      @Nullable UserDetailsService userDetailsService) {
    return new SplibLoginAttemptLimit(new MockEnvironment().withProperty(
        SplibLoginAttemptLimit.PROPERTY_ATTEMPT_LIMIT_ENABLED, String.valueOf(enabled)),
        () -> userDetailsService);
  }

  private void fail(AuthenticationFailureHandler handler, String username) throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addParameter(SplibLoginAttemptLimit.USERNAME_PARAMETER, username);
    handler.onAuthenticationFailure(request, new MockHttpServletResponse(),
        new BadCredentialsException("wrong"));
  }

  private void authenticate(SplibLoginAttemptLimit limit, String username) {
    limit.createAuthenticationProvider()
        .authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, "password"));
  }

  @Test
  @DisplayName("is not enabled by default")
  void notEnabledByDefault() {
    assertThat(new SplibLoginAttemptLimit(new MockEnvironment(), () -> null).isEnabled())
        .isFalse();
  }

  @Test
  @DisplayName("10 wrong passwords lock the login ID, without checking the password")
  void locked() throws Exception {
    SplibLoginAttemptLimit limit = limit(true, userDetailsService);
    AuthenticationFailureHandler handler = limit.createFailureHandler(FAILURE_URL);
    for (int i = 0; i < 9; i++) {
      fail(handler, " " + USER + " ");
    }

    authenticate(limit, USER);
    fail(handler, USER);
    assertThatThrownBy(() -> authenticate(limit, USER)).isInstanceOf(LockedException.class);
  }

  @Test
  @DisplayName("the wrong passwords of a login ID not found by UserDetailsService "
      + "are not counted")
  void notFoundNotCounted() throws Exception {
    SplibLoginAttemptLimit limit = limit(true, userDetailsService);
    AuthenticationFailureHandler handler = limit.createFailureHandler(FAILURE_URL);
    for (int i = 0; i < 20; i++) {
      fail(handler, "nobody@example.com");
    }

    authenticate(limit, "nobody@example.com");
  }

  @Test
  @DisplayName("without UserDetailsService, every login ID is counted")
  void withoutUserDetailsService() throws Exception {
    SplibLoginAttemptLimit limit = limit(true, null);
    AuthenticationFailureHandler handler = limit.createFailureHandler(FAILURE_URL);
    for (int i = 0; i < 10; i++) {
      fail(handler, "nobody@example.com");
    }

    assertThatThrownBy(() -> authenticate(limit, "nobody@example.com"))
        .isInstanceOf(LockedException.class);
  }

  @Test
  @DisplayName("resetPasswordFailures and the login remove the count")
  void reset() throws Exception {
    SplibLoginAttemptLimit limit = limit(true, userDetailsService);
    AuthenticationFailureHandler handler = limit.createFailureHandler(FAILURE_URL);
    for (int i = 0; i < 10; i++) {
      fail(handler, USER);
    }

    limit.resetPasswordFailures(USER);
    authenticate(limit, USER);

    for (int i = 0; i < 9; i++) {
      fail(handler, USER);
    }

    MockHttpServletResponse response = new MockHttpServletResponse();
    limit.createSuccessHandler("/account/home/page").onAuthenticationSuccess(
        new MockHttpServletRequest(), response,
        UsernamePasswordAuthenticationToken.authenticated(USER, null, java.util.List.of()));
    assertThat(response.getRedirectedUrl()).isEqualTo("/account/home/page");

    fail(handler, USER);
    authenticate(limit, USER);
  }

  @Test
  @DisplayName("the failure handler redirects to the failure url")
  void redirect() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    limit(true, userDetailsService).createFailureHandler(FAILURE_URL).onAuthenticationFailure(
        new MockHttpServletRequest(), response, new BadCredentialsException("wrong"));
    assertThat(response.getRedirectedUrl()).isEqualTo(FAILURE_URL);
  }
}
