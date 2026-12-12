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
package jp.ecuacion.splib.rest.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.splib.rest.apikey.SplibApiKeyAuthenticationFilter;
import jp.ecuacion.splib.rest.apikey.SplibApiKeyComparisonMode;
import jp.ecuacion.splib.rest.apikey.SplibApiKeyExpectedValue;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.FilterChainProxy;

/**
 * Verifies that a request with a valid {@code X-Api-Key} passes the whole filter chain of
 *     {@link SplibRestSecurityConfig}, including the authorization which requires the authority
 *     the filter grants.
 */
@DisplayName("SplibRestSecurityConfig: X-Api-Key endpoints")
class SplibRestSecurityConfigApiKeyTest {

  private static final String APP_KEY = "app-key-0123456789";
  private static final String BUILTIN_KEY = "builtin-key-0123456789";

  private final Map<String, String> properties = new HashMap<>();

  @Configuration
  @EnableWebSecurity
  static class AppRestSecurityConfig extends SplibRestSecurityConfig {
    AppRestSecurityConfig() {
      super((apiKeyId, presentedApiKey) -> List
          .of(new SplibApiKeyExpectedValue(APP_KEY, SplibApiKeyComparisonMode.PLAIN)));
    }
  }

  private static class Result {
    private boolean reached;
    private int status;
    private @Nullable String errorMessage;
  }

  @BeforeEach
  void setUp() {
    properties.put("jp.ecuacion.splib.rest.builtin-api-key.password-plain", BUILTIN_KEY);
    PropertiesFileUtil.setApplicationResolver(properties::get);
    PropertiesFileUtil.clearCache();
  }

  @AfterEach
  void tearDown() {
    PropertiesFileUtil.setApplicationResolver(null);
    PropertiesFileUtil.clearCache();
    SecurityContextHolder.clearContext();
  }

  private static Result access(ApplicationContext context, String uri, @Nullable String key)
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
    request.setServletPath(uri);
    if (key != null) {
      request.addHeader(SplibApiKeyAuthenticationFilter.HEADER_API_KEY, key);
    }

    Result result = new Result();
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = (req, res) -> result.reached = true;
    context.getBean(FilterChainProxy.class).doFilter(request, response, chain);
    result.status = response.getStatus();
    result.errorMessage = response.getErrorMessage();
    return result;
  }

  @Test
  @DisplayName("/api/key/**: allows the valid key, rejects a wrong one")
  void appKey() {
    new WebApplicationContextRunner().withUserConfiguration(AppRestSecurityConfig.class)
        .run(ctx -> {
          assertThat(access(ctx, "/api/key/test", APP_KEY).reached).isTrue();

          Result wrong = access(ctx, "/api/key/test", "wrong");
          assertThat(wrong.reached).isFalse();
          assertThat(wrong.status).isEqualTo(401);
        });
  }

  @Test
  @DisplayName("/api/ecuacion-splib/key/**: allows the built-in key, rejects the app's key")
  void builtinKey() {
    new WebApplicationContextRunner().withUserConfiguration(AppRestSecurityConfig.class)
        .run(ctx -> {
          assertThat(access(ctx, "/api/ecuacion-splib/key/test", BUILTIN_KEY).reached).isTrue();

          Result appKey = access(ctx, "/api/ecuacion-splib/key/test", APP_KEY);
          assertThat(appKey.reached).isFalse();
          assertThat(appKey.status).isEqualTo(401);
        });
  }

  @Test
  @DisplayName("/api/ecuacion-splib/key/**: answers 500 when misconfigured, "
      + "without the property keys in the message")
  void builtinKeyMisconfigured() {
    properties.put("jp.ecuacion.splib.rest.builtin-api-key.password-bcrypt", "$2a$10$x");
    new WebApplicationContextRunner().withUserConfiguration(AppRestSecurityConfig.class)
        .run(ctx -> {
          Result result = access(ctx, "/api/ecuacion-splib/key/test", BUILTIN_KEY);
          assertThat(result.reached).isFalse();
          assertThat(result.status).isEqualTo(500);
          assertThat(result.errorMessage).doesNotContain("password");
        });
  }
}
