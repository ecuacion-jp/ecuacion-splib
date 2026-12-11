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
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

/** Tests for {@link EcuacionLocalValidatorFactoryBean}. */
@DisplayName("EcuacionLocalValidatorFactoryBean")
class EcuacionLocalValidatorFactoryBeanTest {

  private static final String LESS_THAN_MESSAGE =
      "must be less than the value of 'Check-out date'";
  private static final String LESS_THAN_MESSAGE_WITH_ITEM_NAMES =
      "'Check-in date' must be less than the value of 'Check-out date'.";
  private static final String NOT_EMPTY_WHEN_MESSAGE =
      "must not be empty when 'Corporate booking' is true";

  @BeforeEach
  void setLocale() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  private static BindingResult validate(Object form, String objectName,
      boolean addFieldErrorMessagesToGlobalErrors) {
    try (EcuacionLocalValidatorFactoryBean validator = new EcuacionLocalValidatorFactoryBean()) {
      validator.setAddFieldErrorMessagesToGlobalErrors(addFieldErrorMessagesToGlobalErrors);
      validator.afterPropertiesSet();
      BindingResult bindingResult = new BeanPropertyBindingResult(form, objectName);
      validator.validate(form, bindingResult);
      return bindingResult;
    }
  }

  private static BindingResult validate(Object form, String objectName) {
    return validate(form, objectName, false);
  }

  private static List<String> fieldErrors(BindingResult bindingResult) {
    return bindingResult.getFieldErrors().stream()
        .map(e -> e.getField() + ": " + e.getDefaultMessage()).sorted().toList();
  }

  private static List<String> globalErrors(BindingResult bindingResult) {
    return bindingResult.getGlobalErrors().stream().map(ObjectError::getDefaultMessage).sorted()
        .toList();
  }

  @Nested
  @DisplayName("violations linked to items")
  class LinkedToItems {

    @Test
    @DisplayName("valid form: no errors")
    void valid() {
      assertThat(validate(BookingForm.valid(), "bookingForm").hasErrors()).isFalse();
    }

    @Test
    @DisplayName("class-level validators of ecuacion-lib: field errors on the items of "
        + "propertyPath, with the messages without item names")
    void classLevelValidators() {
      BindingResult br = validate(BookingForm.invalidCrossField(), "bookingForm");

      assertThat(fieldErrors(br)).containsExactly("checkIn: " + LESS_THAN_MESSAGE,
          "companyName: " + NOT_EMPTY_WHEN_MESSAGE);
      assertThat(br.getGlobalErrors()).isEmpty();
    }

    @Test
    @DisplayName("field validator: a field error with the message built by ecuacion-lib")
    void fieldValidator() {
      BookingForm form = BookingForm.valid();
      form.setGuestName(null);
      BindingResult br = validate(form, "bookingForm");

      assertThat(fieldErrors(br)).containsExactly("guestName: must not be null");
      assertThat(br.getGlobalErrors()).isEmpty();
    }

    @Test
    @DisplayName("nested bean validated by @Valid: the fields are qualified from the root")
    void nested() {
      BindingResult br = validate(new ParentForm(BookingForm.invalidCrossField()), "parentForm");

      assertThat(br.getFieldErrors()).extracting(FieldError::getField)
          .containsExactlyInAnyOrder("booking.checkIn", "booking.companyName");
    }

    @Test
    @DisplayName("the error keeps the ConstraintViolation and Spring's error codes")
    void unwrapAndCodes() {
      BindingResult br = validate(BookingForm.invalidCrossField(), "bookingForm");
      FieldError error = Objects.requireNonNull(br.getFieldError("checkIn"));

      assertThat(error.contains(ConstraintViolation.class)).isTrue();
      assertThat(error.unwrap(ConstraintViolation.class).getConstraintDescriptor()
          .getAnnotation().annotationType().getSimpleName()).isEqualTo("LessThan");
      assertThat(error.getCodes()).contains("LessThan.bookingForm.checkIn", "LessThan");
      assertThat(error.getArguments()).isNull();
    }

    @Test
    @DisplayName("locale of LocaleContextHolder is used")
    void locale() {
      LocaleContextHolder.setLocale(Locale.JAPANESE);
      BindingResult br = validate(BookingForm.invalidCrossField(), "bookingForm");

      assertThat(Objects.requireNonNull(br.getFieldError("checkIn")).getDefaultMessage())
          .isEqualTo("「チェックアウト日」より小さな値にしてください");
    }

    @Test
    @DisplayName("field whose value failed to be bound: no error is added for the field")
    void bindingFailure() {
      BookingForm form = BookingForm.invalidCrossField();
      BindingResult br = new BeanPropertyBindingResult(form, "bookingForm");
      br.addError(new FieldError("bookingForm", "checkIn", "abc", true,
          new String[] {"typeMismatch"}, null, "type mismatch"));
      try (EcuacionLocalValidatorFactoryBean validator = new EcuacionLocalValidatorFactoryBean()) {
        validator.afterPropertiesSet();
        validator.validate(form, br);
      }

      assertThat(fieldErrors(br)).containsExactly("checkIn: type mismatch",
          "companyName: " + NOT_EMPTY_WHEN_MESSAGE);
      assertThat(br.getGlobalErrors()).isEmpty();
    }
  }

  @Nested
  @DisplayName("resolved by MessageSource (like th:errors)")
  class ResolvedByMessageSource {

    private FieldError checkInError() {
      return Objects.requireNonNull(
          validate(BookingForm.invalidCrossField(), "bookingForm").getFieldError("checkIn"));
    }

    @Test
    @DisplayName("no message for the codes: the message of ecuacion-lib, even when "
        + "useCodeAsDefaultMessage=true")
    void noMessageForCodes() {
      StaticMessageSource messageSource = new StaticMessageSource();
      messageSource.setUseCodeAsDefaultMessage(true);

      assertThat(messageSource.getMessage(checkInError(), Locale.ENGLISH))
          .isEqualTo(LESS_THAN_MESSAGE);
    }

    @Test
    @DisplayName("alwaysUseMessageFormat=true: the message is not formatted again "
        + "(single quotes are kept)")
    void alwaysUseMessageFormat() {
      StaticMessageSource messageSource = new StaticMessageSource();
      messageSource.setAlwaysUseMessageFormat(true);

      assertThat(messageSource.getMessage(checkInError(), Locale.ENGLISH))
          .isEqualTo(LESS_THAN_MESSAGE);
    }

    @Test
    @DisplayName("message defined for a code: the message is used, as usual in Spring")
    void messageForCode() {
      StaticMessageSource messageSource = new StaticMessageSource();
      messageSource.addMessage("LessThan.bookingForm.checkIn", Locale.ENGLISH, "custom message");

      assertThat(messageSource.getMessage(checkInError(), Locale.ENGLISH))
          .isEqualTo("custom message");
    }
  }

  @Nested
  @DisplayName("global errors")
  class GlobalErrors {

    @Test
    @DisplayName("violation not linked to any item: a global error")
    void notLinkedToItems() {
      BindingResult br = validate(new AlwaysInvalidForm(), "alwaysInvalidForm");

      assertThat(br.getFieldErrors()).isEmpty();
      assertThat(globalErrors(br)).containsExactly("always invalid");
      assertThat(Objects.requireNonNull(br.getGlobalError()).contains(ConstraintViolation.class)).isTrue();
    }

    @Test
    @DisplayName("addFieldErrorMessagesToGlobalErrors=true: added with item names to global errors")
    void withItemNames() {
      BookingForm form = BookingForm.valid();
      form.setCheckIn(LocalDate.of(2026, 3, 11));
      BindingResult br = validate(form, "bookingForm", true);

      assertThat(fieldErrors(br)).containsExactly("checkIn: " + LESS_THAN_MESSAGE);
      assertThat(globalErrors(br)).containsExactly(LESS_THAN_MESSAGE_WITH_ITEM_NAMES);
    }
  }
}
