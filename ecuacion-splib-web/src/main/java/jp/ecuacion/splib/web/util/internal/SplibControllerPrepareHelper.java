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
package jp.ecuacion.splib.web.util.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import jp.ecuacion.lib.core.violation.BusinessViolation;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.splib.ui.util.SplibViolationUtil;
import jp.ecuacion.splib.web.form.SplibGeneralForm;
import jp.ecuacion.splib.web.util.SplibLoginStateUtil;
import jp.ecuacion.splib.web.util.SplibSecurityUtil.RolesAndAuthoritiesBean;
import jp.ecuacion.validation.spring.internal.ValidationSettings;
import jp.ecuacion.validation.spring.internal.ViolationErrors;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;

/**
 * Handles shared form-preparation steps executed on every controller request handler,
 * including binding-result registration, transaction token check, and validation.
 */
@Component
public class SplibControllerPrepareHelper {

  private final HttpServletRequest request;

  private final SplibLoginStateUtil loginStateUtil;

  private final Validator validator;

  private final ValidationSettings validationSettings;

  SplibControllerPrepareHelper(HttpServletRequest request, SplibLoginStateUtil loginStateUtil,
      Validator validator, Environment environment) {
    this.request = request;
    this.loginStateUtil = loginStateUtil;
    this.validator = validator;
    this.validationSettings = ValidationSettings.of(environment);
  }

  /**
   * Validates {@code form} by Jakarta Validation and adds the violations to {@code violations}.
   *
   * <p>The violations are added in the order designated by
   *     {@code jp.ecuacion.validation.spring.error-order} of
   *     ecuacion-validation-spring-boot-starter, in the same way as Spring's {@code @Valid}
   *     with the starter.</p>
   *
   * @param form the form to validate
   * @param violations the violations to add to
   */
  public void addViolationsOf(Object form, Violations violations) {
    for (ConstraintViolation<Object> violation : ViolationErrors.order(validator.validate(form),
        validationSettings.errorOrder())) {
      violations.add(violation);
    }
  }

  /**
   * Registers a {@code BindingResult} for {@code form} in {@code model} under the
   *     conventional Spring MVC key, unless one is already present.
   *
   * @param model model
   * @param form form
   */
  public void registerBindingResult(Model model, SplibGeneralForm form) {
    String formName = StringUtils.uncapitalize(form.getClass().getSimpleName());
    String key = BindingResult.MODEL_KEY_PREFIX + formName;
    if (model.getAttribute(key) == null) {
      model.addAttribute(key, new BeanPropertyBindingResult(form, formName));
    }
  }

  /**
   * Verifies the transaction token submitted with the request.
   *
   * <p>The check is skipped when the html page does not include a token,
   *     or when the request is a server-side forward.</p>
   */
  public void transactionTokenCheck() {
    // When forwarding, all request parameters from before the forward are also included,
    // causing transactionCheck to run twice and resulting in an error.
    // To avoid this, skip the process when forwarding.
    String forward = request.getParameter("forward");
    if (forward != null && forward.equals("true")) {
      return;
    }

    String tokenFromHtml =
        (String) request.getParameter(TransactionTokenUtil.SESSION_KEY_TRANSACTION_TOKEN);

    if (tokenFromHtml != null
        && !new TransactionTokenUtil().consumeToken(request, tokenFromHtml)) {
      String msgId = "jp.ecuacion.splib.web.common.message.tokenInvalidate";
      new Violations().add(new BusinessViolation(msgId)).throwIfAny();
    }
  }

  /**
   * Runs bean validation and not-empty checks for each form that requests validation.
   *
   * @param forms forms to validate
   * @param bean roles and authorities of the current user; may be {@code null}
   */
  public void validateForms(SplibGeneralForm[] forms, @Nullable RolesAndAuthoritiesBean bean) {
    for (SplibGeneralForm form : forms) {
      if (form.getPrepareSettings().validates()) {
        validateForm(form, bean);
      }
    }
  }

  private void validateForm(SplibGeneralForm form, @Nullable RolesAndAuthoritiesBean bean) {
    Violations violations = new Violations();
    addViolationsOf(form, violations);

    List<Field> rootRecordFields = form.getRootRecordFields();
    if (!rootRecordFields.isEmpty()) {
      Field field = rootRecordFields.get(0);
      try {
        Object itemContainer = Objects.requireNonNull(field.get(form));
        form.validateNotEmpty(itemContainer, violations, LocaleContextHolder.getLocale(),
            loginStateUtil.getLoginState(), bean);

      } catch (IllegalAccessException ex) {
        throw new RuntimeException(ex);
      }
    }

    excludeConstraintViolationsMaskedByRequiredError(violations, form::toItemPropertyPath)
        .throwIfAny();
  }

  /**
   * Removes {@code ConstraintViolation}s whose item property path already has a
   * required-field {@code BusinessViolation} (added by {@link SplibGeneralForm#validateNotEmpty}
   * or {@code SplibValidationHelper}'s own not-empty check, both of which run independently of
   * Jakarta Validation).
   *
   * <p>Delegates to {@link SplibViolationUtil#excludeConstraintViolationsMaskedByRequiredError},
   * shared with other ecuacion-splib UI modules (see its javadoc for the full rationale and the
   * meaning of {@code toItemPropertyPath}).</p>
   *
   * @param violations violations collected so far
   * @param toItemPropertyPath converts a {@code ConstraintViolation}'s fully qualified
   *     {@code propertyPath} into the same shape as the {@code BusinessViolation} item property
   *     paths raised by the caller
   * @return a new {@code Violations} with the masked constraint violations removed
   */
  public Violations excludeConstraintViolationsMaskedByRequiredError(Violations violations,
      Function<String, String> toItemPropertyPath) {
    return SplibViolationUtil.excludeConstraintViolationsMaskedByRequiredError(violations,
        toItemPropertyPath);
  }
}
