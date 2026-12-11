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
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import jp.ecuacion.lib.validation.constraints.LessThan;
import org.jspecify.annotations.Nullable;

/**
 * Is a form to test {@link ErrorOrder#DECLARATION}, with a superclass, a child bean,
 *     a list and a map of child beans, a class-level constraint and one not linked to any item.
 */
@LessThan(propertyPath = "start", baselinePropertyPath = "end")
@AlwaysInvalid
@SuppressWarnings({"unused", "MultipleNullnessAnnotations"})
public class ErrorOrderForm extends ErrorOrderBaseForm {

  @NotNull
  private @Nullable String name;

  @Valid
  private final Address address = new Address();

  private final Integer start = 5;

  private final Integer end = 1;

  @Valid
  private final List<Room> rooms = List.of(new Room(), new Room());

  @Valid
  private final Map<String, Room> roomMap = Map.of("b", new Room(), "a", new Room());

  @NotNull
  private @Nullable String note;

  /** Constructs a new instance. */
  public ErrorOrderForm() {}

  /**
   * Is a property without a field, which comes after the fields.
   *
   * @return {@code null}
   */
  @NotNull
  public @Nullable String getComputed() {
    return null;
  }

  /** Is a child bean. Its fields are declared in the reverse order of the alphabet. */
  public static class Address {

    @NotNull
    private @Nullable String zipCode;

    @NotNull
    private @Nullable String city;

    /** Constructs a new instance. */
    public Address() {}
  }

  /** Is an element of the list and the map. */
  public static class Room {

    @NotNull
    private @Nullable String type;

    @NotNull
    private @Nullable Integer adults;

    /** Constructs a new instance. */
    public Room() {}
  }
}
