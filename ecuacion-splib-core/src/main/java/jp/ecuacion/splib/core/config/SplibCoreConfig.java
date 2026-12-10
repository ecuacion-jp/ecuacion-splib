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
package jp.ecuacion.splib.core.config;

import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.Environment;

/**
 * Provides configs for core.
 */
@Configuration
@ComponentScan(basePackages = "jp.ecuacion.splib.core.util")
public class SplibCoreConfig {

  /**
   * Needs to use {@code @Value}.
   *
   * @return the placeholder configurer
   */
  @Bean
  static PropertySourcesPlaceholderConfigurer propertyConfigInDev() {
    return new PropertySourcesPlaceholderConfigurer();
  }

  /**
   * Provides a {@link MessageSource} backed by
   * {@link jp.ecuacion.lib.core.util.PropertiesFileUtil}.
   *
   * <p>Only registered when {@code jp.ecuacion.splib.core.messages.use-spring-native} is
   * {@code false} (the default). Setting it to {@code true} skips this bean entirely, letting
   * Spring Boot's own {@code MessageSourceAutoConfiguration} provide a standard
   * {@code ResourceBundleMessageSource} instead — trading away {@link PropertiesFileUtil}'s
   * {@code #{fileKind:key}} cross-references, {@code .default}/{@code .base} override
   * hierarchy, and the other {@code spring.messages.*} settings rejected below (which Spring's
   * own bean honors natively) for plain, unmodified Spring Boot behavior. This only affects
   * {@code messages.properties}-family resolution ({@code MessageSource}); {@code
   * ValidationMessages}, and direct {@link PropertiesFileUtil} calls such as {@code
   * getItemName}/{@code getConstant}/{@code getEnumName}, are unaffected either way.</p>
   *
   * <p>The basenames in {@code spring.messages.basename} are registered to
   * {@link PropertiesFileUtil} by {@code EcuacionLibEnvironmentPostProcessor} of
   * ecuacion-validation-spring-boot-starter, which ecuacion-splib-core depends on,
   * so files with any names (like {@code i18n/app-messages}) are read by this message source.
   * </p>
   *
   * <p>The following {@code spring.messages.*} settings are not supported
   * and cause startup failure if configured:</p>
   * <ul>
   *   <li>{@code spring.messages.cache-duration}</li>
   *   <li>{@code spring.messages.fallback-to-system-locale=true}</li>
   *   <li>{@code spring.messages.encoding} (non-UTF-8 value)</li>
   *   <li>{@code spring.messages.always-use-message-format}</li>
   *   <li>{@code spring.messages.use-code-as-default-message=false}</li>
   *   <li>{@code spring.messages.common-messages}</li>
   * </ul>
   *
   * @param env the Spring environment
   * @return the message source
   */
  @Bean
  @ConditionalOnProperty(prefix = "jp.ecuacion.splib.core.messages", name = "use-spring-native",
      havingValue = "false", matchIfMissing = true)
  MessageSource messageSource(Environment env) {
    validateUnsupportedSettings(env);
    return new PropertiesFileUtilMessageSource();
  }

  /**
   * Throws {@link RuntimeException} if unsupported {@code spring.messages.*} settings are set.
   *
   * @param env the Spring environment
   */
  private void validateUnsupportedSettings(Environment env) {
    if (env.getProperty("spring.messages.cache-duration") != null) {
      throw new RuntimeException(
          "'spring.messages.cache-duration' is not supported when using ecuacion's "
          + "PropertiesFileUtil-based MessageSource. Message files are loaded once at startup "
          + "and runtime hot-reloading is not available. In modern CI/CD and cloud-native "
          + "environments, changing bundled message files without redeployment is considered "
          + "an anti-pattern. For dynamic configuration, consider using Spring Cloud Config "
          + "or an external configuration service instead.");
    }

    if ("true".equalsIgnoreCase(env.getProperty("spring.messages.fallback-to-system-locale"))) {
      throw new RuntimeException(
          "'spring.messages.fallback-to-system-locale=true' is not supported when using "
          + "ecuacion's PropertiesFileUtil-based MessageSource. Falling back to the OS locale "
          + "causes environment-dependent behavior — for example, Japanese messages may be "
          + "displayed on a developer's macOS machine but English messages on a Linux production "
          + "server. PropertiesFileUtil intentionally excludes the OS locale from fallback "
          + "candidates to ensure consistent behavior across all environments. "
          + "Please set 'spring.messages.fallback-to-system-locale=false', which is also the "
          + "recommended setting in modern Spring Boot applications.");
    }

    String encoding = env.getProperty("spring.messages.encoding");
    if (encoding != null && !"UTF-8".equalsIgnoreCase(encoding)) {
      throw new RuntimeException(
          "'spring.messages.encoding' is not supported when using ecuacion's "
          + "PropertiesFileUtil-based MessageSource. Since Java 9, ResourceBundle defaults to "
          + "UTF-8, and this library requires JDK 21 or later, so UTF-8 is always used. "
          + "UTF-8 is the universal standard encoding capable of representing all languages "
          + "including Japanese, Chinese, and European characters. If you have legacy properties "
          + "files in a non-UTF-8 encoding, please convert them to UTF-8.");
    }

    if (env.getProperty("spring.messages.always-use-message-format") != null) {
      throw new RuntimeException(
          "'spring.messages.always-use-message-format' is not supported when using ecuacion's "
          + "PropertiesFileUtil-based MessageSource. PropertiesFileUtil already skips "
          + "MessageFormat parsing for argument-less messages (so literal single quotes need no "
          + "escaping), matching this setting's default ('false'); there is no way to force "
          + "MessageFormat parsing on argument-less messages beyond that. Set "
          + "'jp.ecuacion.splib.core.messages.use-spring-native=true' instead if you need this "
          + "setting honored.");
    }

    if ("false".equalsIgnoreCase(env.getProperty("spring.messages.use-code-as-default-message"))) {
      throw new RuntimeException(
          "'spring.messages.use-code-as-default-message=false' is not supported when using "
          + "ecuacion's PropertiesFileUtil-based MessageSource, which always uses the code as "
          + "the default message (matching this setting's 'true' value) so a missing key never "
          + "throws NoSuchMessageException. Set "
          + "'jp.ecuacion.splib.core.messages.use-spring-native=true' instead if you need this "
          + "setting honored.");
    }

    if (Binder.get(env)
        .bind("spring.messages.common-messages", Bindable.listOf(String.class)).isBound()) {
      throw new RuntimeException(
          "'spring.messages.common-messages' is not supported when using ecuacion's "
          + "PropertiesFileUtil-based MessageSource; it has no equivalent of Spring's "
          + "locale-independent common-messages properties files. Set "
          + "'jp.ecuacion.splib.core.messages.use-spring-native=true' instead if you need this "
          + "setting honored.");
    }
  }
}
