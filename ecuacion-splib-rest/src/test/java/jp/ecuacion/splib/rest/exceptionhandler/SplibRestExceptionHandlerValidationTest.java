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
package jp.ecuacion.splib.rest.exceptionhandler;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.splib.core.validation.EcuacionLocalValidatorFactoryBean;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Verifies the responses of validation errors of {@link SplibRestExceptionHandler}:
 *     the errors linked to items are returned in {@code errors} with their paths,
 *     and the messages with item names in {@code messages}.
 */
@DisplayName("SplibRestExceptionHandler: validation errors")
class SplibRestExceptionHandlerValidationTest {

  private static final String MESSAGE_ID =
      "jp.ecuacion.lib.core.util.EmbeddedVariableUtil.paramNotFoundInMap.message";

  private static final String ADD_TO_GLOBAL =
      "jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors";

  /** Request body. */
  public static class OrderRequest {
    @NotEmpty
    private @Nullable String code;

    @Min(1)
    private int quantity;

    public @Nullable String getCode() {
      return code;
    }

    public void setCode(@Nullable String code) {
      this.code = code;
    }

    public int getQuantity() {
      return quantity;
    }

    public void setQuantity(int quantity) {
      this.quantity = quantity;
    }
  }

  @RestController
  static class ApiController {

    @PostMapping("/api/orders")
    String order(@Valid @RequestBody OrderRequest request) {
      return "ok";
    }

    @PostMapping("/api/orders-form")
    String orderForm(@Valid @ModelAttribute OrderRequest request) {
      return "ok";
    }

    @GetMapping("/api/items")
    String items(@RequestParam("page") @Min(1) int page) {
      return "ok";
    }

    @GetMapping("/api/violation-with-item")
    String violationWithItem() {
      throw new ViolationException(
          new Violations().add(new String[] {"code"}, MESSAGE_ID, "MY_VAR"));
    }

    @GetMapping("/api/violation-without-item")
    String violationWithoutItem() {
      throw new ViolationException(new Violations().add(MESSAGE_ID, "MY_VAR"));
    }
  }

  private @Nullable EcuacionLocalValidatorFactoryBean validator;

  @AfterEach
  void closeValidator() {
    EcuacionLocalValidatorFactoryBean toClose = validator;
    if (toClose != null) {
      toClose.close();
    }
  }

  private MockMvc mockMvc(boolean addFieldErrorMessagesToGlobalErrors) {
    EcuacionLocalValidatorFactoryBean newValidator = new EcuacionLocalValidatorFactoryBean();
    newValidator.setAddFieldErrorMessagesToGlobalErrors(addFieldErrorMessagesToGlobalErrors);
    newValidator.afterPropertiesSet();
    validator = newValidator;
    SplibRestExceptionHandler handler = new SplibRestExceptionHandler(null, null);
    handler.setEnvironment(new MockEnvironment().withProperty(ADD_TO_GLOBAL,
        Boolean.toString(addFieldErrorMessagesToGlobalErrors)));
    return MockMvcBuilders.standaloneSetup(new ApiController()).setControllerAdvice(handler)
        .setValidator(newValidator).build();
  }

  @Test
  @DisplayName("@Valid @RequestBody: field errors in errors, no messages by default")
  void requestBody() throws Exception {
    mockMvc(false).perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
        .content("{\"code\": \"\", \"quantity\": 0}")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(2))
        .andExpect(jsonPath("$.errors[?(@.field == 'code')].message").value("must not be empty"))
        .andExpect(jsonPath("$.errors[?(@.field == 'quantity')]").exists())
        .andExpect(jsonPath("$.messages.length()").value(0));
  }

  @Test
  @DisplayName("@Valid @RequestBody: also in messages with the setting")
  void requestBodyAddedToMessages() throws Exception {
    mockMvc(true).perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
        .content("{\"code\": \"\", \"quantity\": 0}")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(2))
        .andExpect(jsonPath("$.messages.length()").value(2));
  }

  @Test
  @DisplayName("@Valid @ModelAttribute with a value which cannot be converted: "
      + "a generic message, not Spring's one telling the Java types")
  void bindingFailure() throws Exception {
    mockMvc(false).perform(post("/api/orders-form").param("code", "A").param("quantity", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0].field").value("quantity"))
        .andExpect(jsonPath("$.errors[0].message").value("The value is not in a valid format."))
        .andExpect(content().string(not(containsString("java."))));
  }

  @Test
  @DisplayName("constraint on a parameter: linked to the name of the parameter")
  void requestParam() throws Exception {
    mockMvc(false).perform(get("/api/items").param("page", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("page"))
        .andExpect(jsonPath("$.errors[0].message").value("must be greater than or equal to 1"))
        .andExpect(jsonPath("$.messages.length()").value(0));
  }

  @Test
  @DisplayName("ViolationException linked to an item: in errors, not in messages by default")
  void violationWithItem() throws Exception {
    mockMvc(false).perform(get("/api/violation-with-item")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("code"))
        .andExpect(jsonPath("$.messages.length()").value(0));
  }

  @Test
  @DisplayName("ViolationException linked to an item: also in messages with the setting")
  void violationWithItemAddedToMessages() throws Exception {
    mockMvc(true).perform(get("/api/violation-with-item")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("code"))
        .andExpect(jsonPath("$.messages.length()").value(1));
  }

  @Test
  @DisplayName("ViolationException not linked to any item: in messages")
  void violationWithoutItem() throws Exception {
    mockMvc(false).perform(get("/api/violation-without-item")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(0))
        .andExpect(jsonPath("$.messages.length()").value(1));
  }
}
