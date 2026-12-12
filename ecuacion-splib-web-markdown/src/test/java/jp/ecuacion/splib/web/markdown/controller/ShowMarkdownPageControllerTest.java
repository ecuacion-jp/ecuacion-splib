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
package jp.ecuacion.splib.web.markdown.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;

import jp.ecuacion.splib.web.exception.RedirectToHomePageException;
import jp.ecuacion.splib.web.markdown.service.MarkdownPageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

@DisplayName("ShowMarkdownPageController")
class ShowMarkdownPageControllerTest {

  private final ShowMarkdownPageController controller =
      new ShowMarkdownPageController(mock(MarkdownPageService.class));

  private String[] messageArgsOf(String id) {
    RedirectToHomePageException ex = catchThrowableOfType(RedirectToHomePageException.class,
        () -> controller.showMarkdownPage(id, null, new ExtendedModelMap()));
    return ex.getMessageArgs();
  }

  @Test
  @DisplayName("replaces control characters of an invalid id, "
      + "so that it cannot add sub-messages to the displayed message")
  void controlCharactersReplaced() {
    assertThat(messageArgsOf("x\r\n\r\nfake message")).containsExactly("x____fake message");
  }

  @Test
  @DisplayName("caps the length of an invalid id")
  void lengthCapped() {
    assertThat(messageArgsOf("!".repeat(150))).containsExactly("!".repeat(100) + "...");
  }
}
