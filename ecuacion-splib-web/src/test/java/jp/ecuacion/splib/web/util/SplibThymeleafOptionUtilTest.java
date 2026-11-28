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

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link SplibThymeleafOptionUtil}.
 */
class SplibThymeleafOptionUtilTest {

  private final SplibThymeleafOptionUtil util = new SplibThymeleafOptionUtil();

  @Test
  void keyWithValue() {
    assertThat(util.hasKey("a=b,c=d", "c")).isTrue();
    assertThat(util.getValue("a=b,c=d", "c")).isEqualTo("d");
  }

  /**
   * Regression test: an option without "=" must not take over the value of the previous option.
   */
  @Test
  void keyWithoutValueDoesNotTakeOverPreviousValue() {
    String options = "a=b,required";

    assertThat(util.hasKey(options, "required")).isTrue();
    assertThat(util.getValue(options, "required")).isNull();
    assertThat(util.getValues(options, "required")).containsExactly((String) null);
    assertThat(util.getValue(options, "a")).isEqualTo("b");
  }

  @Test
  void keyWithoutValueAtTheBeginning() {
    String options = "required,a=b";

    assertThat(util.hasKey(options, "required")).isTrue();
    assertThat(util.getValue(options, "required")).isNull();
    assertThat(util.getValue(options, "a")).isEqualTo("b");
  }

  /**
   * Regression test: an option without "=" is trimmed in the same way as one with "=".
   */
  @Test
  void keyWithoutValueIsTrimmed() {
    String options = "a=b, required ,c = d";

    assertThat(util.hasKey(options, "required")).isTrue();
    assertThat(util.getValue(options, "required")).isNull();
    assertThat(util.getValue(options, "c")).isEqualTo("d");
  }

  @Test
  void valuesOfDuplicatedKey() {
    String options = "classappend=c1,required,classappend=c2";

    assertThat(util.getValues(options, "classappend")).containsExactly("c1", "c2");
    assertThat(util.getValuesInSpaceSeparetedFormat(options, "classappend")).isEqualTo("c1 c2");
  }
}
