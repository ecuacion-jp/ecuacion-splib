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
package jp.ecuacion.splib.web.util;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import jp.ecuacion.splib.web.constant.SplibWebConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

/**
 * Unit tests for {@link SplibGlobalMessageUtil}.
 */
class SplibGlobalMessageUtilTest {

  private static final String MESSAGE_ID = "jp.ecuacion.splib.web.common.message.success";

  private final RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

  @BeforeEach
  void setUp() {
    LocaleContextHolder.setLocale(Locale.ENGLISH);
  }

  @AfterEach
  void tearDown() {
    LocaleContextHolder.resetLocaleContext();
  }

  private List<?> warnings() {
    return (List<?>) Objects.requireNonNull(redirectAttributes.getFlashAttributes()
        .get(SplibWebConstants.KEY_GLOBAL_WARNINGS));
  }

  @Test
  void addWarning_flashesResolvedMessage() {
    SplibGlobalMessageUtil.addWarning(redirectAttributes, MESSAGE_ID);

    assertThat(warnings()).hasSize(1);
    assertThat(warnings().get(0)).asString().isNotBlank().doesNotContain(MESSAGE_ID);
  }

  @Test
  void addWarning_keepsMessagesAddedBefore() {
    SplibGlobalMessageUtil.addWarning(redirectAttributes, MESSAGE_ID);
    SplibGlobalMessageUtil.addWarning(redirectAttributes, MESSAGE_ID);

    assertThat(warnings()).hasSize(2);
  }
}
