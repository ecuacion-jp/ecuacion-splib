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

import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.Locale;
import jp.ecuacion.lib.validation.constraints.LessThan;
import jp.ecuacion.validation.spring.EcuacionLocalValidatorFactoryBean;
import jp.ecuacion.validation.spring.ErrorOrderForm;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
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
  @DisplayName("property not set: no global errors for violations linked to items")
  void globalErrorsWithItemNamesNotSet() {
    runner.run(context -> {
      BeanPropertyBindingResult br = new BeanPropertyBindingResult(Booking.invalid(), "booking");
      context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(Booking.invalid(), br);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrorCount()).isZero();
    });
  }

  @Test
  @DisplayName("global-errors-with-item-names=true: global errors are also added")
  void globalErrorsWithItemNames() {
    runner.withPropertyValues(
        EcuacionValidationAutoConfiguration.PROP_KEY_GLOBAL_ERRORS_WITH_ITEM_NAMES + "=true")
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
  @DisplayName("error-order=declaration: errors in the order of the declarations of the fields")
  void errorOrder() {
    runner.withPropertyValues(EcuacionValidationAutoConfiguration.PROP_KEY_ERROR_ORDER
        + "=declaration").run(context -> {
          ErrorOrderForm form = new ErrorOrderForm();
          BeanPropertyBindingResult br = new BeanPropertyBindingResult(form, "errorOrderForm");
          context.getBean(EcuacionLocalValidatorFactoryBean.class).validate(form, br);

          assertThat(br.getFieldErrors().stream().map(FieldError::getField).toList())
              .startsWith("code", "name", "address.zipCode", "address.city");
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
