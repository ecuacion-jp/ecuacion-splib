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

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * Verifies the logback configuration fallback of {@link SplibEnvironmentPostProcessor}.
 *
 * <p>Registering the {@code Environment} as the source of {@code PropertiesFileUtil} is tested
 * by {@code EcuacionLibEnvironmentPostProcessorTest} of ecuacion-validation-spring-boot-starter.
 * </p>
 */
@DisplayName("SplibEnvironmentPostProcessor")
class SplibEnvironmentPostProcessorTest {

  private final SplibEnvironmentPostProcessor processor = new SplibEnvironmentPostProcessor();

  @Test
  @DisplayName("postProcessEnvironment: a logback-spring.xml found at the "
      + "jp.ecuacion.splib.core.app-conf-dir property's directory is set as logging.config")
  void postProcessEnvironment_findsLogbackConfigInAppConfDir(@TempDir Path appConfDir)
      throws IOException {
    Path logbackFile = appConfDir.resolve("logback-spring.xml");
    Files.writeString(logbackFile, "<configuration></configuration>");

    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("appConfDir",
        Map.of("jp.ecuacion.splib.core.app-conf-dir", appConfDir.toString())));

    processor.postProcessEnvironment(environment, new SpringApplication());

    assertThat(environment.getProperty("logging.config"))
        .isEqualTo("file:" + logbackFile.toAbsolutePath());
  }

  @Test
  @DisplayName("postProcessEnvironment: an already-set logging.config is left untouched even "
      + "when jp.ecuacion.splib.core.app-conf-dir also has a logback-spring.xml")
  void postProcessEnvironment_doesNotOverrideExistingLoggingConfig(@TempDir Path appConfDir)
      throws IOException {
    Files.writeString(appConfDir.resolve("logback-spring.xml"), "<configuration></configuration>");

    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("explicit",
        Map.of("logging.config", "file:/explicitly/set/logback.xml",
            "jp.ecuacion.splib.core.app-conf-dir", appConfDir.toString())));

    processor.postProcessEnvironment(environment, new SpringApplication());

    assertThat(environment.getProperty("logging.config"))
        .isEqualTo("file:/explicitly/set/logback.xml");
  }
}
