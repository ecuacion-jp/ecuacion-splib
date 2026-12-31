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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.Locale;
import java.util.Map;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

  @Test
  @DisplayName("spring.messages.basename: a base name with a folder is read as messages, "
      + "and item names in it are found")
  void baseNameWithFolder() {
    String key = "starterTest.i18nItem";
    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key)).isEqualTo(key);

    processor.postProcessEnvironment(
        environmentWithBaseNames("messages, classpath:i18n/app-messages"),
        new SpringApplication());

    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key))
        .isEqualTo("Item in i18n/app-messages");
  }

  @Test
  @DisplayName("spring.messages.basename: messages_xxx registers the postfix, "
      + "so item_names_xxx is also read")
  void baseNameFollowingConvention() {
    String key = "starterTest.postfixItem";
    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key)).isEqualTo(key);

    processor.postProcessEnvironment(environmentWithBaseNames("classpath:/messages_startertest"),
        new SpringApplication());

    assertThat(PropertiesFileUtil.getMessage(Locale.ROOT, "starterTest.postfixMessage"))
        .isEqualTo("Message in messages_startertest");
    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key))
        .isEqualTo("Item in item_names_startertest");
  }

  @ParameterizedTest
  @CsvSource({"item_names_starterkind1, starterTest.kindMessage1, Message 1",
      "enum_names_starterkind2, starterTest.kindMessage2, Message 2",
      "messages_with_item_names_starterkind3, starterTest.kindMessage3, Message 3"})
  @DisplayName("spring.messages.basename: the other kinds of files also register the postfix, "
      + "so messages_xxx is also read")
  void baseNameOfEachKind(String baseName, String key, String expected) {
    assertThat(PropertiesFileUtil.hasMessage(key)).isFalse();

    processor.postProcessEnvironment(environmentWithBaseNames(baseName), new SpringApplication());

    assertThat(PropertiesFileUtil.getMessage(Locale.ROOT, key)).isEqualTo(expected);
  }

  @Test
  @DisplayName("spring.messages.basename: a list (like in application.yml) is also read")
  void baseNameList() {
    String key = "starterTest.listItem";
    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key)).isEqualTo(key);

    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("messages",
        Map.of("spring.messages.basename[0]", "messages",
            "spring.messages.basename[1]", "i18n/list-messages")));
    processor.postProcessEnvironment(environment, new SpringApplication());

    assertThat(PropertiesFileUtil.getItemName(Locale.ROOT, key))
        .isEqualTo("Item in i18n/list-messages");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", ",", "messages,,", "classpath:", "classpath:/messages"})
  @DisplayName("spring.messages.basename: empty elements and the names always read are ignored")
  void baseNameIgnored(String baseNames) {
    assertThatCode(() -> processor.postProcessEnvironment(environmentWithBaseNames(baseNames),
        new SpringApplication())).doesNotThrowAnyException();
  }

  private static StandardEnvironment environmentWithBaseNames(String baseNames) {
    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("messages",
        Map.of("spring.messages.basename", baseNames)));
    return environment;
  }
}
