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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Locale;
import jp.ecuacion.splib.core.validation.BookingForm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/**
 * Tests that the validator registered by {@link EcuacionValidationAutoConfiguration}
 *     is used by Spring MVC's {@code @Valid}.
 */
@SpringBootTest(classes = SpringMvcValidTest.TestApplication.class)
@DisplayName("Spring MVC @Valid with EcuacionValidationAutoConfiguration")
class SpringMvcValidTest {

  private static final String EXPECTED =
      "checkIn: must be less than the value of 'Check-out date' / "
      + "companyName: must not be empty when 'Corporate booking' is true";

  @Autowired
  private WebApplicationContext context;

  private MockMvc mockMvc() {
    return MockMvcBuilders.webAppContextSetup(context).build();
  }

  @Test
  @DisplayName("@Valid @ModelAttribute with BindingResult")
  void modelAttribute() throws Exception {
    mockMvc().perform(post("/model-attribute").locale(Locale.ENGLISH).param("checkIn", "2026-03-10")
        .param("checkOut", "2026-03-08").param("corporate", "true").param("companyName", "")
        .param("guestName", "John")).andExpect(status().isOk())
        .andExpect(content().string(EXPECTED));
  }

  @Test
  @DisplayName("@Valid @RequestBody: MethodArgumentNotValidException")
  void requestBody() throws Exception {
    mockMvc().perform(post("/request-body").locale(Locale.ENGLISH)
        .contentType(MediaType.APPLICATION_JSON).content(JSON)).andExpect(status().isBadRequest())
        .andExpect(content().string(EXPECTED));
  }

  @Test
  @DisplayName("method validation (another parameter has a constraint): "
      + "HandlerMethodValidationException")
  void methodValidation() throws Exception {
    mockMvc().perform(post("/method-validation").locale(Locale.ENGLISH).param("note", "")
        .contentType(MediaType.APPLICATION_JSON).content(JSON)).andExpect(status().isBadRequest())
        .andExpect(content().string(EXPECTED));
  }

  @Test
  @DisplayName("type mismatch: only the binding error for the field")
  void typeMismatch() throws Exception {
    String body = mockMvc()
        .perform(post("/model-attribute").locale(Locale.ENGLISH).param("checkIn", "abc")
            .param("checkOut", "2026-03-08").param("corporate", "true")
            .param("companyName", "").param("guestName", "John"))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    assertThat(body).startsWith("checkIn: Failed to convert")
        .endsWith("companyName: must not be empty when 'Corporate booking' is true")
        .doesNotContain("must be less than");
  }

  @Test
  @DisplayName("Accept-Language decides the language of the messages")
  void acceptLanguage() throws Exception {
    mockMvc().perform(post("/request-body").header("Accept-Language", "ja")
        .contentType(MediaType.APPLICATION_JSON).content(JSON)).andExpect(status().isBadRequest())
        .andExpect(content().string("checkIn: 「チェックアウト日」より小さな値にしてください / "
            + "companyName: 「法人予約」がtrueの場合は空欄以外にしてください"));
  }

  @Test
  @DisplayName("@RequestBody List<@Valid X> (method validation): "
      + "the same fields and messages for the element")
  void listOfValidElements() throws Exception {
    mockMvc().perform(post("/list").locale(Locale.ENGLISH)
        .contentType(MediaType.APPLICATION_JSON).content("[" + JSON + "]"))
        .andExpect(status().isBadRequest()).andExpect(content().string(EXPECTED));
  }

  private static final String JSON = """
      {"checkIn": "2026-03-10", "checkOut": "2026-03-08", "corporate": true,
       "companyName": "", "guestName": "John"}
      """;

  private static String toString(Errors errors) {
    return toString(errors.getFieldErrors());
  }

  private static String toString(List<FieldError> fieldErrors) {
    return String.join(" / ", fieldErrors.stream()
        .sorted((a, b) -> a.getField().compareTo(b.getField()))
        .map(e -> e.getField() + ": " + e.getDefaultMessage()).toList());
  }

  /** Is the application for the test. */
  @SpringBootApplication
  static class TestApplication {

    /** Is the controller for the test. */
    @RestController
    static class TestController {

      @PostMapping("/model-attribute")
      String modelAttribute(@Valid @ModelAttribute BookingForm form,
          BindingResult bindingResult) {
        return SpringMvcValidTest.toString(bindingResult);
      }

      @PostMapping("/request-body")
      String requestBody(@Valid @RequestBody BookingForm form) {
        return "ok";
      }

      @PostMapping("/method-validation")
      String methodValidation(@Valid @RequestBody BookingForm form,
          @RequestParam @NotBlank String note) {
        return "ok";
      }

      @PostMapping("/list")
      String list(@RequestBody List<@Valid BookingForm> forms) {
        return "ok";
      }

      @ExceptionHandler
      @ResponseStatus(HttpStatus.BAD_REQUEST)
      String handle(MethodArgumentNotValidException ex) {
        return SpringMvcValidTest.toString(ex.getBindingResult());
      }

      @ExceptionHandler
      @ResponseStatus(HttpStatus.BAD_REQUEST)
      String handle(HandlerMethodValidationException ex) {
        return SpringMvcValidTest.toString(ex.getBeanResults().stream()
            .flatMap(r -> r.getFieldErrors().stream()).toList());
      }
    }
  }
}
