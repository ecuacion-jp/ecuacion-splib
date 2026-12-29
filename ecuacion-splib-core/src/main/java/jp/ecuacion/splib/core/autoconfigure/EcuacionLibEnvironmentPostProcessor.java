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
package jp.ecuacion.splib.core.autoconfigure;

import java.util.List;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Makes ecuacion-lib read the configuration of Spring Boot: its settings in
 *     {@code application.properties} from Spring's {@code Environment},
 *     and the message files designated by {@code spring.messages.basename}.
 *
 * <h2>Settings in application.properties</h2>
 *
 * <p>The settings of ecuacion-lib (like {@code jp.ecuacion.locale.use-root} and
 *     {@code jp.ecuacion.lib.core.item-name.list-index-base}) are read from
 *     Spring's {@code Environment}.
 *     Without it, {@link PropertiesFileUtil} reads {@code application.properties} on the classpath
 *     by itself, so a setting given in the other ways Spring Boot supports
 *     (like {@code config/application.properties} next to the jar, environment variables,
 *     command line arguments and profiles) is not applied.
 *     ecuacion-lib does not depend on Spring, so the values are passed through its extension
 *     point {@link PropertiesFileUtil#setApplicationResolver}.</p>
 *
 * <p>Once registered, the {@code Environment} is the only source of the
 *     {@code application.properties} lookups of {@link PropertiesFileUtil}.
 *     It's registered as {@code environment::getProperty}, held in a static field
 *     of {@link PropertiesFileUtil}, so the environment registered last is used in the JVM.
 *     That matters only when more than one Spring context is bootstrapped in the same JVM
 *     (like parallel tests).</p>
 *
 * <h2>Message files</h2>
 *
 * <p>ecuacion-lib reads item names and messages from {@code messages.properties} and
 *     {@code item_names.properties} by itself, not through Spring's {@code MessageSource}.
 *     So the base names in {@code spring.messages.basename} (default {@code messages})
 *     are registered to {@link PropertiesFileUtil}, so that the message files of the
 *     application are read by ecuacion-lib too, whatever their names are:</p>
 *
 * <ul>
 * <li>A base name on the root of the classpath following the convention of ecuacion-lib
 *     ({@code messages_xxx}, {@code item_names_xxx}, {@code enum_names_xxx} or
 *     {@code messages_with_item_names_xxx}) registers {@code xxx}
 *     by {@link PropertiesFileUtil#addResourceBundlePostfix(String)},
 *     so that the other files of the module (like {@code item_names_xxx.properties})
 *     are also read.
 *     {@code messages}, {@code item_names}, {@code enum_names} and
 *     {@code messages_with_item_names}, which are always read, are skipped.</li>
 * <li>The others (like {@code i18n/messages} or {@code app-messages}) are read as files of
 *     the messages kind by {@link PropertiesFileUtil#addMessagesBaseName(String)}.</li>
 * </ul>
 *
 * <p>It's registered in {@code META-INF/spring.factories}, so it runs before the application
 *     context is created, after Spring Boot has loaded its configuration.
 *     It works whenever ecuacion-splib-core is on the classpath,
 *     like with ecuacion-core-spring-boot-starter.</p>
 */
public class EcuacionLibEnvironmentPostProcessor implements EnvironmentPostProcessor {

  /**
   * Constructs a new instance.
   */
  public EcuacionLibEnvironmentPostProcessor() {}

  private static final String CLASSPATH_PREFIX = "classpath:";

  private static final String[] FILE_KIND_PREFIXES =
      new String[] {"messages_with_item_names", "messages", "item_names", "enum_names"};

  /**
   * Registers {@code environment} as the source of the {@code application.properties} lookups
   *     of {@link PropertiesFileUtil}, and registers the base names of
   *     {@code spring.messages.basename}.
   *
   * @param environment the environment
   * @param application the application
   */
  @Override
  public void postProcessEnvironment(ConfigurableEnvironment environment,
      SpringApplication application) {
    PropertiesFileUtil.setApplicationResolver(environment::getProperty);

    // Bound as a list in the same way as Spring Boot, so that a YAML list
    // (spring.messages.basename[0], ...) is read as well as a comma-separated value.
    List<@NonNull String> baseNames = Binder.get(environment)
        .bind("spring.messages.basename", Bindable.listOf(String.class))
        .orElseGet(() -> List.of("messages"));
    for (String baseName : baseNames) {
      registerMessagesBaseName(baseName.trim());
    }
  }

  private static void registerMessagesBaseName(String rawBaseName) {
    // Like "classpath:/messages_xxx", which ecuacion-splib has accepted.
    String baseName = rawBaseName.startsWith(CLASSPATH_PREFIX)
        ? rawBaseName.substring(CLASSPATH_PREFIX.length())
        : rawBaseName;
    baseName = baseName.replaceFirst("^/+", "");
    if (baseName.isEmpty()) {
      return;
    }

    for (String prefix : FILE_KIND_PREFIXES) {
      if (baseName.equals(prefix)) {
        // Always read by PropertiesFileUtil.
        return;
      }

      if (baseName.startsWith(prefix + "_")) {
        PropertiesFileUtil.addResourceBundlePostfix(baseName.substring(prefix.length() + 1));
        return;
      }
    }

    PropertiesFileUtil.addMessagesBaseName(baseName);
  }
}
