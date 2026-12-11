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
package jp.ecuacion.splib.core.validation.internal;

import jakarta.validation.ConstraintViolation;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import jp.ecuacion.lib.core.jakartavalidation.constraints.MultiplePropertyPathsValidator;
import jp.ecuacion.lib.core.util.ConstraintViolationUtil;
import jp.ecuacion.lib.core.util.ExceptionUtil;
import jp.ecuacion.lib.core.util.ItemUtil;
import jp.ecuacion.lib.core.violation.Violations.MessageParameters;
import jp.ecuacion.splib.core.validation.ErrorOrder;
import org.jspecify.annotations.Nullable;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

/**
 * Registers a {@link ConstraintViolation} to a {@link BindingResult} as field errors
 *     and global errors with the messages built by ecuacion-lib.
 *
 * <p>It's shared by {@code EcuacionLocalValidatorFactoryBean} and ecuacion-splib-web,
 *     so that the errors are registered in the same way.
 *     It's not intended for direct use by applications.</p>
 */
public final class ViolationErrors {

  private ViolationErrors() {}

  /**
   * Returns whether the items of the violation are designated by the {@code propertyPath}
   *     attribute of the constraint, like a class-level validator of ecuacion-lib.
   *
   * <p>The items of such a violation are obtained by
   *     {@link ItemUtil#getItemPropertyPaths(ConstraintViolation)}.</p>
   *
   * @param violation the violation
   * @return {@code true} if the items are designated by the {@code propertyPath} attribute
   */
  public static boolean isLinkedByPropertyPathAttribute(ConstraintViolation<?> violation) {
    return violation.getConstraintDescriptor().getConstraintValidatorClasses().stream()
        .anyMatch(MultiplePropertyPathsValidator.class::isAssignableFrom);
  }

  /**
   * Returns the violations in the order designated by {@code errorOrder}.
   *
   * @param <V> the type of the violations
   * @param violations the violations
   * @param errorOrder the order
   * @return the violations in the order
   */
  public static <V extends ConstraintViolation<?>> List<V> order(Collection<V> violations,
      ErrorOrder errorOrder) {
    return errorOrder == ErrorOrder.DECLARATION
        ? ConstraintViolationUtil.sortByDeclarationOrder(violations)
        : List.copyOf(violations);
  }

  /**
   * Returns whether a violation is registered as a global error.
   *
   * <p>A violation not linked to any item is always registered as a global error,
   *     since it cannot be shown next to an item. A violation linked to items is also
   *     registered as a global error when {@code addFieldErrorMessagesToGlobalErrors}
   *     ({@code jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors})
   *     is {@code true}, so that all the messages can be shown at the top.</p>
   *
   * @param linkedToItems whether the violation is registered as field errors of items
   * @param addFieldErrorMessagesToGlobalErrors the value of
   *     {@code jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors}
   * @return {@code true} if the violation is registered as a global error
   */
  public static boolean isRegisteredAsGlobalError(boolean linkedToItems,
      boolean addFieldErrorMessagesToGlobalErrors) {
    return !linkedToItems || addFieldErrorMessagesToGlobalErrors;
  }

  /**
   * Returns the message parameters to build the messages of the global errors.
   *
   * <p>When {@code showItemNamePath}
   *     ({@code jp.ecuacion.splib.core.validation.show-item-name-path}) is {@code true},
   *     a copy of {@code messageParameters} with {@code showsItemNamePath = true} is returned,
   *     so that the item names are shown with the item names of their paths.
   *     It's applied only to the messages of the global errors, not to those of the field
   *     errors, since they are shown next to the item and the other items in them
   *     (like the item of a condition) are usually in the same bean.
   *     {@code messageParameters} itself is not changed.</p>
   *
   * @param messageParameters the message parameters
   * @param showItemNamePath the value of
   *     {@code jp.ecuacion.splib.core.validation.show-item-name-path}
   * @return the message parameters for the global errors
   */
  public static MessageParameters forGlobalErrors(MessageParameters messageParameters,
      boolean showItemNamePath) {
    if (!showItemNamePath || messageParameters.showsItemNamePath()) {
      return messageParameters;
    }

    return new MessageParameters().showsItemName(messageParameters.showsItemName())
        .showsItemNamePath(true).messagePrefix(messageParameters.getMessagePrefix())
        .messagePostfix(messageParameters.getMessagePostfix())
        .representativePropertyPath(messageParameters.getRepresentativePropertyPath());
  }

  /**
   * Returns the message of the violation built by ecuacion-lib.
   *
   * @param <T> the type of the root bean
   * @param violation the violation
   * @param locale the locale
   * @param showsItemName {@code true} to build the message with item names
   * @param messageParameters the message parameters
   * @return the message
   */
  public static <T> String getMessage(ConstraintViolation<T> violation, Locale locale,
      boolean showsItemName, MessageParameters messageParameters) {
    return String.join(" ", ExceptionUtil.getMessageList(Set.of(violation), locale,
        showsItemName, messageParameters));
  }

  /**
   * Registers a field error.
   *
   * <p>The error has the same error codes as Spring's standard validator,
   *     and {@code violation} can be obtained by {@code error.unwrap(ConstraintViolation.class)}.
   *     </p>
   *
   * @param bindingResult the binding result
   * @param violation the violation, which is kept in the error
   * @param field the field, relative to the nested path of {@code bindingResult}
   * @param rejectedValue the rejected value
   * @param errorCode the error code, like {@code LessThan}
   * @param message the message
   */
  public static void addFieldError(BindingResult bindingResult, ConstraintViolation<?> violation,
      String field, @Nullable Object rejectedValue, String errorCode, String message) {
    FieldError error = new FormattedFieldError(bindingResult.getObjectName(),
        bindingResult.getNestedPath() + field, rejectedValue, false,
        bindingResult.resolveMessageCodes(errorCode, field), null, message);
    error.wrap(violation);
    bindingResult.addError(error);
  }

  /**
   * Registers a global error.
   *
   * <p>The error has the same error codes as Spring's standard validator,
   *     and {@code violation} can be obtained by {@code error.unwrap(ConstraintViolation.class)}.
   *     </p>
   *
   * @param bindingResult the binding result
   * @param violation the violation, which is kept in the error
   * @param errorCode the error code, like {@code LessThan}
   * @param message the message
   */
  public static void addGlobalError(BindingResult bindingResult,
      ConstraintViolation<?> violation, String errorCode, String message) {
    ObjectError error = new FormattedObjectError(bindingResult.getObjectName(),
        bindingResult.resolveMessageCodes(errorCode), null, message);
    error.wrap(violation);
    bindingResult.addError(error);
  }

  /**
   * Is a {@link FieldError} whose default message is already formatted.
   *
   * <p>The default message is not formatted again by {@code MessageFormat},
   *     even when {@code spring.messages.always-use-message-format} is {@code true},
   *     as Spring's standard validator does for a message without placeholders.
   *     Otherwise single quotes in the message (like {@code 'Check-out date'}) are removed.</p>
   */
  private static final class FormattedFieldError extends FieldError {

    private static final long serialVersionUID = 1L;

    private FormattedFieldError(String objectName, String field, @Nullable Object rejectedValue,
        boolean bindingFailure, String @Nullable [] codes, Object @Nullable [] arguments,
        String defaultMessage) {
      super(objectName, field, rejectedValue, bindingFailure, codes, arguments, defaultMessage);
    }

    @Override
    public boolean shouldRenderDefaultMessage() {
      return false;
    }
  }

  /**
   * Is an {@link ObjectError} whose default message is already formatted.
   *
   * <p>See {@link FormattedFieldError}.</p>
   */
  private static final class FormattedObjectError extends ObjectError {

    private static final long serialVersionUID = 1L;

    private FormattedObjectError(String objectName, String @Nullable [] codes,
        Object @Nullable [] arguments, String defaultMessage) {
      super(objectName, codes, arguments, defaultMessage);
    }

    @Override
    public boolean shouldRenderDefaultMessage() {
      return false;
    }
  }
}
