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
package jp.ecuacion.splib.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.lib.core.logging.DetailLogger;
import jp.ecuacion.lib.core.util.ExceptionUtil;
import jp.ecuacion.lib.core.util.LogUtil;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.lib.core.violation.BusinessViolation;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.lib.core.violation.Violations.MessageParameters;
import jp.ecuacion.splib.web.constant.SplibWebConstants;
import jp.ecuacion.splib.web.exceptionhandler.SplibWebExceptionHandler;
import jp.ecuacion.splib.web.exceptionhandler.internal.ViolationBindingResultMapper;
import jp.ecuacion.splib.web.util.SplibValidationHelper;
import jp.ecuacion.splib.web.util.internal.RefererRedirectUtil;
import jp.ecuacion.validation.spring.autoconfigure.EcuacionValidationAutoConfiguration;
import jp.ecuacion.validation.spring.internal.ValidationSettings;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.env.Environment;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Auto-configures a minimal {@link ViolationException} handler when no
 * {@link SplibWebExceptionHandler} bean is present in the application context.
 *
 * <p>This allows applications that use only Jakarta Validation via
 *     {@link jp.ecuacion.splib.web.util.SplibValidationHelper} to display error messages
 *     without defining a full exception handler. Only {@link ViolationException} is handled;
 *     all other exceptions fall through to Spring Boot's default error handling.</p>
 *
 * <p>When {@link SplibValidationHelper#validate(Object, String)} is called with a return view
 *     name, the handler forwards to that view so that {@code th:errors} field-level display
 *     works. When called without a view name, it redirects to the referring page instead.</p>
 *
 * <p>Messages are shown next to each field when
 *     {@code jp.ecuacion.splib.web.process-result-message.shown-at-each-item} is {@code true}
 *     (default), and also at the top of the page when
 *     {@code jp.ecuacion.validation.spring.add-field-error-messages-to-global-errors} of
 *     ecuacion-validation-spring-boot-starter is {@code true} (default: {@code false}),
 *     in the same way as {@link SplibWebExceptionHandler}.</p>
 *
 * <p>It also rejects the property
 *     {@code jp.ecuacion.splib.web.process-result-message.shown-at-the-top}, removed in 5.0.0,
 *     at startup.</p>
 */
@AutoConfiguration
public class SplibWebExceptionHandlerAutoConfiguration {

  /** The property removed in 5.0.0. */
  static final String REMOVED_PROP_KEY_SHOWN_AT_THE_TOP =
      "jp.ecuacion.splib.web.process-result-message.shown-at-the-top";

  /**
   * Constructs a new instance.
   *
   * @param environment environment
   */
  SplibWebExceptionHandlerAutoConfiguration(Environment environment) {
    if (environment.containsProperty(REMOVED_PROP_KEY_SHOWN_AT_THE_TOP)) {
      throw new IllegalStateException("'" + REMOVED_PROP_KEY_SHOWN_AT_THE_TOP
          + "' was removed in ecuacion-splib 5.0.0. Use '"
          + EcuacionValidationAutoConfiguration.PROP_KEY_ADD_FIELD_ERROR_MESSAGES_TO_GLOBAL_ERRORS
          + "' of ecuacion-validation-spring-boot-starter instead (the same meaning).");
    }
  }

  /**
   * Minimal {@link ControllerAdvice} that handles only {@link ViolationException}.
   */
  @ControllerAdvice
  static class SplibValidationExceptionHandler {

    private final DetailLogger detailLog = new DetailLogger(this);

    private final HttpServletRequest request;

    private final ValidationSettings validationSettings;

    /**
     * Constructs a new instance.
     *
     * @param request request
     * @param environment environment
     */
    SplibValidationExceptionHandler(HttpServletRequest request, Environment environment) {
      this.request = request;
      this.validationSettings = ValidationSettings.of(environment);
    }

    /**
     * Handles {@link ViolationException}.
     *
     * <p>If a return view name was set via
     *     {@link SplibValidationHelper#validate(Object, String)}, forwards to that view.
     *     Otherwise redirects to the referring page.</p>
     *
     * @param exception the violation exception
     * @param model model
     * @param redirectAttributes redirect attributes
     * @return ModelAndView forwarding or redirecting on error
     */
    @ExceptionHandler(ViolationException.class)
    public ModelAndView handleViolationException(ViolationException exception, Model model,
        RedirectAttributes redirectAttributes) {

      Locale locale = LocaleContextHolder.getLocale();
      String viewName =
          (String) request.getAttribute(SplibValidationHelper.REQUEST_ATTR_RETURN_VIEW);
      Object form = request.getAttribute(SplibValidationHelper.REQUEST_ATTR_FORM);

      if (viewName != null && form != null) {
        return handleAsForward(exception, locale, viewName, form, model);
      }

      return handleAsRedirect(exception.getViolations(), locale, redirectAttributes);
    }

    /**
     * Registers the violations to the {@code BindingResult} of {@code form}
     *     by {@link ViolationBindingResultMapper}, as {@link SplibWebExceptionHandler} does,
     *     and shows its global errors at the top of the page.
     */
    private ModelAndView handleAsForward(ViolationException exception, Locale locale,
        String viewName, Object form, Model model) {

      boolean atItem = Boolean.parseBoolean(PropertiesFileUtil
          .getApplicationOrElse(SplibWebExceptionHandler.PROP_KEY_SHOWN_AT_EACH_ITEM, "true"));
      boolean atTop = validationSettings.addFieldErrorMessagesToGlobalErrors();

      String formName = StringUtils.uncapitalize(form.getClass().getSimpleName());
      String brKey = BindingResult.MODEL_KEY_PREFIX + formName;
      BindingResult br = model.getAttribute(brKey) instanceof BindingResult b ? b
          : new BeanPropertyBindingResult(form, formName);
      ViolationBindingResultMapper.addViolationErrorsToBindingResult(exception, br, atItem, atTop,
          validationSettings.showItemNamePath(), locale);
      model.addAttribute(brKey, br);

      List<String> topMessages = new ArrayList<>();
      for (ObjectError error : br.getGlobalErrors()) {
        if (error.getDefaultMessage() != null) {
          topMessages.add(error.getDefaultMessage());
        }
      }
      model.addAttribute(SplibWebConstants.KEY_GLOBAL_ERRORS, topMessages);

      return new ModelAndView(viewName, model.asMap());
    }

    private ModelAndView handleAsRedirect(Violations violations, Locale locale,
        RedirectAttributes redirectAttributes) {

      MessageParameters params = violations.messageParameters();
      List<String> errorMessages = new ArrayList<>();
      for (ConstraintViolation<?> cv : violations.getConstraintViolations()) {
        errorMessages.addAll(ExceptionUtil
            .getMessageList(new Violations().messageParameters(params).add(cv), locale, false));
      }
      for (BusinessViolation bv : violations.getBusinessViolations()) {
        errorMessages.addAll(ExceptionUtil.getMessageList(new Violations().add(bv), locale, false));
      }
      redirectAttributes.addFlashAttribute(SplibWebConstants.KEY_GLOBAL_ERRORS, errorMessages);

      // The Referer header is client-controlled; see RefererRedirectUtil's javadoc for why a
      // same-origin check is needed even after taking only the path and query.
      String redirectTarget = "/";
      String referer = request.getHeader("Referer");
      if (referer != null) {
        try {
          redirectTarget = RefererRedirectUtil.toSameOriginRedirectTarget(referer);
        } catch (IllegalArgumentException ex) {
          LogUtil.logSystemError(detailLog, ex);
        }
      }
      return new ModelAndView("redirect:" + redirectTarget);
    }
  }

  /**
   * Provides {@link SplibValidationExceptionHandler} when no {@link SplibWebExceptionHandler}
   * bean is present.
   *
   * @param request request
   * @param environment environment
   * @return a minimal validation exception handler
   */
  @Bean
  @ConditionalOnMissingBean(SplibWebExceptionHandler.class)
  SplibValidationExceptionHandler splibValidationExceptionHandler(HttpServletRequest request,
      Environment environment) {
    return new SplibValidationExceptionHandler(request, environment);
  }
}
