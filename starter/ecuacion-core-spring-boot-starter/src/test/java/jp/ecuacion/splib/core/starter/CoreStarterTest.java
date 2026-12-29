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
package jp.ecuacion.splib.core.starter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.ClassUtils;

/**
 * Starts an application only with the dependencies the starter brings,
 *     and verifies that ecuacion-lib reads the configuration of Spring Boot.
 */
@DisplayName("ecuacion-core-spring-boot-starter")
class CoreStarterTest {

  private static final String KEY = "jp.ecuacion.lib.core.item-name.list-index-base";

  @AfterEach
  void clearResolver() {
    PropertiesFileUtil.setApplicationResolver(null);
  }

  private static ConfigurableApplicationContext run(String... args) {
    return new SpringApplicationBuilder(TestApplication.class).web(WebApplicationType.NONE)
        .run(args);
  }

  @Test
  @DisplayName("command line argument: read by ecuacion-lib")
  void commandLineArgument() {
    try (ConfigurableApplicationContext context = run("--" + KEY + "=0")) {
      assertThat(context.isActive()).isTrue();
      assertThat(PropertiesFileUtil.getApplication(KEY)).isEqualTo("0");
    }
  }

  @Test
  @DisplayName("application.properties outside the classpath and that of a profile: "
      + "read by ecuacion-lib")
  void externalFileAndProfile(@TempDir Path dir) throws IOException {
    Files.writeString(dir.resolve("application.properties"), KEY + "=0\ntest.key=external\n");
    Files.writeString(dir.resolve("application-prod.properties"), KEY + "=1\n");

    try (ConfigurableApplicationContext context =
        run("--spring.config.additional-location=" + dir.toUri(),
            "--spring.profiles.active=prod")) {
      assertThat(context.isActive()).isTrue();
      assertThat(PropertiesFileUtil.getApplication("test.key")).isEqualTo("external");
      assertThat(PropertiesFileUtil.getApplication(KEY)).isEqualTo("1");
    }
  }

  @Test
  @DisplayName("spring.messages.basename: the message file is read by ecuacion-lib")
  void messagesBasename() {
    try (ConfigurableApplicationContext context =
        run("--spring.messages.basename=messages,i18n/app-messages")) {
      assertThat(context.isActive()).isTrue();
      assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, "coreStarterTest.item"))
          .isEqualTo("Item in i18n/app-messages");
    }
  }

  @Test
  @DisplayName("spring.messages.basename as a list in application.yml: "
      + "the message file is read by ecuacion-lib")
  void messagesBasenameInYaml(@TempDir Path dir) throws IOException {
    Files.writeString(dir.resolve("application.yml"), """
        spring:
          messages:
            basename:
              - messages
              - i18n/yaml-messages
        """);

    try (ConfigurableApplicationContext context =
        run("--spring.config.additional-location=" + dir.toUri())) {
      assertThat(context.isActive()).isTrue();
      assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, "coreStarterTest.yamlItem"))
          .isEqualTo("Item in i18n/yaml-messages");
    }
  }

  @Test
  @DisplayName("the dependencies of the validation are not brought, and no validator is registered")
  void noValidation() {
    ClassLoader classLoader = CoreStarterTest.class.getClassLoader();
    assertThat(ClassUtils.isPresent("org.hibernate.validator.HibernateValidator", classLoader))
        .isFalse();
    assertThat(ClassUtils.isPresent("jp.ecuacion.lib.validation.constraints.LessThan",
        classLoader)).isFalse();

    try (ConfigurableApplicationContext context = run()) {
      assertThat(context.containsBean("defaultValidator")).isFalse();
    }
  }

  /** Is the application for the test. */
  @Configuration(proxyBeanMethods = false)
  @EnableAutoConfiguration
  static class TestApplication {
  }
}
