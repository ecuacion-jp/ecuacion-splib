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

import java.util.Locale;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.splib.web.exception.RedirectToHomePageException;
import jp.ecuacion.splib.web.markdown.service.MarkdownPageService;
import org.jspecify.annotations.Nullable;
import org.slf4j.event.Level;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Controller for Markdown-based pages. */
@Controller
public class ShowMarkdownPageController {

  private final MarkdownPageService markdownPageService;

  /** Constructor. */
  public ShowMarkdownPageController(MarkdownPageService markdownPageService) {
    this.markdownPageService = markdownPageService;
  }

  /**
   * Shows the Markdown page for the given page ID, in the requested language.
   *
   * @param id    the Markdown page identifier; may be absent when the URL is requested directly
   *              without its query string (e.g. by scanners stripping it off a known URL)
   * @param lang  optional language tag (e.g. {@code "ja"}) overriding the resolved locale; when
   *              absent, the locale resolved by the configured {@code LocaleResolver} is used
   * @param model the Spring MVC model
   * @return template name
   * @throws RedirectToHomePageException if {@code id} is absent or malformed, or no Markdown page
   *     is found for it, not even in the default language
   */
  @GetMapping("/public/showMarkdown/page")
  public String showMarkdownPage(@RequestParam(required = false) @Nullable String id,
      @RequestParam(required = false) @Nullable String lang, Model model) {

    // A missing id is not a system error but a malformed request from outside, so it's handled
    // the same way as an invalid id (redirect to home with an INFO log) instead of letting
    // Spring throw MissingServletRequestParameterException, which is logged as an ERROR.
    // No message is shown on the home page since there is no id to tell the user about.
    if (id == null) {
      throw new RedirectToHomePageException(Level.INFO,
          "Markdown page requested without id. Redirected to home page.");
    }

    // Validate input string to prevent from attacks.
    if (!MarkdownPageService.ID_PATTERN.matcher(id).matches()) {
      // The raw id is attacker-controlled and is both shown on the redirected-to page (escaped
      // by Thymeleaf's [[...]] there, so HTML injection isn't a concern) and logged (sanitized
      // automatically by AbstractLogger when SplibExceptionHandler logs it).
      // Control characters are replaced for the display: the page shows a message after "\n\n"
      // as sub-messages, one per line, so a link with an id like "x%0A%0A<any text>" could show
      // any text as if it were a genuine message. The length is capped to keep an unusually long
      // id from bloating the displayed page.
      String idForMessage = id.replaceAll("\\p{Cntrl}", "_");
      if (idForMessage.length() > 100) {
        idForMessage = idForMessage.substring(0, 100) + "...";
      }
      throw new RedirectToHomePageException(Level.INFO, "MARKDOWN_PAGE_NOT_FOUND_MSG",
          new String[] {idForMessage});
    }

    Locale locale = lang != null ? Locale.forLanguageTag(lang) : LocaleContextHolder.getLocale();
    String content = markdownPageService.renderMarkdownPage(locale, id)
        .orElseThrow(() -> new RedirectToHomePageException(Level.INFO,
            "MARKDOWN_PAGE_NOT_FOUND_MSG", new String[] {id}));

    model.addAttribute("content", content);
    model.addAttribute("currentMarkdownPageId", id);

    // "markdownPage.{id}.title" drives the page-base title area; when absent, the title area
    // stays empty and the Markdown's own heading (if any) is the only title shown.
    // Resolved eagerly with the same locale as the page content itself (rather than left
    // as a key for Thymeleaf to resolve against the ambient session locale), so the title
    // stays in sync with the content even when it is requested in a locale other than the
    // one currently active in the session (e.g. via an explicit lang= override).
    String titleKey = "markdownPage." + id + ".title";
    if (PropertiesFileUtil.hasMessage(titleKey)) {
      model.addAttribute("title", PropertiesFileUtil.getMessage(locale, titleKey));
    }

    return "page-markdown";
  }
}
