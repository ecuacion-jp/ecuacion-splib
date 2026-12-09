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

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import jp.ecuacion.validation.spring.EcuacionLocalValidatorFactoryBean.Entry;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests {@link Entry#COMPARATOR} of {@link EcuacionLocalValidatorFactoryBean}. */
@DisplayName("order of errors whose keys of the declaration order are not created")
class EntryComparatorTest {

  /** Has two fields, each of which violates two constraints. */
  @SuppressWarnings("unused")
  private static final class TwoFields {

    @Positive
    @Max(-1)
    private final int b = 0;

    @Positive
    @Max(-1)
    private final int a = 0;
  }

  @Test
  @DisplayName("sorted by the fields and then by the message templates: those of a field together")
  @SuppressWarnings("unchecked")
  void sortedByFields() {
    List<Entry> entries = new ArrayList<>();
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      for (ConstraintViolation<@NonNull TwoFields> cv : factory.getValidator().validate(new TwoFields())) {
        ConstraintViolation<Object> violation = (ConstraintViolation<Object>) (Object) cv;
        // The keys could not be created (null): the errors are placed last.
        entries.add(new Entry(violation, violation,
            List.of(cv.getPropertyPath().toString()), null));
      }
    }

    for (int seed = 0; seed < 10; seed++) {
      List<Entry> shuffled = new ArrayList<>(entries);
      Collections.shuffle(shuffled, new Random(seed));
      shuffled.sort(Entry.COMPARATOR);

      assertThat(shuffled.stream().map(e -> e.linkedFields().get(0) + " "
          + e.violation().getMessageTemplate()).toList()).containsExactly(
              "a {jakarta.validation.constraints.Max.message}",
              "a {jakarta.validation.constraints.Positive.message}",
              "b {jakarta.validation.constraints.Max.message}",
              "b {jakarta.validation.constraints.Positive.message}");
    }
  }
}
