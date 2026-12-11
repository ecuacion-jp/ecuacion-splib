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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.lib.validation.constraints.AnyNotNull;
import jp.ecuacion.splib.web.config.SplibWebExceptionHandlerAutoConfiguration.SplibValidationExceptionHandler;
import jp.ecuacion.splib.web.constant.SplibWebConstants;
import jp.ecuacion.splib.web.util.SplibValidationHelper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/**
 * Tests {@link SplibWebExceptionHandlerAutoConfiguration}.
 */
class SplibWebExceptionHandlerAutoConfigurationTest {

  private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(SplibWebExceptionHandlerAutoConfiguration.class));

  @AfterEach
  void resetLocale() {
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void startsWithoutRemovedProperty() {
    runner.run(context -> assertThat(context).hasNotFailed());
  }

  @Test
  void removedPropertyIsRejectedAtStartup() {
    runner.withPropertyValues(
        SplibWebExceptionHandlerAutoConfiguration.REMOVED_PROP_KEY_SHOWN_AT_THE_TOP + "=true")
        .run(context -> assertThat(context).hasFailed().getFailure().rootCause()
            .hasMessageContaining(
                "jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors"));
  }

  /**
   * Form with a class-level validator, whose violation is linked to {@code name}.
   */
  @AnyNotNull(propertyPath = {"name"})
  static class TestForm {
    @SuppressWarnings("unused")
    @Nullable
    String name;
  }

  @Test
  void forward_classLevelViolationIsLinkedToItem() {
    LocaleContextHolder.setLocale(Locale.ROOT);
    TestForm form = new TestForm();
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getAttribute(SplibValidationHelper.REQUEST_ATTR_RETURN_VIEW)).thenReturn("view");
    when(request.getAttribute(SplibValidationHelper.REQUEST_ATTR_FORM)).thenReturn(form);
    SplibValidationExceptionHandler handler =
        new SplibValidationExceptionHandler(request, new MockEnvironment());
    Model model = new ExtendedModelMap();

    handler.handleViolationException(new ViolationException(new Violations().validate(form)),
        model, new RedirectAttributesModelMap());

    BindingResult br = (BindingResult) Objects
        .requireNonNull(model.getAttribute(BindingResult.MODEL_KEY_PREFIX + "testForm"));
    assertThat(br.getFieldErrors()).hasSize(1);
    assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
    // add-field-error-messages-to-global-errors=false (default): only the summary at the top.
    assertThat((List<?>) model.getAttribute(SplibWebConstants.KEY_GLOBAL_ERRORS)).hasSize(1);
  }

  @Test
  void forward_addFieldErrorMessagesToGlobalErrors() {
    LocaleContextHolder.setLocale(Locale.ROOT);
    TestForm form = new TestForm();
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(request.getAttribute(SplibValidationHelper.REQUEST_ATTR_RETURN_VIEW)).thenReturn("view");
    when(request.getAttribute(SplibValidationHelper.REQUEST_ATTR_FORM)).thenReturn(form);
    SplibValidationExceptionHandler handler = new SplibValidationExceptionHandler(request,
        new MockEnvironment().withProperty(
            "jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors", "true"));
    Model model = new ExtendedModelMap();

    handler.handleViolationException(new ViolationException(new Violations().validate(form)),
        model, new RedirectAttributesModelMap());

    // The message of the violation and the summary.
    assertThat((List<?>) model.getAttribute(SplibWebConstants.KEY_GLOBAL_ERRORS)).hasSize(2);
  }
}
