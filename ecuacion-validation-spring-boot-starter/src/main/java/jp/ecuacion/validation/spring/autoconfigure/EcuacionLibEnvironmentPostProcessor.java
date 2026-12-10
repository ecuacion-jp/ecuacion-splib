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
package jp.ecuacion.validation.spring.autoconfigure;

import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Makes ecuacion-lib read its settings in {@code application.properties}
 *     (like {@code jp.ecuacion.locale.use-root} and
 *     {@code jp.ecuacion.lib.core.item-name.list-index-base}) from Spring's {@code Environment}.
 *
 * <p>Without it, {@link PropertiesFileUtil} reads {@code application.properties} on the classpath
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
 * <p>It's registered in {@code META-INF/spring.factories}, so it runs before the application
 *     context is created, after Spring Boot has loaded its configuration.</p>
 */
public class EcuacionLibEnvironmentPostProcessor implements EnvironmentPostProcessor {

  /**
   * Constructs a new instance.
   */
  public EcuacionLibEnvironmentPostProcessor() {}

  /**
   * Registers {@code environment} as the source of the {@code application.properties} lookups
   *     of {@link PropertiesFileUtil}.
   *
   * @param environment the environment
   * @param application the application
   */
  @Override
  public void postProcessEnvironment(ConfigurableEnvironment environment,
      SpringApplication application) {
    PropertiesFileUtil.setApplicationResolver(environment::getProperty);
  }
}
