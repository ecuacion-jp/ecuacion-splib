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

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import jp.ecuacion.lib.validation.constraints.LessThan;
import jp.ecuacion.lib.validation.constraints.NotEmptyWhen;
import org.jspecify.annotations.Nullable;

/** Is a form with class-level validators of ecuacion-lib-validation and a field validator. */
@LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
@NotEmptyWhen(propertyPath = "companyName", conditionPropertyPath = "corporate",
    conditionValueBoolean = true)
public class BookingForm {

  private @Nullable LocalDate checkIn;
  private @Nullable LocalDate checkOut;
  private boolean corporate;
  private @Nullable String companyName;
  @NotNull
  @SuppressWarnings("MultipleNullnessAnnotations")
  private @Nullable String guestName;

  /** Constructs a new instance. */
  public BookingForm() {}

  /**
   * Constructs a new instance with the values.
   *
   * @param checkIn checkIn
   * @param checkOut checkOut
   * @param corporate corporate
   * @param companyName companyName
   * @param guestName guestName
   */
  public BookingForm(@Nullable LocalDate checkIn, @Nullable LocalDate checkOut,
      boolean corporate, @Nullable String companyName, @Nullable String guestName) {
    this.checkIn = checkIn;
    this.checkOut = checkOut;
    this.corporate = corporate;
    this.companyName = companyName;
    this.guestName = guestName;
  }

  /** Returns a valid form. */
  static BookingForm valid() {
    return new BookingForm(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 10), true, "ecuacion",
        "John");
  }

  /** Returns a form with check-in after check-out and an empty company name for corporate. */
  static BookingForm invalidCrossField() {
    return new BookingForm(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 8), true, "",
        "John");
  }

  public @Nullable LocalDate getCheckIn() {
    return checkIn;
  }

  public void setCheckIn(@Nullable LocalDate checkIn) {
    this.checkIn = checkIn;
  }

  public @Nullable LocalDate getCheckOut() {
    return checkOut;
  }

  public void setCheckOut(@Nullable LocalDate checkOut) {
    this.checkOut = checkOut;
  }

  public boolean isCorporate() {
    return corporate;
  }

  public void setCorporate(boolean corporate) {
    this.corporate = corporate;
  }

  public @Nullable String getCompanyName() {
    return companyName;
  }

  public void setCompanyName(@Nullable String companyName) {
    this.companyName = companyName;
  }

  public @Nullable String getGuestName() {
    return guestName;
  }

  public void setGuestName(@Nullable String guestName) {
    this.guestName = guestName;
  }
}
