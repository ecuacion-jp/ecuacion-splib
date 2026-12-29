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
package jp.ecuacion.splib.validation.starter;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.lib.validation.constraints.LessThanOrEqualTo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.validation.Validator;

/**
 * Starts an application only with the dependencies the starter brings (without Spring MVC),
 *     and verifies that the validator, the messages and the settings work.
 *
 * <p>The details of the validator are tested by {@code EcuacionLocalValidatorFactoryBeanTest}
 *     and {@code EcuacionValidationAutoConfigurationTest} in ecuacion-splib-core.</p>
 */
@DisplayName("ecuacion-validation-spring-boot-starter")
class ValidationStarterTest {

  private static final String PREFIX = "--jp.ecuacion.splib.core.validation.";

  private static final StarterOrder ORDER = new StarterOrder(LocalDate.of(2026, 12, 20),
      LocalDate.of(2026, 12, 18), List.of(new OrderLine("A-1"), new OrderLine("")));

  @AfterEach
  void reset() {
    LocaleContextHolder.resetLocaleContext();
    PropertiesFileUtil.setApplicationResolver(null);
  }

  private static BindingResult validate(Locale locale, String... args) {
    LocaleContextHolder.setLocale(locale);
    try (ConfigurableApplicationContext context =
        new SpringApplicationBuilder(TestApplication.class).web(WebApplicationType.NONE)
            .run(args)) {
      BindingResult bindingResult = new BeanPropertyBindingResult(ORDER, "starterOrder");
      context.getBean(Validator.class).validate(ORDER, bindingResult);
      return bindingResult;
    }
  }

  private static List<String> fieldErrors(BindingResult bindingResult) {
    return bindingResult.getFieldErrors().stream()
        .map(e -> e.getField() + ": " + e.getDefaultMessage()).toList();
  }

  @Test
  @DisplayName("no settings: field errors in the order of the fields, "
      + "with the item names in messages.properties")
  void noSettings() {
    BindingResult br = validate(Locale.ENGLISH);

    assertThat(fieldErrors(br)).containsExactly(
        "orderDate: must be less than or equal to the value of 'Delivery date'",
        "lines[1].productCode: must not be empty");
    assertThat(br.getGlobalErrors()).isEmpty();
  }

  @Test
  @DisplayName("the messages and the item names are in the language of the locale")
  void japanese() {
    assertThat(fieldErrors(validate(Locale.JAPANESE))).containsExactly(
        "orderDate: 「配送日」以下の値にしてください", "lines[1].productCode: 空要素は許可されていません");
  }

  @Test
  @DisplayName("settings of the starter and ecuacion-lib: both are applied to the global errors")
  void settings() {
    BindingResult br = validate(Locale.ENGLISH,
        PREFIX + "add-field-error-messages-to-global-errors=true",
        PREFIX + "show-item-name-path=true", "--jp.ecuacion.lib.core.item-name.list-index-base=0");

    assertThat(br.getGlobalErrors()).extracting(ObjectError::getDefaultMessage).containsExactly(
        "'Order date' must be less than or equal to the value of 'Delivery date'.",
        "'Product code' in element with index 1 of 'Order lines' must not be empty.");
  }

  /** Is an order with a rule between items and nested lines. */
  @LessThanOrEqualTo(propertyPath = "orderDate", baselinePropertyPath = "deliveryDate")
  record StarterOrder(LocalDate orderDate, LocalDate deliveryDate,
      @Valid List<OrderLine> lines) {
  }

  /** Is a line of an order. */
  record OrderLine(@NotEmpty String productCode) {
  }

  /** Is the application for the test. */
  @Configuration(proxyBeanMethods = false)
  @EnableAutoConfiguration
  static class TestApplication {
  }
}
