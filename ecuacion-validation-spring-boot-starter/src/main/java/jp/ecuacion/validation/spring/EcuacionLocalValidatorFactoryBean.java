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
package jp.ecuacion.validation.spring;

import jakarta.validation.ConstraintViolation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import jp.ecuacion.lib.core.jakartavalidation.constraints.MultiplePropertyPathsValidator;
import jp.ecuacion.lib.core.util.ConstraintViolationUtil;
import jp.ecuacion.lib.core.util.ExceptionUtil;
import jp.ecuacion.lib.core.util.ItemUtil;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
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
 *     When {@code globalErrorsWithItemNames} is {@code true}, a global error is also registered
 *     for a violation linked to items, so that all the messages can be shown at the top.</li>
 * <li>The errors are registered in the order Jakarta Validation returns the violations
 *     by default, as Spring's standard validator does. With {@link ErrorOrder#DECLARATION},
 *     they are registered in the order of the declarations of the fields
 *     they are linked to (see {@link #setErrorOrder(ErrorOrder)}).</li>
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

  private boolean globalErrorsWithItemNames;

  private ErrorOrder errorOrder = ErrorOrder.NONE;

  /**
   * Constructs a new instance.
   */
  public EcuacionLocalValidatorFactoryBean() {}

  /**
   * Sets whether a global error with the message with item names is also registered
   *     for a violation linked to items.
   *
   * <p>A violation not linked to any item is always registered as a global error.
   *     The default value is {@code false}.</p>
   *
   * @param globalErrorsWithItemNames {@code true} to register global errors also
   *     for violations linked to items
   */
  public void setGlobalErrorsWithItemNames(boolean globalErrorsWithItemNames) {
    this.globalErrorsWithItemNames = globalErrorsWithItemNames;
  }

  /**
   * Sets the order in which the errors are registered.
   *
   * <p>The default value is {@link ErrorOrder#NONE}, the order Jakarta Validation returns
   *     the violations in, as Spring's standard validator does.</p>
   *
   * @param errorOrder the order
   */
  public void setErrorOrder(ErrorOrder errorOrder) {
    this.errorOrder = errorOrder;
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

    List<Entry> entries = new ArrayList<>();
    for (ConstraintViolation<Object> violation : violations) {
      ConstraintViolation<Object> rooted = rootAtTarget(violation, errors);
      entries.add(new Entry(violation, rooted,
          rooted == null ? List.of() : determineFields(rooted), errorOrder));
    }
    if (errorOrder == ErrorOrder.DECLARATION) {
      entries.sort(Entry.COMPARATOR);
    }

    Locale locale = LocaleContextHolder.getLocale();
    for (Entry entry : entries) {
      ConstraintViolation<Object> rooted = entry.rooted();
      if (rooted == null) {
        // Not supported by ecuacion-lib: processed in the same way as Spring's standard validator.
        super.processConstraintViolations(Set.of(entry.violation()), errors);
        continue;
      }

      processConstraintViolation(entry.violation(), rooted, entry.linkedFields(), errors,
          failedFields, locale);
    }
  }

  /**
   * Is a violation to register, with what is needed to decide the order.
   *
   * @param violation the original violation
   * @param rooted the violation whose root bean is the target of {@code errors},
   *     or {@code null} if it cannot be obtained
   * @param linkedFields the fields the violation is linked to
   * @param key the key of {@link ErrorOrder#DECLARATION}: that of the first field,
   *     or {@code null} when it's not linked to any field, the key cannot be created,
   *     or the order is not used
   *
   * <p>It's package-private to test {@link #COMPARATOR}.</p>
   */
  record Entry(ConstraintViolation<Object> violation,
      @Nullable ConstraintViolation<Object> rooted, List<@NonNull String> linkedFields,
      @Nullable DeclarationOrderKey key) {

    /**
     * Sorts by the key (the violations without keys last), then by the fields and
     *     the message template so that the order is the same every time.
     *
     * <p>The violations without keys (placed last) are also sorted by the fields,
     *     so the errors of the same field are always next to each other.</p>
     */
    static final Comparator<Entry> COMPARATOR = Comparator
        .comparing(Entry::key, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(entry -> String.join(",", entry.linkedFields()))
        .thenComparing(entry -> entry.violation().getMessageTemplate());

    private Entry(ConstraintViolation<Object> violation,
        @Nullable ConstraintViolation<Object> rooted, List<@NonNull String> linkedFields,
        ErrorOrder errorOrder) {
      this(violation, rooted, linkedFields,
          errorOrder == ErrorOrder.DECLARATION && rooted != null
              ? linkedFields.stream()
                  .map(field -> DeclarationOrderKey.ofOrNull(rooted.getRootBean(), field))
                  .filter(Objects::nonNull).map(Objects::requireNonNull)
                  .min(Comparator.naturalOrder()).orElse(null)
              : null);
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
  private @Nullable ConstraintViolation<Object> rootAtTarget(
      ConstraintViolation<Object> violation, Errors errors) {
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
   *     used to build messages
   * @param linkedFields the fields the violation is linked to
   */
  private void processConstraintViolation(ConstraintViolation<Object> violation,
      ConstraintViolation<Object> rooted, List<@NonNull String> linkedFields, Errors errors,
      Set<String> failedFields, Locale locale) {
    String errorCode = determineErrorCode(violation.getConstraintDescriptor());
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

    if (fields.isEmpty() || globalErrorsWithItemNames) {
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
    boolean isMultiplePropertyPathsValidator = violation.getConstraintDescriptor()
        .getConstraintValidatorClasses().stream()
        .anyMatch(MultiplePropertyPathsValidator.class::isAssignableFrom);

    if (isMultiplePropertyPathsValidator) {
      return List.of(ItemUtil.getItemPropertyPaths(violation));
    }

    String field = determineField(violation);
    return field.isEmpty() ? List.of() : List.of(field);
  }

  private String getMessage(ConstraintViolation<Object> violation, Locale locale,
      boolean showsItemName) {
    return String.join(" ", ExceptionUtil.getMessageList(Set.of(violation), locale, showsItemName));
  }

  private void addFieldError(ConstraintViolation<Object> violation,
      ConstraintViolation<Object> rooted, Errors errors, String field, String errorCode,
      String message) {
    if (errors instanceof BindingResult bindingResult) {
      String nestedField = bindingResult.getNestedPath() + field;
      FieldError error = new FormattedFieldError(errors.getObjectName(), nestedField,
          getRejectedValue(field, rooted, bindingResult), false,
          bindingResult.resolveMessageCodes(errorCode, field), null, message);
      error.wrap(violation);
      bindingResult.addError(error);

    } else {
      errors.rejectValue(field, errorCode, message);
    }
  }

  private void addGlobalError(ConstraintViolation<Object> violation, Errors errors,
      String errorCode, String message) {
    if (errors instanceof BindingResult bindingResult) {
      ObjectError error = new FormattedObjectError(errors.getObjectName(),
          bindingResult.resolveMessageCodes(errorCode), null, message);
      error.wrap(violation);
      bindingResult.addError(error);

    } else {
      errors.reject(errorCode, message);
    }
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
