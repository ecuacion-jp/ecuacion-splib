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

import jakarta.servlet.FilterChain;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import jp.ecuacion.splib.core.bean.AuthorizationBean;
import jp.ecuacion.splib.web.login.SplibLoginAttemptLimit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletPath;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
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
 * Tests the filter chain of the login with the limit of wrong passwords
 *     ({@link SplibLoginAttemptLimit}).
 *
 * <p>The details are tested in {@code SplibLoginAttemptLimitTest}.</p>
 */
@DisplayName("SplibWebSecurityConfig: limit of wrong passwords of the login")
class SplibWebSecurityConfigLoginAttemptLimitTest {

  private static final String USER = "user@example.com";
  private static final String PASSWORD = "password";
  private static final String HOME = "/account/home/page";
  private static final String FAILURE_URL = "/public/login/page?error";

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

  private void start(boolean enabled) {
    AnnotationConfigWebApplicationContext ctx = new AnnotationConfigWebApplicationContext();
    MockServletContext servletContext = new MockServletContext();
    ctx.setServletContext(servletContext);
    if (enabled) {
      Map<String, Object> props = new HashMap<>();
      props.put(SplibLoginAttemptLimit.PROPERTY_ATTEMPT_LIMIT_ENABLED, "true");
      ctx.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", props));
    }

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

  @Test
  @DisplayName("enabled: after 10 wrong passwords, the right one fails too, until it's reset")
  void enabled() throws Exception {
    start(true);
    for (int i = 0; i < 10; i++) {
      assertThat(login("wrong")).isEqualTo(FAILURE_URL);
    }

    assertThat(login(PASSWORD)).isEqualTo(FAILURE_URL);
    assertThat(session.getAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isNull();

    ctx().getBean(SplibLoginAttemptLimit.class).resetPasswordFailures(USER);
    assertThat(login(PASSWORD)).isEqualTo(HOME);
  }

  @Test
  @DisplayName("not enabled: wrong passwords are not limited")
  void notEnabled() throws Exception {
    start(false);
    for (int i = 0; i < 11; i++) {
      assertThat(login("wrong")).isEqualTo(FAILURE_URL);
    }

    assertThat(login(PASSWORD)).isEqualTo(HOME);
  }
}
