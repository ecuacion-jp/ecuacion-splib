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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * Verifies that {@link EcuacionLibEnvironmentPostProcessor} makes the
 *     {@code application.properties} lookups of {@link PropertiesFileUtil} read
 *     Spring's {@code Environment}, including a value that exists only there
 *     (like one in an externalized {@code application.properties} not on the classpath).
 */
@DisplayName("EcuacionLibEnvironmentPostProcessor")
class EcuacionLibEnvironmentPostProcessorTest {

  private final EcuacionLibEnvironmentPostProcessor processor =
      new EcuacionLibEnvironmentPostProcessor();

  @AfterEach
  void clearResolver() {
    PropertiesFileUtil.setApplicationResolver(null);
  }

  @Test
  @DisplayName("a key present only in the Environment becomes visible via PropertiesFileUtil")
  void exposesEnvironmentOnlyKeyToPropertiesFileUtil() {
    String key = "jp.ecuacion.lib.core.item-name.list-index-base";

    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources()
        .addFirst(new MapPropertySource("simulatedExternalConfig", Map.of(key, "0")));

    // Not visible before the resolver is registered:
    // PropertiesFileUtil only reads application.properties on the classpath.
    assertThat(PropertiesFileUtil.hasApplication(key)).isFalse();

    processor.postProcessEnvironment(environment, new SpringApplication());

    assertThat(PropertiesFileUtil.hasApplication(key)).isTrue();
    assertThat(PropertiesFileUtil.getApplication(key)).isEqualTo("0");
  }
}
