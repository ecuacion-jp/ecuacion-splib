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

import java.util.ArrayList;
import java.util.List;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.splib.web.constant.SplibWebConstants;
import org.jspecify.annotations.Nullable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Adds messages shown at the top of the redirect target page.
 */
public class SplibGlobalMessageUtil {

  private SplibGlobalMessageUtil() {}

  /**
   * Adds a warning message shown at the top of the redirect target page.
   *
   * <p>Use this when the procedure completed but something needs the user's attention.
   *     It can be called multiple times to show multiple messages.
   *     The success message is shown together when it's also requested
   *     (e.g. by {@code ReturnUrlBuilder#showSuccessMessage()}).</p>
   *
   * @param redirectAttributes redirectAttributes
   * @param messageId message ID in {@code messages[_xxx].properties}
   * @param messageArgs message arguments
   */
  public static void addWarning(RedirectAttributes redirectAttributes, String messageId,
      @Nullable Object... messageArgs) {
    List<String> messages = new ArrayList<>();
    if (redirectAttributes.getFlashAttributes()
        .get(SplibWebConstants.KEY_GLOBAL_WARNINGS) instanceof List<?> existing) {
      existing.forEach(message -> messages.add(String.valueOf(message)));
    }

    messages.add(
        PropertiesFileUtil.getMessage(LocaleContextHolder.getLocale(), messageId, messageArgs));
    redirectAttributes.addFlashAttribute(SplibWebConstants.KEY_GLOBAL_WARNINGS, messages);
  }
}
