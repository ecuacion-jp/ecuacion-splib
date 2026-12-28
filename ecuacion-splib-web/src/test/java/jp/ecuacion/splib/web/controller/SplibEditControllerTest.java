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
package jp.ecuacion.splib.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jp.ecuacion.splib.web.bean.WarnMessageBean;
import jp.ecuacion.splib.web.constant.SplibWebConstants;
import jp.ecuacion.splib.web.form.SplibEditForm;
import jp.ecuacion.splib.web.service.SplibEditService;
import jp.ecuacion.splib.web.util.SplibLoginStateUtil;
import jp.ecuacion.splib.web.util.internal.SplibControllerPrepareHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;

/** Tests whether {@link SplibEditController} fetches the data when it shows the page. */
@DisplayName("SplibEditController")
class SplibEditControllerTest {

  private final TestEditService service = mock(TestEditService.class);
  private final UserDetails loginUser = mock(UserDetails.class);
  private final TestEditForm form = new TestEditForm();
  private final Model model = new ExtendedModelMap();

  private final AnnotationConfigApplicationContext context =
      new AnnotationConfigApplicationContext();

  @BeforeEach
  void setUp() {
    context.registerBean(HttpServletRequest.class, () -> mock(HttpServletRequest.class));
    context.registerBean(HttpServletResponse.class, () -> mock(HttpServletResponse.class));
    context.registerBean(SplibLoginStateUtil.class, () -> mock(SplibLoginStateUtil.class));
    context.registerBean(SplibControllerPrepareHelper.class,
        () -> mock(SplibControllerPrepareHelper.class));
    context.registerBean(TestEditService.class, () -> service);
    context.registerBean(TestEditController.class);
    context.refresh();
  }

  @AfterEach
  void tearDown() {
    context.close();
  }

  private String showPage(boolean isInsert) throws Exception {
    TestEditController controller = context.getBean(TestEditController.class);
    return isInsert ? controller.showInsertPage(model, form, loginUser)
        : controller.showUpdatePage(model, form, loginUser);
  }

  @Nested
  @DisplayName("showInsertPage / showUpdatePage")
  class ShowPage {

    @ParameterizedTest(name = "isInsert = {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("Normal: the data is fetched")
    void normal(boolean isInsert) throws Exception {
      assertThat(showPage(isInsert)).isEqualTo("testEdit");

      assertThat(form.isInsert()).isEqualTo(isInsert);
      verify(service).page(form, loginUser);
      verify(service).prepareForm(form, loginUser);
    }

    @ParameterizedTest(name = "isInsert = {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("Redirected with a warning: the data is not fetched, to keep the input values")
    void warning(boolean isInsert) throws Exception {
      model.addAttribute(SplibWebConstants.KEY_WARN_MESSAGE,
          new WarnMessageBean("MSG_ID", "message", null));

      assertThat(showPage(isInsert)).isEqualTo("testEdit");

      assertThat(form.isInsert()).isEqualTo(isInsert);
      verify(service, never()).page(form, loginUser);
      verify(service).prepareForm(form, loginUser);
    }

    @ParameterizedTest(name = "isInsert = {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("Redirected with an error: the data is not fetched, and isInsert is unchanged")
    void error(boolean isInsert) throws Exception {
      BindingResult bindingResult = new BeanPropertyBindingResult(form, "testEditForm");
      bindingResult.reject("code", "message");
      model.addAttribute(BindingResult.MODEL_KEY_PREFIX + "testEditForm", bindingResult);

      assertThat(showPage(isInsert)).isEqualTo("testEdit");

      assertThat(form.isInsert()).isNull();
      verify(service, never()).page(form, loginUser);
      verify(service).prepareForm(form, loginUser);
    }
  }

  static class TestEditForm extends SplibEditForm {
  }

  abstract static class TestEditService extends SplibEditService<TestEditForm> {
  }

  static class TestEditController extends SplibEditController<TestEditForm, TestEditService> {
    TestEditController() {
      super(PageTemplatePatternEnum.SINGLE, "test");
    }
  }
}
