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
package jp.ecuacion.splib.core.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

/** Tests {@link ErrorOrder} of {@link EcuacionLocalValidatorFactoryBean}. */
@DisplayName("ErrorOrder")
class ErrorOrderTest {

  private static final List<String> DECLARATION_ORDER = List.of("code", "name",
      "address.zipCode", "address.city", "start", "rooms[0].type", "rooms[0].adults",
      "rooms[1].type", "rooms[1].adults", "roomMap[a].type", "roomMap[a].adults",
      "roomMap[b].type", "roomMap[b].adults", "note", "computed");

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  private static BindingResult validate(ErrorOrder errorOrder, Locale locale) {
    LocaleContextHolder.setLocale(locale);
    try (EcuacionLocalValidatorFactoryBean validator = new EcuacionLocalValidatorFactoryBean()) {
      validator.setErrorOrder(errorOrder);
      validator.setAddFieldErrorMessagesToGlobalErrors(true);
      validator.afterPropertiesSet();
      ErrorOrderForm form = new ErrorOrderForm();
      BindingResult bindingResult = new BeanPropertyBindingResult(form, "errorOrderForm");
      validator.validate(form, bindingResult);
      return bindingResult;
    }
  }

  private static List<@NonNull String> fields(BindingResult bindingResult) {
    return bindingResult.getFieldErrors().stream().map(FieldError::getField).toList();
  }

  private static List<ConstraintViolation<?>> violations(List<? extends ObjectError> errors) {
    return errors.stream().<ConstraintViolation<?>>map(e -> e.unwrap(ConstraintViolation.class))
        .distinct().toList();
  }

  @Test
  @DisplayName("DECLARATION: field errors in the order of the declarations of the fields")
  void fieldErrors() {
    assertThat(fields(validate(ErrorOrder.DECLARATION, Locale.ENGLISH)))
        .containsExactlyElementsOf(DECLARATION_ORDER);
  }

  @Test
  @DisplayName("DECLARATION: the same order in any locale")
  void sameOrderInAnyLocale() {
    assertThat(fields(validate(ErrorOrder.DECLARATION, Locale.JAPANESE)))
        .containsExactlyElementsOf(DECLARATION_ORDER);
  }

  @Test
  @DisplayName("DECLARATION: global errors in the same order, the one not linked to items last")
  void globalErrors() {
    BindingResult br = validate(ErrorOrder.DECLARATION, Locale.ENGLISH);
    List<ObjectError> globalErrors = br.getGlobalErrors();

    // A global error with item names for each violation linked to items, in the same order.
    assertThat(violations(globalErrors.subList(0, globalErrors.size() - 1)))
        .containsExactlyElementsOf(violations(br.getFieldErrors()));
    assertThat(Objects.requireNonNull(globalErrors.get(globalErrors.size() - 1)
        .getDefaultMessage())).isEqualTo("always invalid");
  }

  @Test
  @DisplayName("NONE: all the errors are registered")
  void none() {
    assertThat(fields(validate(ErrorOrder.NONE, Locale.ENGLISH)))
        .containsExactlyInAnyOrderElementsOf(DECLARATION_ORDER);
  }

  @Test
  @DisplayName("default: DECLARATION")
  void defaultIsDeclaration() {
    try (EcuacionLocalValidatorFactoryBean validator = new EcuacionLocalValidatorFactoryBean()) {
      validator.afterPropertiesSet();
      ErrorOrderForm form = new ErrorOrderForm();
      BindingResult bindingResult = new BeanPropertyBindingResult(form, "errorOrderForm");
      validator.validate(form, bindingResult);

      assertThat(fields(bindingResult)).containsExactlyElementsOf(DECLARATION_ORDER);
    }
  }
}
