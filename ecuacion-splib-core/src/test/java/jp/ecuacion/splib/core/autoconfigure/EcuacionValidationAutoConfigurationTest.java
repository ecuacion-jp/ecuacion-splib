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

import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotEmpty;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import jp.ecuacion.lib.validation.constraints.LessThan;
import jp.ecuacion.lib.validation.constraints.NotEmptyWhen;
import jp.ecuacion.splib.core.validation.EcuacionLocalValidatorFactoryBean;
import jp.ecuacion.splib.core.validation.ErrorOrder;
import jp.ecuacion.splib.core.validation.ErrorOrderForm;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** Tests for {@link EcuacionValidationAutoConfiguration}. */
@DisplayName("EcuacionValidationAutoConfiguration")
class EcuacionValidationAutoConfigurationTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withConfiguration(AutoConfigurations
          .of(EcuacionValidationAutoConfiguration.class, ValidationAutoConfiguration.class));

  @BeforeEach
  void setLocale() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);
  }

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  /** Is a form with check-in after check-out. */
  @LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
  record Booking(@Nullable LocalDate checkIn, @Nullable LocalDate checkOut) {

    static Booking invalid() {
      return new Booking(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 8));
    }
  }

  /** Is an order with an invalid line, to test the item names of paths. */
  record Order(@Valid List<OrderLine> lines) {

    static Order invalid() {
      return new Order(List.of(new OrderLine("A-1", false, null), new OrderLine("B-2", true, "")));
    }
  }

  /** Is a line of an order. */
  @NotEmptyWhen(propertyPath = "giftMessage", conditionPropertyPath = "gift",
      conditionValueBoolean = true)
  record OrderLine(@NotEmpty String productCode, boolean gift, @Nullable String giftMessage) {
  }

  @Test
  @DisplayName("the default validator is replaced with EcuacionLocalValidatorFactoryBean")
  void replacesDefaultValidator() {
    runner.run(context -> {
      assertThat(context).hasSingleBean(Validator.class);
      assertThat(context.getBean("defaultValidator"))
          .isInstanceOf(EcuacionLocalValidatorFactoryBean.class);
    });
  }

  @Test
  @DisplayName("the application defines its own Validator: nothing is registered")
  void userDefinedValidator() {
    runner.withUserConfiguration(UserValidatorConfig.class).run(context -> {
      assertThat(context).hasSingleBean(Validator.class);
      assertThat(context).doesNotHaveBean(EcuacionLocalValidatorFactoryBean.class);
    });
  }

  @Test
  @DisplayName("Spring Boot's validation not on the classpath (core starter only): not registered")
  void springBootValidationMissing() {
    // ValidationAutoConfiguration itself is not registered, since it's not on the classpath.
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(EcuacionValidationAutoConfiguration.class))
        .withClassLoader(new FilteredClassLoader(ValidationAutoConfiguration.class))
        .run(context -> assertThat(context)
            .doesNotHaveBean(EcuacionLocalValidatorFactoryBean.class));
  }

  @Test
  @DisplayName("ecuacion-lib-validation not on the classpath (core starter only): not registered")
  void libValidationMissing() {
    runner.withClassLoader(new FilteredClassLoader(LessThan.class))
        .run(context -> assertThat(context)
            .doesNotHaveBean(EcuacionLocalValidatorFactoryBean.class));
  }

  @Test
  @DisplayName("property not set: no global errors for violations linked to items")
  void addFieldErrorMessagesToGlobalErrorsNotSet() {
    runner.run(context -> {
      BeanPropertyBindingResult br = new BeanPropertyBindingResult(Booking.invalid(), "booking");
      context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(Booking.invalid(), br);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrorCount()).isZero();
    });
  }

  @Test
  @DisplayName("add-field-error-messages-to-global-errors=true: global errors are also added")
  void addFieldErrorMessagesToGlobalErrors() {
    runner.withPropertyValues(
        EcuacionValidationAutoConfiguration.PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS
            + "=true")
        .run(context -> {
          BeanPropertyBindingResult br =
              new BeanPropertyBindingResult(Booking.invalid(), "booking");
          context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(Booking.invalid(),
              br);

          assertThat(br.getFieldErrorCount()).isEqualTo(1);
          assertThat(br.getGlobalErrorCount()).isEqualTo(1);
        });
  }

  @Test
  @DisplayName("error-order not set: errors in the order of the declarations of the fields")
  void errorOrderNotSet() {
    runner.run(context -> {
      ErrorOrderForm form = new ErrorOrderForm();
      BeanPropertyBindingResult br = new BeanPropertyBindingResult(form, "errorOrderForm");
      context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(form, br);

      assertThat(br.getFieldErrors().stream().map(FieldError::getField).toList())
          .startsWith("code", "name", "address.zipCode", "address.city");
    });
  }

  @Test
  @DisplayName("error-order=none: set to the validator")
  void errorOrderNone() {
    runner.withPropertyValues(EcuacionValidationAutoConfiguration.PROP_KEY_ERROR_ORDER + "=none")
        .run(context -> assertThat(ReflectionTestUtils.getField(
            context.getBean(EcuacionLocalValidatorFactoryBean.class), "errorOrder"))
            .isEqualTo(ErrorOrder.NONE));
  }

  @Test
  @DisplayName("show-item-name-path not set: the item name alone")
  void showItemNamePathNotSet() {
    runner.withPropertyValues(
        EcuacionValidationAutoConfiguration.PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS
            + "=true")
        .run(context -> {
          BeanPropertyBindingResult br = new BeanPropertyBindingResult(Order.invalid(), "order");
          context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(Order.invalid(), br);

          assertThat(br.getGlobalErrors()).singleElement()
              .extracting(ObjectError::getDefaultMessage)
              .isEqualTo("'Gift message' must not be empty when 'Gift wrapping' is true.");
        });
  }

  @Test
  @DisplayName("show-item-name-path=true: the item names of the path are also shown")
  void showItemNamePath() {
    runner.withPropertyValues(
        EcuacionValidationAutoConfiguration.PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS
            + "=true",
        EcuacionValidationAutoConfiguration.PROP_KEY_SHOW_ITEM_NAME_PATH + "=true")
        .run(context -> {
          BeanPropertyBindingResult br = new BeanPropertyBindingResult(Order.invalid(), "order");
          context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(Order.invalid(), br);

          // The messages of the field errors are shown next to the item: no paths.
          assertThat(br.getFieldErrors()).singleElement()
              .satisfies(e -> assertThat(e.getField()).isEqualTo("lines[1].giftMessage"))
              .extracting(FieldError::getDefaultMessage)
              .isEqualTo("must not be empty when 'Gift wrapping' is true");
          assertThat(br.getGlobalErrors()).singleElement()
              .extracting(ObjectError::getDefaultMessage)
              .isEqualTo("'Gift message' in element 2 of 'Order lines' must not be empty when "
                  + "'Gift wrapping' in element 2 of 'Order lines' is true.");
        });
  }

  /** Defines the application's own validator. */
  @Configuration(proxyBeanMethods = false)
  static class UserValidatorConfig {

    @Bean
    LocalValidatorFactoryBean userValidator() {
      return new LocalValidatorFactoryBean();
    }
  }
}
