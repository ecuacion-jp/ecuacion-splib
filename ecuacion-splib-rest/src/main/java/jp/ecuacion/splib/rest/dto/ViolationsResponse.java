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
package jp.ecuacion.splib.rest.dto;

import java.util.List;
import org.jspecify.annotations.NonNull;

/**
 * Response body for validation errors, carrying the messages already resolved and localized
 * to the request's locale.
 *
 * <p>It's returned for a {@code jp.ecuacion.lib.core.exception.ViolationException} and for
 *     the violations of Jakarta Validation in controllers ({@code @Valid} and constraints on
 *     the parameters), in the same way as {@code BindingResult} with
 *     the validator of ecuacion-splib-core:</p>
 *
 * <ul>
 *   <li>{@code errors}: an error for each item a violation is linked to, with the path of
 *       the item (like {@code lines[1].quantity}) and the message without item names,
 *       since the client shows it next to the item.</li>
 *   <li>{@code messages}: the messages with item names, for a client which shows them in a
 *       list. A violation not linked to any item is always included. A violation linked to
 *       items is also included when
 *       {@code jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors} is
 *       {@code true}.</li>
 * </ul>
 *
 * @param messages the messages with item names
 * @param errors the errors linked to items
 */
public record ViolationsResponse(List<@NonNull String> messages,
    List<ViolationsResponse.@NonNull FieldErrorItem> errors) {

  /**
   * Is an error linked to an item.
   *
   * @param field the path of the item, like {@code lines[1].quantity}
   * @param message the message without item names
   */
  public record FieldErrorItem(String field, String message) {
  }
}
