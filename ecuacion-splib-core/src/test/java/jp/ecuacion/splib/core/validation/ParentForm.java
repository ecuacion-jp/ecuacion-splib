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

import jakarta.validation.Valid;

/** Is a form which has {@link BookingForm} validated by cascading. */
public class ParentForm {

  @Valid
  private final BookingForm booking;

  /**
   * Constructs a new instance with {@code booking}.
   *
   * @param booking booking
   */
  public ParentForm(BookingForm booking) {
    this.booking = booking;
  }

  public BookingForm getBooking() {
    return booking;
  }
}
