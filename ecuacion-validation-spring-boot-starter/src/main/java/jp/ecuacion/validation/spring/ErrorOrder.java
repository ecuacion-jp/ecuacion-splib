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
package jp.ecuacion.validation.spring;

/**
 * Is the order in which {@link EcuacionLocalValidatorFactoryBean} registers errors.
 *
 * <p>The order of the errors in {@code BindingResult} is the order in which
 *     {@code BindingResult#getGlobalErrors()} and {@code #fields.globalErrors()} of Thymeleaf
 *     return them, which matters when all the messages are shown at the top of a page.</p>
 */
public enum ErrorOrder {

  /**
   * Registers the errors in the order Jakarta Validation returns the violations,
   *     as Spring's standard validator does.
   *
   * <p>The order is not decided: Hibernate Validator returns the violations in a {@code Set},
   *     so the order may change with the input values or the locale of the messages.</p>
   */
  NONE,

  /**
   * Registers the errors in the order of the declarations of the fields they are linked to.
   *
   * <p>The property path of the field (like {@code address.zipCode} or
   *     {@code rooms[0].type}) is compared level by level: a property by the order of
   *     the declarations of the fields in the class of the value at that level
   *     (the fields of a superclass first), an element of a list or an array by its index,
   *     and an element of a map by its key as a string.
   *     A property without a field (only with a getter) comes after the fields at that level.
   *     A violation linked to more than one field (like {@code @AnyNotEmpty}) is placed at
   *     the first of them, and violations not linked to any field come last.
   *     Sorting never drops an error: when the position of a field cannot be decided
   *     (like a path which cannot be followed), the error is placed after the others.
   *     The errors at the same position (including those placed last) are sorted by
   *     the property paths of the fields and then by the message templates,
   *     so the errors of the same field are always next to each other
   *     and the order is the same every time.</p>
   *
   * <p>The order of the fields is obtained by {@link Class#getDeclaredFields()}, which returns
   *     them in the order of the declarations in the major JVMs, though the Java specification
   *     does not guarantee it.</p>
   */
  DECLARATION
}
