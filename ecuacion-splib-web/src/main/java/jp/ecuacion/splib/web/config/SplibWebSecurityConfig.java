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

import jakarta.servlet.Filter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import jp.ecuacion.splib.core.bean.AuthorizationBean;
import jp.ecuacion.splib.web.login.SplibLoginAccountProvider;
import jp.ecuacion.splib.web.login.SplibLoginAttemptLimit;
import jp.ecuacion.splib.web.login.SplibLoginSessionCheck;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.security.autoconfigure.web.servlet.PathRequest;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

/**
 * Provides the abstract SecurityConfig class.
 *
 * <p>Since using this class is not mandatory in the library,
 *     it's abstract and It has no annotations to be recognized as it.
 *     If you want to use this, create a new class
 *     which extends it and put class annotations on the new class:
 *     {@code Configuration} and {@code EnableWebSecurity}.</p>
 *
 * <p>To enable Google / Apple social login, extend
 *     {@link SplibOauth2WebSecurityConfig} instead, which adds OAuth2 login
 *     on top of this class.</p>
 *
 * <p><strong>Limit of wrong passwords.</strong> It can be enabled by
 *     {@code jp.ecuacion.splib.web.login.attempt-limit.enabled}. See
 *     {@link SplibLoginAttemptLimit}, which is registered as a bean by this class.</p>
 *
 * <p><strong>Session check.</strong> The sessions whose account has been invalidated or changed
 *     since the login can be logged out by
 *     {@code jp.ecuacion.splib.web.login.session-check.enabled}. See
 *     {@link SplibLoginSessionCheck}, which is registered as a bean by this class.</p>
 *
 * <p><strong>The admins.</strong> When {@code SplibWebSecurityConfigForAdmin} is also used, the
 *     app's {@code UserDetailsService} must tell the admins from the others by the path of the
 *     request (the login page of the admins is {@code /public/adminLogin/**}), and must not
 *     return the admins on the login page of this class. Both login pages share the
 *     {@code UserDetailsService}, so otherwise an admin could log in on the login page of this
 *     class, which the protection of the admin login (the login code, the session check and the
 *     limit of wrong passwords of the admin login) doesn't cover.</p>
 */
public abstract class SplibWebSecurityConfig {

  /**
   * Defines the string for the role "ACCOUNT_FULL_ACCESS".
   */
  public static final String ACCOUNT_FULL_ACCESS = "ACCOUNT_FULL_ACCESS";

  /**
   * The order of the filter of the session check ({@link SplibLoginSessionCheck}), which must be
   *     after the one of the Spring Security filters.
   *
   * <p>If you change {@code spring.security.filter.order}, it must stay after it.</p>
   */
  public static final int SESSION_CHECK_FILTER_ORDER =
      SecurityFilterProperties.DEFAULT_FILTER_ORDER + 1;

  private static final String LOGIN_FAILURE_URL = "/public/login/page?error";

  private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

  /**
   * Constructs a new instance.
   */
  protected SplibWebSecurityConfig() {}

  /**
   * Returns whether form login is enabled for this application.
   *
   * <p>Returns {@code true} by default.
   *     No-login applications should override this via
   *     {@link SplibWebSecurityConfigForNoLogin} which returns {@code false},
   *     causing {@code formLogin} and {@code logout} to be disabled in
   *     {@link #filterChain(HttpSecurity, SplibLoginAttemptLimit, SplibLoginSessionCheck)}.</p>
   *
   * @return {@code true} if login is enabled
   */
  protected boolean isLoginEnabled() {
    return true;
  }

  /**
   * Returns the url when the login procedure successfully ended.
   */
  protected abstract String getDefaultSuccessUrl();

  /**
   * Returns the url when the login needed page when there is no logged in account in the session.
   *
   * <p>If this page doesn't exist,
   *     {@code org.thymeleaf.exceptions.TemplateInputException} occurs.</p>
   */
  protected abstract String getLoginNeededPage();

  /**
   * Returns the url when the access denied page is accessed.
   *
   * <p>This happens in the case of non-exist url access and csrf token error.</p>
   */
  protected abstract String getAccessDeniedPage();

  /**
   * Returns the page to redirect to after the session is logged out by the session check
   *     ({@link SplibLoginSessionCheck}).
   *
   * <p>The login page shows the message when it has the parameter
   *     {@code logoutDoneBecauseAccountChanged}.</p>
   *
   * @return the path without the context path
   */
  protected String getSessionInvalidatedPage() {
    return "/public/login/page?logoutDoneBecauseAccountChanged";
  }

  /**
   * Returns the role list of {@code AuthorizationBean}.
   *
   * <p>There's a reserved role: {@code ACCOUNT_FULL_ACCESS}.
   *     This offers full access to /account/**
   *     so it's easily used for power user.</p>
   *
   * <p>Don't add the roles of admins ({@code SplibWebSecurityConfigForAdmin}) here.
   *     The protection of the admin login (the login code and the session check) applies to
   *     {@code /admin/**} only, so an admin waiting for the login code could use the pages here
   *     without entering it.</p>
   *
   * @return the role list of AuthorizationBean
   */
  protected abstract @Nullable List<AuthorizationBean> getRoleInfo();

  /**
   * Returns the authority list of {@code AuthorizationBean}.
   *
   * @return the authority list of AuthorizationBean, or {@code null} if not used
   */
  protected abstract @Nullable List<AuthorizationBean> getAuthorityInfo();

  @Bean
  PasswordEncoder passwordEncoder() {
    return passwordEncoder;
  }

  /**
   * Provides the limit of wrong passwords of the login. See {@link SplibLoginAttemptLimit}.
   *
   * @param environment environment
   * @param userDetailsService the app's {@code UserDetailsService}
   * @return the limit
   */
  @Bean
  SplibLoginAttemptLimit splibLoginAttemptLimit(Environment environment,
      ObjectProvider<UserDetailsService> userDetailsService) {
    return new SplibLoginAttemptLimit(environment, userDetailsService::getIfUnique);
  }

  /**
   * Provides the session check of the login. See {@link SplibLoginSessionCheck}.
   *
   * @param environment environment
   * @param accountProvider the provider of accounts, implemented by the app
   * @return the session check
   */
  @Bean
  SplibLoginSessionCheck splibLoginSessionCheck(Environment environment,
      ObjectProvider<SplibLoginAccountProvider> accountProvider) {
    return new SplibLoginSessionCheck(environment, accountProvider.getIfAvailable());
  }

  /**
   * Registers the filter of the session check, which is enabled only when
   *     {@code jp.ecuacion.splib.web.login.session-check.enabled} is {@code true}.
   *
   * @param sessionCheck sessionCheck
   * @return the registration of the filter
   */
  @Bean
  FilterRegistrationBean<@NonNull Filter> splibLoginSessionCheckFilter(
      SplibLoginSessionCheck sessionCheck) {
    FilterRegistrationBean<@NonNull Filter> registration =
        new FilterRegistrationBean<>(sessionCheck.createFilter(getSessionInvalidatedPage()));
    registration.setOrder(SESSION_CHECK_FILTER_ORDER);
    registration.setEnabled(sessionCheck.isEnabled());
    return registration;
  }

  /**
   * Adds security settings to the {@code HttpSecurity} object.
   *
   * <p>Matches {@code anyRequest()} — every path not already claimed by a more specific,
   *     lower-{@code @Order} chain ({@code SplibWebSecurityConfigForAdmin}'s {@code @Order(21)},
   *     {@code SplibBuiltinAdminSecurityConfig}'s {@code @Order(22)}, and, when
   *     {@code ecuacion-splib-rest} is also used, its {@code @Order(11)}-{@code (14)} chains for
   *     {@code /api/**}) falls through to this one, which ends in {@code anyRequest().denyAll()}
   *     — so this is effectively the application's catch-all.</p>
   *
   * <p>{@code @Order(29)} — the last number in this class's own {@code 21}-{@code 29} range (see
   *     {@code SplibRestSecurityConfig}'s javadoc for the two modules' reserved ranges) — is
   *     deliberately explicit (rather than left as the implicit {@code Ordered.LOWEST_PRECEDENCE}
   *     default) so that {@code jp.ecuacion.splib.rest.config.SplibRestSecurityConfig}'s own
   *     {@code /**} catch-all — added there specifically for apps that use
   *     {@code ecuacion-splib-rest} <em>without</em> this class, which would otherwise have no
   *     final catch-all at all — stays at a strictly lower priority than this one. That way, an
   *     app using both modules together still gets this class's real
   *     {@code permitAll}/{@code denyAll} policy for its non-{@code /api} pages, rather than an
   *     unconditional {@code denyAll} from the rest module's fallback.</p>
   */
  @Order(29)
  @Bean
  SecurityFilterChain filterChain(HttpSecurity http, SplibLoginAttemptLimit attemptLimit,
      SplibLoginSessionCheck sessionCheck) throws Exception {

    http.httpBasic(basic -> basic.disable());

    if (isLoginEnabled() && attemptLimit.isEnabled()) {
      http.formLogin(login -> login.loginPage(getLoginNeededPage())
          .loginProcessingUrl("/public/login/action")
          .usernameParameter(SplibLoginAttemptLimit.USERNAME_PARAMETER)
          .passwordParameter("login.password")
          .successHandler(withSessionCheck(sessionCheck,
              attemptLimit.createSuccessHandler(getDefaultSuccessUrl())))
          .failureHandler(attemptLimit.createFailureHandler(LOGIN_FAILURE_URL)));
      http.authenticationProvider(attemptLimit.createAuthenticationProvider());

      configureOauth2Login(http);

    } else if (isLoginEnabled()) {
      http.formLogin(login -> login.loginPage(getLoginNeededPage())
          .loginProcessingUrl("/public/login/action")
          .usernameParameter(SplibLoginAttemptLimit.USERNAME_PARAMETER)
          .passwordParameter("login.password")
          .successHandler(withSessionCheck(sessionCheck, createDefaultSuccessHandler()))
          .failureUrl(LOGIN_FAILURE_URL));

      configureOauth2Login(http);
    } else {
      http.formLogin(login -> login.disable());
    }

    http.authorizeHttpRequests(
        requests -> requests.requestMatchers(PathRequest.toStaticResources().atCommonLocations())
            .permitAll().requestMatchers("/public/**").permitAll()
            .requestMatchers("/ecuacion-splib/public/**").permitAll()
            // Used when impersonated users exit
            .requestMatchers("/account/exitUser").permitAll());

    // Reserved role: ACCOUNT_FULL_ACCESS can be used if you want an account to have the open
    // permission to all page for like group administrator.
    List<AuthorizationBean> roleList = getRoleInfo() == null ? new ArrayList<>()
        : new ArrayList<>(
            getRoleInfo() == null ? new ArrayList<>() : Objects.requireNonNull(getRoleInfo()));
    roleList.add(new AuthorizationBean("/account/**", ACCOUNT_FULL_ACCESS));
    for (AuthorizationBean bean : roleList) {

      // ACCOUNT_FULL_ACCESS needs to be added to Authorization settings for each page to keep the
      // permission to access the page.
      // It might be each app's task but this is a complicated function so the permission for
      // ACCOUNT_FULL_ACCESS is automatically granted here.
      http.authorizeHttpRequests(requests -> requests.requestMatchers(bean.getRequestMatchers())
          .hasAnyRole(bean.addAndGetRolesOrAuthorities(ACCOUNT_FULL_ACCESS)));
    }

    if (getAuthorityInfo() != null) {
      for (AuthorizationBean bean : Objects.requireNonNull(getAuthorityInfo())) {
        http.authorizeHttpRequests(requests -> requests.requestMatchers(bean.getRequestMatchers())
            .hasAnyAuthority(bean.getRolesOrAuthorities()));
      }
    }

    http.authorizeHttpRequests(requests -> requests.anyRequest().denyAll());

    if (isLoginEnabled()) {
      http.logout(logout -> logout.logoutUrl("/public/logout")
          .logoutSuccessUrl("/public/login/page?logoutDone"));
    }

    http.exceptionHandling(handling -> handling.accessDeniedPage(getAccessDeniedPage())
        .authenticationEntryPoint(getAuthenticationEntryPoint()));

    return http.build();
  }

  /** Is the same as the one of {@code defaultSuccessUrl(url, true)}. */
  private AuthenticationSuccessHandler createDefaultSuccessHandler() {
    SavedRequestAwareAuthenticationSuccessHandler handler =
        new SavedRequestAwareAuthenticationSuccessHandler();
    handler.setDefaultTargetUrl(getDefaultSuccessUrl());
    handler.setAlwaysUseDefaultTargetUrl(true);
    return handler;
  }

  private static AuthenticationSuccessHandler withSessionCheck(
      SplibLoginSessionCheck sessionCheck, AuthenticationSuccessHandler handler) {
    return sessionCheck.isEnabled()
        ? sessionCheck.createSuccessHandler(handler, LOGIN_FAILURE_URL) : handler;
  }

  /**
   * Returns the {@code AuthenticationEntryPoint}, which is called when a page that requires
   * login is accessed without login.
   *
   * <p>Redirects to {@link #getAccessDeniedPage()} by default.
   *     Override this to change the destination, for example to the login page.</p>
   *
   * <p>The original request is saved by Spring Security's {@code RequestCache}
   *     before this entry point is called, regardless of the entry point,
   *     so the user is redirected back to it after OAuth2 login.</p>
   *
   * @return the {@code AuthenticationEntryPoint}
   */
  protected AuthenticationEntryPoint getAuthenticationEntryPoint() {
    return (request, response, authException) -> response
        .sendRedirect(request.getContextPath() + getAccessDeniedPage());
  }

  /**
   * Configures oauth2Login. No-op by default; overridden by
   * {@link SplibOauth2WebSecurityConfig} for applications that use Google / Apple SSO.
   */
  protected void configureOauth2Login(HttpSecurity http) throws Exception {}
}
