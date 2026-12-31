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

import jakarta.servlet.FilterChain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.switchuser.SwitchUserGrantedAuthority;

/** Tests {@link SplibLoginSessionCheck} and its filter. */
@DisplayName("SplibLoginSessionCheck")
class SplibLoginSessionCheckTest {

  private static final String USER = "user@example.com";
  private static final String PAGE = "/public/login/page?logoutDoneBecauseAccountChanged";
  private static final String FAILURE_URL = "/public/login/page?error";

  private final Map<String, String> accounts = new HashMap<>();
  private final SplibLoginSessionCheck check = new SplibLoginSessionCheck(enabledEnvironment(),
      accounts::get);
  private MockHttpSession session = new MockHttpSession();
  private final Authentication user = authentication(USER);

  private static MockEnvironment enabledEnvironment() {
    return new MockEnvironment()
        .withProperty(SplibLoginSessionCheck.PROPERTY_SESSION_CHECK_ENABLED, "true");
  }

  private static Authentication authentication(String name) {
    return UsernamePasswordAuthenticationToken.authenticated(name, null,
        List.of(new SimpleGrantedAuthority("ROLE_EDITOR")));
  }

  @BeforeEach
  void setUp() throws Exception {
    accounts.put(USER, "EDITOR\nhash1");
    assertThat(login()).isEqualTo("/home");
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private @Nullable String login() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    check.createSuccessHandler((req, res, auth) -> res.sendRedirect("/home"), FAILURE_URL)
        .onAuthenticationSuccess(request, response, user);
    return response.getRedirectedUrl();
  }

  /** Returns the url redirected to, or {@code null} when the request reached the next filter. */
  private @Nullable String doFilter(@Nullable Authentication authentication, String uri)
      throws Exception {
    SecurityContextHolder.getContext().setAuthentication(authentication);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
    request.setServletPath(uri);
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    boolean[] reached = {false};
    FilterChain chain = (req, res) -> reached[0] = true;
    check.createFilter(PAGE).doFilter(request, response, chain);
    return reached[0] ? null : Objects.requireNonNull(response.getRedirectedUrl());
  }

  @Test
  @DisplayName("passes while the account has not changed")
  void valid() throws Exception {
    assertThat(doFilter(user, "/account/home/page")).isNull();
    assertThat(doFilter(user, "/public/home/page")).isNull();
  }

  @Test
  @DisplayName("logs out when the stamp has changed")
  void stampChanged() throws Exception {
    accounts.put(USER, "READ_ONLY\nhash1");
    assertThat(doFilter(user, "/account/home/page")).isEqualTo(PAGE);
    assertThat(session.isInvalid()).isTrue();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  @DisplayName("logs out when the account cannot log in anymore, on /public/** too")
  void accountUnavailable() throws Exception {
    accounts.remove(USER);
    assertThat(doFilter(user, "/public/home/page")).isEqualTo(PAGE);
  }

  @Test
  @DisplayName("logs out on /account/** when the login is not recorded in the session")
  void notRecorded() throws Exception {
    session = new MockHttpSession();
    assertThat(doFilter(user, "/account/home/page")).isEqualTo(PAGE);
  }

  @Test
  @DisplayName("does not check the users who didn't log in on the login page, on other paths")
  void others() throws Exception {
    accounts.clear();
    assertThat(doFilter(null, "/account/home/page")).isNull();
    assertThat(doFilter(authentication("admin@example.com"), "/public/home/page")).isNull();
    assertThat(doFilter(user, "/admin/home/page")).isNull();
  }

  @Test
  @DisplayName("does not check the user switched to")
  void switchedUser() throws Exception {
    accounts.clear();
    Authentication switched = UsernamePasswordAuthenticationToken.authenticated(USER, null,
        List.of(new SwitchUserGrantedAuthority("ROLE_PREVIOUS_ADMINISTRATOR",
            authentication("admin@example.com"))));
    assertThat(doFilter(switched, "/account/home/page")).isNull();
  }

  @Test
  @DisplayName("recordSessionStamp keeps the session of the user who changed the own password")
  void recordSessionStamp() throws Exception {
    accounts.put(USER, "EDITOR\nhash2");
    SecurityContextHolder.getContext().setAuthentication(user);
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    check.recordSessionStamp(request);

    assertThat(doFilter(user, "/account/home/page")).isNull();
  }

  @Test
  @DisplayName("recordSessionStamp does nothing for the users who didn't log in on the login page")
  void recordSessionStampOfOthers() {
    MockHttpSession adminSession = new MockHttpSession();
    accounts.put("admin@example.com", "ADMIN");
    SecurityContextHolder.getContext().setAuthentication(authentication("admin@example.com"));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(adminSession);
    check.recordSessionStamp(request);

    assertThat(adminSession.getAttributeNames().hasMoreElements()).isFalse();
  }

  @Test
  @DisplayName("the login fails when the provider does not find the account")
  void loginNotFound() throws Exception {
    accounts.clear();
    assertThat(login()).isEqualTo(FAILURE_URL);
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  @DisplayName("needs a provider only when it's enabled")
  void provider() {
    assertThatThrownBy(() -> new SplibLoginSessionCheck(enabledEnvironment(), null))
        .isInstanceOf(IllegalStateException.class);
    SplibLoginSessionCheck disabled = new SplibLoginSessionCheck(new MockEnvironment(), null);
    MockHttpServletRequest request = new MockHttpServletRequest();
    disabled.recordSessionStamp(request);

    assertThat(disabled.isEnabled()).isFalse();
    assertThat(disabled.recordLogin(request, USER)).isTrue();
    assertThat(request.getSession(false)).isNull();
  }
}
