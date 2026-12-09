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

import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests {@link DeclarationOrderKey}. */
@DisplayName("DeclarationOrderKey")
class DeclarationOrderKeyTest {

  private static DeclarationOrderKey key(String propertyPath) {
    return Objects.requireNonNull(
        DeclarationOrderKey.ofOrNull(new ErrorOrderForm(), propertyPath));
  }

  @Test
  @DisplayName("a path which cannot be followed: a key is created, after the fields")
  void pathNotFollowed() {
    assertThat(key("unknown.x[0].y")).isGreaterThan(key("note"));
    assertThat(key("rooms[5].type")).isGreaterThan(key("rooms[1].adults"));
    assertThat(key("address.unknown")).isGreaterThan(key("address.city"))
        .isLessThan(key("start"));
  }

  @Test
  @DisplayName("an index too large for int: treated as a key of a map, not an exception")
  void largeIndex() {
    assertThat(key("rooms[99999999999].type")).isGreaterThan(key("rooms[1].adults"));
  }

  @Test
  @DisplayName("an empty path and a path of only an index: keys are created")
  void unusualPaths() {
    assertThat(DeclarationOrderKey.ofOrNull(new ErrorOrderForm(), "")).isNotNull();
    assertThat(DeclarationOrderKey.ofOrNull(new ErrorOrderForm(), "[0]")).isNotNull();
  }
}
