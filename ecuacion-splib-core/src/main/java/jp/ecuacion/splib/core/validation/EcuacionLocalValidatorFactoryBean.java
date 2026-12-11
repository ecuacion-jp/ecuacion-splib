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

import jakarta.validation.ConstraintViolation;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import jp.ecuacion.lib.core.util.ConstraintViolationUtil;
import jp.ecuacion.lib.core.util.ExceptionUtil;
import jp.ecuacion.lib.core.util.ItemUtil;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.lib.core.violation.Violations.MessageParameters;
import jp.ecuacion.splib.core.validation.internal.ViolationErrors;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * Provides a {@link LocalValidatorFactoryBean} which registers the violations of Jakarta
 *     Validation to Spring's {@link Errors} with the messages built by ecuacion-lib.
 *
 * <p>With Spring's standard validator, the messages of the validators of ecuacion-lib-validation
 *     are left as message keys
 *     (like {@code {jp.ecuacion.lib.validation.constraints.LessThan.message}}),
 *     since they are resolved not by the message interpolator but by {@link ExceptionUtil}.
 *     And a violation of a class-level validator (like {@code @LessThan}) is registered
 *     as a global error, not linked to the fields designated by its {@code propertyPath}.</p>
 *
 * <p>This class registers each violation as follows:</p>
 *
 * <ul>
 * <li>A field error is registered for each item the violation is linked to
 *     (decided by {@link ItemUtil#getItemPropertyPaths(ConstraintViolation)} for a class-level
 *     validator of ecuacion-lib), with the message without item names,
 *     since it is shown next to the item.</li>
 * <li>When the violation is not linked to any item, a global error is registered
 *     with the message with item names.
 *     When {@code addFieldErrorMessagesToGlobalErrors} is {@code true}, the message of
 *     a violation linked to items is also added to the global errors (with item names,
 *     since it is shown apart from the item), so that all the messages can be shown at the top.
 *     </li>
 * <li>The errors are registered in the order of the declarations of the fields
 *     they are linked to by default, sorted by
 *     {@link ConstraintViolationUtil#sortByDeclarationOrder(java.util.Collection)},
 *     so that the messages shown at the top are in the order of the items.
 *     With {@link ErrorOrder#NONE}, they are registered in the order Jakarta Validation returns
 *     the violations, as Spring's standard validator does
 *     (see {@link #setErrorOrder(ErrorOrder)}).</li>
 * <li>With {@link #setShowItemNamePath(boolean)}, the item names in the messages of
 *     the global errors are shown with the item names of their paths
 *     (useful for nested beans and lists).</li>
 * <li>As Spring's standard validator does, no error is registered for a field
 *     whose value failed to be bound, and the original {@link ConstraintViolation}
 *     can be obtained by {@code error.unwrap(ConstraintViolation.class)}.</li>
 * </ul>
 *
 * <p>The same applies to the parameters validated by {@code @Valid} in Spring's method validation
 *     (like a controller method which also has a constraint on another parameter).
 *     The violations are converted by
 *     {@link ConstraintViolationUtil#toBeanViolation(ConstraintViolation)} so that the value of
 *     the parameter is the root bean. A violation which cannot be converted so is registered
 *     in the same way as Spring's standard validator.</p>
 *
 * <p>The messages are built in the locale of {@link LocaleContextHolder}.
 *     The errors have the same error codes as Spring's standard validator
 *     (like {@code LessThan.bookingForm.checkIn}), so a message defined for a code
 *     in the {@code MessageSource} is used in place of the message of ecuacion-lib, as usual.
 *     The messages of ecuacion-lib are already formatted, so the errors have no arguments
 *     and the messages are not formatted again by {@code MessageFormat}.</p>
 */
public class EcuacionLocalValidatorFactoryBean extends LocalValidatorFactoryBean {

  private boolean addFieldErrorMessagesToGlobalErrors;

  private ErrorOrder errorOrder = ErrorOrder.DECLARATION;

  private boolean showItemNamePath;

  /**
   * Constructs a new instance.
   */
  public EcuacionLocalValidatorFactoryBean() {}

  /**
   * Sets whether the messages of the field errors are also added to the global errors.
   *
   * <p>When {@code true}, a global error is also registered for a violation linked to items.
   *     Its message has item names (like {@code 'Check-in date' must be less than the value of
   *     'Check-out date'.}), since it is shown apart from the items.
   *     A violation not linked to any item is always registered as a global error.
   *     The default value is {@code false}.</p>
   *
   * @param addFieldErrorMessagesToGlobalErrors {@code true} to add the messages of the field
   *     errors also to the global errors
   */
  public void setAddFieldErrorMessagesToGlobalErrors(boolean addFieldErrorMessagesToGlobalErrors) {
    this.addFieldErrorMessagesToGlobalErrors = addFieldErrorMessagesToGlobalErrors;
  }

  /**
   * Sets the order in which the errors are registered.
   *
   * <p>The default value is {@link ErrorOrder#DECLARATION}, the order of the declarations of
   *     the fields the errors are linked to. Unlike Spring's standard validator, whose order
   *     is not decided ({@link ErrorOrder#NONE}), the errors are always in the same order.</p>
   *
   * @param errorOrder the order
   */
  public void setErrorOrder(ErrorOrder errorOrder) {
    this.errorOrder = errorOrder;
  }

  /**
   * Sets whether the item names in the messages of the global errors are shown
   *     with the item names of their paths,
   *     like {@code 'Product code' in element 2 of 'Order lines'}.
   *
   * <p>It's set to {@link Violations.MessageParameters#showsItemNamePath(boolean)}
   *     to build the messages with item names, which are registered as global errors.
   *     It's useful when the target has nested beans or lists,
   *     since the item name alone does not tell which element it belongs to.
   *     It does not apply to the messages of the field errors, since they are shown
   *     next to the item and the other items in them (like the item of a condition)
   *     are usually in the same bean.
   *     The default value is {@code false}.</p>
   *
   * @param showItemNamePath {@code true} to show the item names of the paths
   */
  public void setShowItemNamePath(boolean showItemNamePath) {
    this.showItemNamePath = showItemNamePath;
  }

  /**
   * Registers the violations to {@code errors} with the messages built by ecuacion-lib.
   *
   * @param violations the violations
   * @param errors the errors to register the violations to
   */
  @Override
  protected void processConstraintViolations(Set<ConstraintViolation<Object>> violations,
      Errors errors) {

    // Same as Spring's standard validator: no error is registered for a field
    // whose value failed to be bound, since the binding error is already registered.
    Set<String> failedFields = new HashSet<>();
    for (FieldError fieldError : errors.getFieldErrors()) {
      if (fieldError.isBindingFailure()) {
        failedFields.add(fieldError.getField());
      }
    }

    // Kept as it is with NONE, as Spring's standard validator does.
    Collection<ConstraintViolation<Object>> ordered = errorOrder == ErrorOrder.NONE ? violations
        : ViolationErrors.order(violations, errorOrder);

    Locale locale = LocaleContextHolder.getLocale();
    for (ConstraintViolation<Object> violation : ordered) {
      ConstraintViolation<Object> rooted = rootAtTarget(violation, errors);
      if (rooted == null) {
        // Not supported by ecuacion-lib: processed in the same way as Spring's standard validator.
        super.processConstraintViolations(Set.of(violation), errors);
        continue;
      }

      processConstraintViolation(violation, rooted, errors, failedFields, locale);
    }
  }

  /**
   * Returns the violation whose root bean is the target of {@code errors},
   *     or {@code null} if it cannot be obtained.
   *
   * <p>A violation of a method parameter (in Spring's method validation) is converted
   *     by {@link ConstraintViolationUtil#toBeanViolation(ConstraintViolation)},
   *     whose root bean is the value of the parameter (or its element),
   *     which Spring sets as the target of {@code errors}.
   *     The others are returned as they are.</p>
   *
   * <p>The objects are compared by reference, since what matters is whether they are the same
   *     object (not converted, or rooted at the target itself).</p>
   */
  @SuppressWarnings({"unchecked", "ReferenceEquality"})
  private @Nullable ConstraintViolation<Object> rootAtTarget(ConstraintViolation<Object> violation,
      Errors errors) {
    ConstraintViolation<?> converted = ConstraintViolationUtil.toBeanViolation(violation);
    if (converted == violation) {
      return violation;
    }

    return errors instanceof BindingResult bindingResult
        && converted.getRootBean() == bindingResult.getTarget()
            ? (ConstraintViolation<Object>) converted
            : null;
  }

  /**
   * Registers a violation.
   *
   * @param violation the original violation, which is kept in the errors
   * @param rooted the violation whose root bean is the target of {@code errors},
   *     used to build messages and decide the fields
   */
  private void processConstraintViolation(ConstraintViolation<Object> violation,
      ConstraintViolation<Object> rooted, Errors errors, Set<String> failedFields, Locale locale) {
    String errorCode = determineErrorCode(violation.getConstraintDescriptor());
    List<@NonNull String> linkedFields = determineFields(rooted);
    List<@NonNull String> fields =
        linkedFields.stream().filter(field -> !failedFields.contains(field)).toList();

    // A violation whose fields all failed to be bound is not registered at all,
    // as Spring's standard validator does.
    if (!linkedFields.isEmpty() && fields.isEmpty()) {
      return;
    }

    if (!fields.isEmpty()) {
      String message = getMessage(rooted, locale, false);
      for (String field : fields) {
        addFieldError(violation, rooted, errors, field, errorCode, message);
      }
    }

    if (ViolationErrors.isRegisteredAsGlobalError(!fields.isEmpty(),
        addFieldErrorMessagesToGlobalErrors)) {
      addGlobalError(violation, errors, errorCode, getMessage(rooted, locale, true));
    }
  }

  /**
   * Returns the fields the violation is linked to, relative to the target of {@code errors}.
   *
   * <p>For a class-level validator of ecuacion-lib, the fields are decided by
   *     {@link ItemUtil#getItemPropertyPaths(ConstraintViolation)}.
   *     For the others, Spring's {@link #determineField(ConstraintViolation)} is used,
   *     and an empty list is returned when it's empty (the root bean itself).</p>
   */
  private List<@NonNull String> determineFields(ConstraintViolation<Object> violation) {
    if (ViolationErrors.isLinkedByPropertyPathAttribute(violation)) {
      return List.of(ItemUtil.getItemPropertyPaths(violation));
    }

    String field = determineField(violation);
    return field.isEmpty() ? List.of() : List.of(field);
  }

  private String getMessage(ConstraintViolation<Object> violation, Locale locale,
      boolean showsItemName) {
    MessageParameters params = Violations.newMessageParameters();
    return ViolationErrors.getMessage(violation, locale, showsItemName,
        showsItemName ? ViolationErrors.forGlobalErrors(params, showItemNamePath) : params);
  }

  private void addFieldError(ConstraintViolation<Object> violation,
      ConstraintViolation<Object> rooted, Errors errors, String field, String errorCode,
      String message) {
    if (errors instanceof BindingResult bindingResult) {
      ViolationErrors.addFieldError(bindingResult, violation, field,
          getRejectedValue(field, rooted, bindingResult), errorCode, message);

    } else {
      errors.rejectValue(field, errorCode, message);
    }
  }

  private void addGlobalError(ConstraintViolation<Object> violation, Errors errors,
      String errorCode, String message) {
    if (errors instanceof BindingResult bindingResult) {
      ViolationErrors.addGlobalError(bindingResult, violation, errorCode, message);

    } else {
      errors.reject(errorCode, message);
    }
  }
}
