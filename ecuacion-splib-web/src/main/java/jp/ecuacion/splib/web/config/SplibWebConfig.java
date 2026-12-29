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

import jakarta.servlet.SessionTrackingMode;
import java.util.Collections;
import jp.ecuacion.splib.web.botguard.SplibBotGuard;
import jp.ecuacion.splib.web.interceptor.AccessLoggingInterceptor;
import jp.ecuacion.splib.web.interceptor.LoggingInterceptor;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Provides configs for web.
 *
 * <p>It also provides the feature to persist jsessionId to cookie
 *     to avoid jsessionId from emerging in url.</p>
 *
 * <p><strong>Secure cookie attribute / reverse proxy TLS termination.</strong> This class does
 *     not set {@code server.servlet.session.cookie.secure=true}, nor register a
 *     {@code ForwardedHeaderFilter} (or enable {@code server.request.header.forwarded.strategy}).
 *     In the common deployment where TLS is terminated at a reverse proxy and the application
 *     itself only ever sees plain HTTP from that proxy, leaving both unset means the session cookie is
 *     issued without the {@code Secure} attribute (so it could be sent over a plaintext
 *     connection if one is ever reached), and {@code HttpServletRequest#isSecure()} / redirect
 *     URL generation see the connection as insecure even though the original client request was
 *     HTTPS. If your application is deployed behind such a proxy, set both
 *     {@code server.servlet.session.cookie.secure=true} and
 *     {@code server.request.header.forwarded.strategy=web-server} yourself — the proxy must also
 *     be configured to set the {@code X-Forwarded-Proto} header (or equivalent) for the latter to
 *     have any effect. The address recorded in the audit log
 *     ({@code jp.ecuacion.splib.webmvc.audit}) is {@code HttpServletRequest#getRemoteAddr()} too,
 *     so without {@code server.request.header.forwarded.strategy} it is the proxy's address,
 *     not the client's.</p>
 *
 * <p>Use {@code web-server} (Tomcat's {@code RemoteIpValve}), not {@code framework}
 *     ({@code ForwardedHeaderFilter}). {@code web-server} trusts {@code X-Forwarded-*} only from
 *     the internal proxies ({@code server.tomcat.remoteip.internal-proxies}) and takes the client
 *     address from the right of {@code X-Forwarded-For}. {@code framework} takes the left-most
 *     address from any caller, which the client can choose when the proxy appends to the header
 *     (like nginx's {@code $proxy_add_x_forwarded_for}), so the address recorded in the audit
 *     log, and the address counted by the rate limit of API keys of {@code ecuacion-splib-rest},
 *     can be forged.</p>
 *
 * <p>{@code jp.ecuacion.splib.webmvc.audit} is scanned for the audit log, which registers nothing
 *     unless {@code jp.ecuacion.splib.core.audit-log.enabled=true}.</p>
 */
@Configuration
@ComponentScan(basePackages = "jp.ecuacion.splib.core.config" + ",jp.ecuacion.splib.webmvc.audit"
    + ",jp.ecuacion.splib.web.advice" + ",jp.ecuacion.splib.web.controller"
    + ",jp.ecuacion.splib.web.service" + ",jp.ecuacion.splib.web.util")
public class SplibWebConfig implements WebMvcConfigurer {

  // Sometimes ";" + jsessionId smuggles into urls, spring detects unknown character ";"
  // and it causes a system error.
  //
  // problematic url sample:
  //   https://aws-instance-manager.ecuacion.jp/aws-instance-manager/public/show/page;jsessionid=D51E9ED564B7148E81EE82C4E33EC70A?notFound=&id=home
  // exception kind and its message：
  // - org.springframework.security.web.firewall.RequestRejectedException:
  // - The request was rejected because the URL contained a potentially malicious String ";"
  //
  // To avoid the incident above we introduce the following.
  // https://code-kakikaki.com/springboot-url-jsessionid/
  @Bean
  ServletContextInitializer servletContextInitializer() {
    ServletContextInitializer initializer = servletContext -> {
      servletContext.setSessionTrackingModes(Collections.singleton(SessionTrackingMode.COOKIE));
    };

    return initializer;
  }

  @Bean
  SplibBotGuard splibBotGuard(Environment environment) {
    return new SplibBotGuard(environment);
  }

  @Bean
  LoggingInterceptor logInterceptor() {
    return new LoggingInterceptor();
  }

  @Bean
  AccessLoggingInterceptor accessLoggingInterceptor() {
    return new AccessLoggingInterceptor();
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(logInterceptor());
    registry.addInterceptor(accessLoggingInterceptor());
  }
}
