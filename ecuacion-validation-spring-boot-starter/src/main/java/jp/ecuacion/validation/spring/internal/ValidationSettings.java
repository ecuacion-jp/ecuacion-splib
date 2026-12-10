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
package jp.ecuacion.validation.spring.internal;

import java.util.Locale;
import jp.ecuacion.validation.spring.ErrorOrder;
import jp.ecuacion.validation.spring.autoconfigure.EcuacionValidationAutoConfiguration;
import org.springframework.core.env.PropertyResolver;

/**
 * Holds the settings of ecuacion-validation-spring-boot-starter read from the properties.
 *
 * <p>It's shared by {@code EcuacionValidationAutoConfiguration} and ecuacion-splib-web,
 *     so that the same properties are read in the same way.
 *     It's not intended for direct use by applications.</p>
 *
 * @param addFieldErrorMessagesToGlobalErrors the value of
 *     {@code jp.ecuacion.validation.spring.add-field-error-messages-to-global-errors}
 * @param showItemNamePath the value of {@code jp.ecuacion.validation.spring.show-item-name-path}
 * @param errorOrder the value of {@code jp.ecuacion.validation.spring.error-order}
 */
public record ValidationSettings(boolean addFieldErrorMessagesToGlobalErrors,
    boolean showItemNamePath, ErrorOrder errorOrder) {

  /**
   * Returns the settings with the default values.
   *
   * @return the settings
   */
  public static ValidationSettings defaults() {
    return new ValidationSettings(false, false, ErrorOrder.DECLARATION);
  }

  /**
   * Reads the settings from the properties.
   *
   * @param properties the properties, like Spring's {@code Environment}
   * @return the settings
   */
  public static ValidationSettings of(PropertyResolver properties) {
    ValidationSettings defaults = defaults();
    return new ValidationSettings(
        properties.getProperty(
            EcuacionValidationAutoConfiguration.PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS,
            Boolean.class, defaults.addFieldErrorMessagesToGlobalErrors()),
        properties.getProperty(EcuacionValidationAutoConfiguration.PROP_KEY_SHOW_ITEM_NAME_PATH,
            Boolean.class, defaults.showItemNamePath()),
        // Parsed here so that lowercase values work also without Spring Boot's conversion service.
        ErrorOrder.valueOf(properties.getProperty(EcuacionValidationAutoConfiguration
            .PROP_KEY_ERROR_ORDER, defaults.errorOrder().name()).strip()
            .toUpperCase(Locale.ROOT)));
  }
}
