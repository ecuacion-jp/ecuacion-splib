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
package jp.ecuacion.splib.web.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import jp.ecuacion.splib.core.bean.AuthorizationBean;
import jp.ecuacion.splib.web.login.SplibLoginAccountProvider;
import jp.ecuacion.splib.web.login.SplibLoginAttemptLimit;
import jp.ecuacion.splib.web.login.SplibLoginSessionCheck;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletPath;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

/**
 * Tests the filter chain of the login with the session check ({@link SplibLoginSessionCheck}).
 *
 * <p>The details are tested in {@code SplibLoginSessionCheckTest}.</p>
 */
@DisplayName("SplibWebSecurityConfig: session check of the login")
class SplibWebSecurityConfigLoginSessionCheckTest {

  private static final String USER = "user@example.com";
  private static final String PASSWORD = "password";
  private static final String HOME = "/account/home/page";
  private static final Map<String, String> ACCOUNTS = new HashMap<>();

  @Configuration
  @EnableWebSecurity
  static class AppConfig extends SplibWebSecurityConfig {

    /** Needed by the matcher of static resources, provided by the auto-configuration in apps. */
    @Bean
    DispatcherServletPath dispatcherServletPath() {
      return () -> "/";
    }

    @Bean
    UserDetailsService userDetailsService() {
      return new InMemoryUserDetailsManager(
          User.withUsername(USER).password(new BCryptPasswordEncoder().encode(PASSWORD))
              .roles("USER").build());
    }

    @Bean
    SplibLoginAccountProvider accountProvider() {
      return ACCOUNTS::get;
    }

    @Override
    protected String getDefaultSuccessUrl() {
      return HOME;
    }

    @Override
    protected String getLoginNeededPage() {
      return "/public/login/page";
    }

    @Override
    protected String getAccessDeniedPage() {
      return "/public/login/page?accessDenied";
    }

    @Override
    protected List<AuthorizationBean> getRoleInfo() {
      return new ArrayList<>();
    }

    @Override
    protected List<AuthorizationBean> getAuthorityInfo() {
      return new ArrayList<>();
    }
  }

  private @Nullable AnnotationConfigWebApplicationContext context;
  private final MockHttpSession session = new MockHttpSession();

  @AfterEach
  void tearDown() {
    AnnotationConfigWebApplicationContext ctx = context;
    if (ctx != null) {
      ctx.close();
    }

    SecurityContextHolder.clearContext();
  }

  private void start(boolean enabled, boolean limitEnabled) {
    ACCOUNTS.put(USER, "stamp1");
    AnnotationConfigWebApplicationContext ctx = new AnnotationConfigWebApplicationContext();
    MockServletContext servletContext = new MockServletContext();
    ctx.setServletContext(servletContext);
    Map<String, Object> props = new HashMap<>();
    props.put(SplibLoginSessionCheck.PROPERTY_SESSION_CHECK_ENABLED, enabled);
    props.put(SplibLoginAttemptLimit.PROPERTY_ATTEMPT_LIMIT_ENABLED, limitEnabled);
    ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));

    ctx.register(AppConfig.class);
    ctx.refresh();
    servletContext.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE,
        ctx);
    context = ctx;
  }

  private AnnotationConfigWebApplicationContext ctx() {
    return Objects.requireNonNull(context);
  }

  private @Nullable String perform(String method, String uri, Map<String, String> params,
      @Nullable AtomicReference<@Nullable String> csrfHolder) throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest(ctx().getServletContext(), method, uri);
    request.setServletPath(uri);
    request.setSession(session);
    params.forEach(request::addParameter);
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain chain = (req, res) -> {
      if (csrfHolder != null
          && req.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
        csrfHolder.set(token.getToken());
      }
    };
    ctx().getBean("springSecurityFilterChain", FilterChainProxy.class)
        .doFilter(request, response, chain);
    return response.getRedirectedUrl();
  }

  /** Logs in and returns the url redirected to. */
  private @Nullable String login(String password) throws Exception {
    AtomicReference<@Nullable String> csrf = new AtomicReference<>();
    perform("GET", "/public/login/page", Map.of(), csrf);
    return perform("POST", "/public/login/action",
        Map.of(SplibLoginAttemptLimit.USERNAME_PARAMETER, USER, "login.password", password,
            "_csrf", Objects.requireNonNull(csrf.get())),
        null);
  }

  private FilterRegistrationBean<?> registration() {
    return ctx().getBean("splibLoginSessionCheckFilter", FilterRegistrationBean.class);
  }

  /** Returns whether the session of the logged-in user can still be used on the next request. */
  private boolean isSessionUsable() throws Exception {
    MockHttpServletRequest request =
        new MockHttpServletRequest(ctx().getServletContext(), "GET", HOME);
    request.setServletPath(HOME);
    request.setSession(session);
    SecurityContextHolder.setContext((SecurityContext) Objects.requireNonNull(session
        .getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)));
    MockHttpServletResponse response = new MockHttpServletResponse();
    boolean[] reached = {false};
    Filter filter = Objects.requireNonNull(registration().getFilter());
    filter.doFilter(request, response, (req, res) -> reached[0] = true);
    if (!reached[0]) {
      assertThat(response.getRedirectedUrl())
          .isEqualTo("/public/login/page?logoutDoneBecauseAccountChanged");
    }

    return reached[0];
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  @DisplayName("enabled: logs out when the account has changed, with and without the limit")
  void enabled(boolean limitEnabled) throws Exception {
    start(true, limitEnabled);
    assertThat(registration().isEnabled()).isTrue();
    assertThat(login(PASSWORD)).isEqualTo(HOME);
    assertThat(isSessionUsable()).isTrue();

    ACCOUNTS.put(USER, "stamp2");
    assertThat(isSessionUsable()).isFalse();
  }

  @Test
  @DisplayName("not enabled: the filter is not registered and the login works as before")
  void notEnabled() throws Exception {
    start(false, false);
    assertThat(registration().isEnabled()).isFalse();
    ACCOUNTS.clear();
    assertThat(login(PASSWORD)).isEqualTo(HOME);
    assertThat(session.getAttribute("jp.ecuacion.splib.web.login.loginId")).isNull();
  }
}
