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
package jp.ecuacion.splib.web.form;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Tests the values from the request set to {@link SplibSearchForm}. */
@DisplayName("SplibSearchForm")
class SplibSearchFormTest {

  private static class TestForm extends SplibSearchForm {
    @Override
    protected String getDefaultSortItem() {
      return "name";
    }
  }

  private static class SortableItemsForm extends TestForm {
    @Override
    protected @Nullable Set<String> getSortableItems() {
      return Set.of("name", "acc.name");
    }
  }

  @Nested
  @DisplayName("setSortItem")
  class SetSortItem {

    @Test
    @DisplayName("accepts an item property path")
    void itemPropertyPath() {
      TestForm form = new TestForm();
      form.setSortItem("acc.mailAddress");
      assertThat(form.getSortItem()).isEqualTo("acc.mailAddress");
    }

    @Test
    @DisplayName("replaces a value not in the form of an item property path with the default")
    void invalidForm() {
      for (String value : new String[] {"name desc", "name;drop", "", ".name", "name."}) {
        TestForm form = new TestForm();
        form.setSortItem(value);
        assertThat(form.getSortItem()).as(value).isEqualTo("name");
      }
    }

    @Test
    @DisplayName("replaces null with the default")
    void nullValue() {
      TestForm form = new TestForm();
      form.setSortItem(null);
      assertThat(form.getSortItem()).isEqualTo("name");
    }

    @Test
    @DisplayName("accepts only the sortable items when they are specified")
    void sortableItems() {
      SortableItemsForm form = new SortableItemsForm();
      form.setSortItem("acc.name");
      assertThat(form.getSortItem()).isEqualTo("acc.name");

      form.setSortItem("password");
      assertThat(form.getSortItem()).isEqualTo("name");
    }
  }

  @Nested
  @DisplayName("setRecordsInScreen")
  class SetRecordsInScreen {

    @Test
    @DisplayName("accepts a value within the range")
    void withinRange() {
      TestForm form = new TestForm();
      form.setRecordsInScreen(100);
      assertThat(form.getRecordsInScreen()).isEqualTo(100);
    }

    @Test
    @DisplayName("replaces a value more than the maximum with the maximum")
    void moreThanMaximum() {
      TestForm form = new TestForm();
      form.setRecordsInScreen(1_000_000);
      assertThat(form.getRecordsInScreen())
          .isEqualTo(SplibSearchForm.DEFAULT_MAX_RECORDS_IN_SCREEN);
    }

    @Test
    @DisplayName("ignores a value less than 1")
    void lessThanOne() {
      TestForm form = new TestForm();
      form.setRecordsInScreen(0);
      form.setRecordsInScreen(-1);
      form.setRecordsInScreen(null);
      assertThat(form.getRecordsInScreen()).isEqualTo(5);
    }
  }

  @Nested
  @DisplayName("setPage")
  class SetPage {

    @Test
    @DisplayName("replaces a negative value with 0")
    void negative() {
      TestForm form = new TestForm();
      form.setPage(-1);
      assertThat(form.getPage()).isZero();

      form.setPage(3);
      assertThat(form.getPage()).isEqualTo(3);
    }
  }
}
