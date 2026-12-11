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

import jakarta.validation.Validator;
import jakarta.validation.executable.ExecutableValidator;
import jp.ecuacion.splib.core.validation.EcuacionLocalValidatorFactoryBean;
import jp.ecuacion.splib.core.validation.ErrorOrder;
import jp.ecuacion.splib.core.validation.internal.ValidationSettings;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnResource;
import org.springframework.boot.validation.MessageInterpolatorFactory;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Role;
import org.springframework.core.env.Environment;

/**
 * Registers {@link EcuacionLocalValidatorFactoryBean} as the default validator,
 *     in place of the one registered by Spring Boot's {@link ValidationAutoConfiguration}.
 *
 * <p>The bean is registered in the same way as Spring Boot's: the same bean name
 *     ({@code defaultValidator}) and role, the customizers of
 *     {@link ValidationConfigurationCustomizer} and the message interpolator
 *     created by {@link MessageInterpolatorFactory}.
 *     So it's used by Spring MVC's {@code @Valid} and method validation in the same way.</p>
 *
 * <p>Nothing is registered when the application defines its own {@link Validator} bean.</p>
 *
 * <p>It works only when the dependencies of the validation are on the classpath
 *     (Spring Boot's validation and ecuacion-lib-validation, which ecuacion-splib-core has
 *     as optional ones), so that it's enabled by ecuacion-validation-spring-boot-starter,
 *     but not by ecuacion-core-spring-boot-starter.</p>
 */
@AutoConfiguration(before = ValidationAutoConfiguration.class)
@ConditionalOnClass(value = ExecutableValidator.class,
    name = {"org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration",
        "jp.ecuacion.lib.validation.constraints.LessThan"})
@ConditionalOnResource(
    resources = "classpath:META-INF/services/jakarta.validation.spi.ValidationProvider")
public final class EcuacionValidationAutoConfiguration {

  /**
   * Is the key of the property to set
   *     {@link EcuacionLocalValidatorFactoryBean#setAddFieldErrorMessagesToGlobalErrors(boolean)}.
   */
  public static final String PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS =
      "jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors";

  /**
   * Is the key of the property to set
   *     {@link EcuacionLocalValidatorFactoryBean#setErrorOrder(ErrorOrder)}
   *     ({@code none} or {@code declaration}).
   */
  public static final String PROP_KEY_ERROR_ORDER = "jp.ecuacion.splib.core.validation.error-order";

  /**
   * Is the key of the property to set
   *     {@link EcuacionLocalValidatorFactoryBean#setShowItemNamePath(boolean)}.
   */
  public static final String PROP_KEY_SHOW_ITEM_NAME_PATH =
      "jp.ecuacion.splib.core.validation.show-item-name-path";

  private EcuacionValidationAutoConfiguration() {}

  /**
   * Creates the default validator.
   *
   * @param applicationContext the application context
   * @param customizers the customizers of the validation configuration
   * @param environment the environment
   * @return the default validator
   */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(Validator.class)
  static EcuacionLocalValidatorFactoryBean defaultValidator(
      ApplicationContext applicationContext,
      ObjectProvider<ValidationConfigurationCustomizer> customizers, Environment environment) {
    EcuacionLocalValidatorFactoryBean factoryBean = new EcuacionLocalValidatorFactoryBean();
    factoryBean.setConfigurationInitializer(configuration -> customizers.orderedStream()
        .forEach(customizer -> customizer.customize(configuration)));
    MessageInterpolatorFactory interpolatorFactory =
        new MessageInterpolatorFactory(applicationContext);
    factoryBean.setMessageInterpolator(interpolatorFactory.getObject());
    ValidationSettings settings = ValidationSettings.of(environment);
    factoryBean.setAddFieldErrorMessagesToGlobalErrors(
        settings.addFieldErrorMessagesToGlobalErrors());
    factoryBean.setShowItemNamePath(settings.showItemNamePath());
    factoryBean.setErrorOrder(settings.errorOrder());
    return factoryBean;
  }
}
