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
package jp.ecuacion.splib.core.validation;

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
   * <p>It's for when the order needs to be the same as Spring's standard validator.</p>
   *
   * <p>The order is not decided: Hibernate Validator returns the violations in a {@code Set},
   *     so the order may change with the input values or the locale of the messages.</p>
   */
  NONE,

  /**
   * Registers the errors in the order of the declarations of the fields they are linked to.
   *     It's the default.
   *
   * <p>The violations are sorted by
   *     {@code ConstraintViolationUtil#sortByDeclarationOrder(Collection)} of ecuacion-lib:
   *     the property path of the field (like {@code address.zipCode} or {@code rooms[0].type})
   *     is compared level by level, following child beans, lists and maps.
   *     A violation of a class-level validator like {@code @LessThan} is placed at the field
   *     designated by {@code propertyPath}, and violations not linked to any field come last.
   *     Sorting never drops an error, and the errors of the same field are always next to
   *     each other. See the method for details.</p>
   */
  DECLARATION
}
