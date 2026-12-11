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
package jp.ecuacion.splib.web.exceptionhandler.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Locale;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.lib.core.item.Item;
import jp.ecuacion.lib.core.item.ItemContainer;
import jp.ecuacion.lib.core.util.PropertyPathUtil;
import jp.ecuacion.lib.core.util.internal.PropertiesFileUtilBundleReader;
import jp.ecuacion.lib.core.violation.BusinessViolation;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.lib.validation.constraints.AnyNotNull;
import jp.ecuacion.lib.validation.constraints.AssertTrueWithPropertyPath;
import jp.ecuacion.lib.validation.constraints.LessThan;
import jp.ecuacion.lib.validation.constraints.enums.TypeConversionFromString;
import jp.ecuacion.splib.core.config.PropertiesFileUtilMessageSource;
import jp.ecuacion.splib.core.record.SplibRecord;
import jp.ecuacion.splib.web.form.SplibGeneralForm;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;

/**
 * Unit tests for {@link ViolationBindingResultMapper#addViolationErrorsToBindingResult}.
 *
 * <p>These tests exercise the core violation-to-BindingResult mapping logic
 * independently of Spring MVC / Servlet infrastructure.</p>
 *
 * <p>The test locale is fixed to {@code Locale.ROOT} so that
 * {@code messages_splib-web-test.properties} (no locale suffix) is resolved.</p>
 */
class ViolationBindingResultMapperTest {

  // message IDs defined in messages_splib-web-test.properties
  private static final String MSG1 = "jp.ecuacion.splib.web.test.violation1";
  private static final String MSG2 = "jp.ecuacion.splib.web.test.violation2";
  private static final String MSG_WITH_ARG = "jp.ecuacion.splib.web.test.violationWithArg";

  @BeforeAll
  static void init() {
    PropertiesFileUtilBundleReader.addToDynamicPostfixList("splib-web-test");
  }

  // =========================================================================
  // Test support classes
  // =========================================================================

  /**
   * Test bean for generating a field-level {@code ConstraintViolation}.
   *
   * <p>Leaving the {@code name} field {@code null} triggers a {@code @NotNull} violation,
   * which produces a {@code ConstraintViolation} with {@code propertyPath = "name"}.</p>
   */
  private static class CvBean {
    @NotNull
    @SuppressWarnings({"UnusedVariable", "MultipleNullnessAnnotations"})
    @Nullable
    String name; // null by default → triggers @NotNull violation
  }

  /**
   * Test bean for generating a {@code ConstraintViolation} with {@code propertyPath = "email"}.
   *
   * <p>{@code TestRecord} only has a {@code name} field; {@code email} does not exist.
   * When the CV produced from this bean is passed to a {@code BindingResult} targeting
   * {@code TestForm}, {@code qualifyForForm} cannot resolve {@code "email"} and
   * auto-fallback to a global error occurs.</p>
   */
  private static class CvBeanEmail {
    @NotNull
    @SuppressWarnings({"UnusedVariable", "MultipleNullnessAnnotations"})
    @Nullable
    String email; // null by default → triggers @NotNull violation
  }

  /**
   * Test record implementing {@code SplibRecord} and {@code ItemContainer}.
   *
   * <p>Holds a {@code name} field so that the item property path {@code "name"}
   * can be resolved as {@code "testRecord.name"} via {@code qualifyForForm}.</p>
   */
  private static class TestRecord extends SplibRecord implements ItemContainer {
    @SuppressWarnings({"unused"})
    @Nullable
    String name;

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  /**
   * Test form subclassing {@code SplibGeneralForm}.
   *
   * <p>Holds a {@code testRecord} field. The path {@code "name"} resolves to
   * {@code "testRecord.name"}, while a path such as {@code "nonExistent"} cannot be
   * resolved in any record and falls back to a global error.</p>
   */
  private static class TestForm extends SplibGeneralForm {
    @SuppressWarnings("unused")
    TestRecord testRecord = new TestRecord();
  }

  /**
   * Test bean for {@code ClassValidator}-based constraint ({@code @AnyNotNull}).
   *
   * <p>Leaving {@code name} as {@code null} triggers an {@code @AnyNotNull} failure.
   * The validator extends {@code ClassValidator}, so {@code isClassValidatorConstraint}
   * returns {@code true} and field paths are resolved from the annotation's
   * {@code propertyPath} attribute rather than from {@code cv.getPropertyPath()}.</p>
   */
  @AnyNotNull(propertyPath = {"name"})
  private static class AnyNotNullBean {
    @SuppressWarnings("unused")
    @Nullable
    String name; // null by default → AnyNotNull fails (no non-null values)
  }

  /**
   * Test bean for ClassValidator with a propertyPath that does NOT exist in {@code TestForm}.
   *
   * <p>{@code TestRecord} only has {@code name}; {@code email} is not present.
   * When validated against a {@code TestForm}-backed {@code BindingResult},
   * the path cannot be resolved and the error should fall back to a global error.</p>
   */
  @AnyNotNull(propertyPath = {"email"})
  private static class AnyNotNullBeanWithEmail {
    @SuppressWarnings("unused")
    @Nullable
    String email; // null by default → AnyNotNull fails (no non-null values)
  }

  /**
   * {@code SplibRecord} carrying a {@code ClassValidator}-based constraint directly on itself
   * (rather than on a further-nested plain bean), analogous to the real
   * {@code @NotEmptyWhen(propertyPath = {"awsAccessKeyId", "awsSecretAccessKey"}, ...)} on
   * {@code CloudServiceEditRecord}.
   */
  @AnyNotNull(propertyPath = {"name"})
  private static class AnyNotNullRecord extends SplibRecord implements ItemContainer {
    @SuppressWarnings({"UnusedVariable", "unused"})
    @Nullable
    String name; // null by default → AnyNotNull fails (no non-null values)

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  /**
   * Test form whose {@code @Valid}-cascaded record field is directly (non-generically) typed,
   * matching how a real {@code CloudServiceEditForm.cloudService} field is declared.
   *
   * <p>Validating this form directly cascades into {@code rec}, whose class-level
   * {@code @AnyNotNull} constraint then fails. The resulting {@code ConstraintViolation}'s
   * {@code propertyPath} ({@code beanPath} in {@code addConstraintViolation}) is already fully
   * qualified as {@code "rec"} - combined with the annotation's {@code propertyPath} attribute
   * ({@code "name"}), the target path is {@code "rec.name"}, already fully qualified - unlike
   * {@link AnyNotNullBean}, which is validated standalone and yields an empty {@code beanPath}.</p>
   */
  private static class TestFormWithDirectClassValidatorRecord extends SplibGeneralForm {
    @SuppressWarnings("UnusedVariable")
    @Valid
    AnyNotNullRecord rec = new AnyNotNullRecord();
  }

  /**
   * {@code SplibRecord} carrying {@code @LessThan} with {@code typeConversionFromString},
   * whose validator designates the property whose value cannot be converted
   * by {@code addPropertyNode(...)}.
   */
  @LessThan(propertyPath = "amount", baselinePropertyPath = "limit",
      typeConversionFromString = TypeConversionFromString.NUMBER)
  private static class LessThanRecord extends SplibRecord implements ItemContainer {
    @SuppressWarnings({"UnusedVariable", "unused"})
    String amount;
    @SuppressWarnings({"UnusedVariable", "unused"})
    String limit;

    LessThanRecord(String amount, String limit) {
      this.amount = amount;
      this.limit = limit;
    }

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  private static class TestFormWithLessThanRecord extends SplibGeneralForm {
    @SuppressWarnings("UnusedVariable")
    @Valid
    LessThanRecord rec;

    TestFormWithLessThanRecord(String amount, String limit) {
      rec = new LessThanRecord(amount, limit);
    }
  }

  /**
   * Test record that holds a single nested {@code @Valid AnyNotNullBean} field.
   *
   * <p>Validating this record cascades into {@code nestedBean}. Because
   * {@code AnyNotNullBean.name} is {@code null}, the {@code @AnyNotNull} class-level
   * constraint fails and produces a {@code ConstraintViolation} with
   * {@code propertyPath = "nestedBean"} (non-empty).</p>
   */
  private static class TestRecordWithNested extends SplibRecord implements ItemContainer {
    @SuppressWarnings("UnusedVariable")
    @Valid
    AnyNotNullBean nestedBean = new AnyNotNullBean();

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  /**
   * Test form whose record contains a nested bean.
   *
   * <p>The path {@code "nestedBean.name"} resolves to {@code "testRecord.nestedBean.name"}
   * via {@code qualifyForForm}, whereas any path that does not correspond to a field in
   * {@code TestRecordWithNested} cannot be resolved and falls back to a global error.</p>
   */
  private static class TestFormWithNested extends SplibGeneralForm {
    @SuppressWarnings("unused")
    TestRecordWithNested testRecord = new TestRecordWithNested();
  }

  /**
   * Test record that holds a {@code List} of nested {@code @Valid AnyNotNullBean} elements.
   *
   * <p>Validating this record cascades into each list element. Because
   * {@code AnyNotNullBean.name} is {@code null}, the class-level constraint on
   * {@code nestedList[0]} fails with {@code propertyPath = "nestedList[0]"}.</p>
   */
  private static class TestRecordWithNestedList extends SplibRecord implements ItemContainer {
    @SuppressWarnings("unused")
    @Nullable
    List<@Valid @Nullable AnyNotNullBean> nestedList = List.of(new AnyNotNullBean());

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  /**
   * Test form whose record contains a list of nested beans.
   *
   * <p>The path {@code "nestedList[0].name"} resolves to
   * {@code "testRecord.nestedList[0].name"} via {@code qualifyForForm}.</p>
   */
  private static class TestFormWithNestedList extends SplibGeneralForm {
    @SuppressWarnings("unused")
    TestRecordWithNestedList testRecord = new TestRecordWithNestedList();
  }

  /**
   * Plain (non-ClassValidator) nested bean, analogous to {@code Acc} nested under
   * {@code AccGeneralRecord} in a real application.
   *
   * <p>Leaving {@code mailAddress} {@code null} triggers a plain {@code @NotNull} failure.</p>
   */
  private static class NestedPlainBean {
    @NotNull
    @SuppressWarnings({"UnusedVariable", "MultipleNullnessAnnotations"})
    @Nullable
    String mailAddress; // null by default → triggers @NotNull violation
  }

  /**
   * Test record holding a {@code @Valid}-cascaded plain nested bean.
   */
  private static class TestRecordWithValidNested extends SplibRecord implements ItemContainer {
    @SuppressWarnings("UnusedVariable")
    @Valid
    NestedPlainBean acc = new NestedPlainBean();

    @Override
    public Item @NonNull [] customizedItems() {
      return new Item[] {};
    }
  }

  /**
   * Generic base form, mirroring the real {@code SplibEditRecForm<R extends SplibRecord>}.
   *
   * <p>Declaring {@code rec} with a generic type parameter (rather than a concrete record
   *     type directly) matters: due to type erasure, {@code rec}'s <em>declared</em> type as
   *     seen via reflection on the {@code Field} object is the erased bound ({@code
   *     SplibRecord}), not the concrete runtime subtype. A path-resolution approach that walks
   *     declared field types from {@code form.getClass()} (like {@link PropertyPathUtil#getClass})
   *     cannot see past {@code rec} into record-specific fields such as {@code acc}; only
   *     walking the actual runtime object graph (like {@link PropertyPathUtil#getValue}) can.</p>
   */
  private abstract static class GenericRecForm<R extends SplibRecord> extends SplibGeneralForm {
    @SuppressWarnings("UnusedVariable")
    @Valid
    @Nullable
    R rec;
  }

  /**
   * Test form whose record field is itself {@code @Valid}-cascaded, matching how a real
   * {@code SplibEditRecForm.rec} field is annotated - including the generic declaration
   * (see {@link GenericRecForm}).
   *
   * <p>Validating this form directly (as {@code SplibControllerPrepareHelper#validateForm}
   * and {@code SplibGeneralForm#validate} always do in production) cascades through
   * {@code rec} and then {@code acc}, so the resulting {@code ConstraintViolation}'s
   * {@code propertyPath} arrives already fully qualified as {@code "rec.acc.mailAddress"} -
   * unlike {@link CvBean}, which is validated standalone and yields a record-relative path.</p>
   */
  private static class TestFormWithValidNested extends GenericRecForm<TestRecordWithValidNested> {
    TestFormWithValidNested() {
      rec = new TestRecordWithValidNested();
    }
  }

  /**
   * Class-level constraint annotation that always fails validation.
   *
   * <p>Applying this annotation to a bean and validating it produces a
   * {@code ConstraintViolation} whose {@code propertyPath} is the empty string
   * ({@code ""}).</p>
   */
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.TYPE)
  @Constraint(validatedBy = AlwaysFailClassLevelValidator.class)
  @interface AlwaysFailClassLevel {
    String message() default "jp.ecuacion.splib.web.test.violation1";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
  }

  /** Validator for {@link AlwaysFailClassLevel}; always returns {@code false}. */
  public static class AlwaysFailClassLevelValidator
      implements ConstraintValidator<AlwaysFailClassLevel, Object> {
    @Override
    public boolean isValid(@Nullable Object value, @Nullable ConstraintValidatorContext context) {
      return false;
    }
  }

  /**
   * Test bean annotated with {@link AlwaysFailClassLevel}.
   *
   * <p>Validating this bean produces a {@code ConstraintViolation}
   * with {@code propertyPath = ""}.</p>
   */
  @AlwaysFailClassLevel
  private static class ClassLevelBean {
  }

  /** Same as {@link AlwaysFailClassLevel}, with a message key of ValidationMessages. */
  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.TYPE)
  @Constraint(validatedBy = AlwaysFailClassLevelWithKeyValidator.class)
  @interface AlwaysFailClassLevelWithKey {
    String message() default "{jp.ecuacion.splib.web.test.ClassLevelWithKey.message}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
  }

  /** Validator for {@link AlwaysFailClassLevelWithKey}; always returns {@code false}. */
  public static class AlwaysFailClassLevelWithKeyValidator
      implements ConstraintValidator<AlwaysFailClassLevelWithKey, Object> {
    @Override
    public boolean isValid(@Nullable Object value, @Nullable ConstraintValidatorContext context) {
      return false;
    }
  }

  /** Test bean annotated with {@link AlwaysFailClassLevelWithKey}. */
  @AlwaysFailClassLevelWithKey
  private static class ClassLevelWithKeyBean {
  }

  // =========================================================================
  // Setup
  // =========================================================================

  /**
   * Creates a simple {@code BindingResult} backed by a plain {@code Object}.
   *
   * <p>Using a plain {@code Object} as the target bypasses the form-qualify logic
   * in {@code qualifyItemPropertyPaths}, so item property paths are used as-is.</p>
   */
  private BindingResult newBindingResult() {
    return new BeanPropertyBindingResult(new Object(), "testBean");
  }

  private ViolationException violationOf(BusinessViolation... bvs) {
    Violations violations = new Violations();
    for (BusinessViolation bv : bvs) {
      violations.add(bv);
    }
    return new ViolationException(violations);
  }

  // =========================================================================
  // atItem=false, atTop=false → configuration error
  // =========================================================================

  @Test
  void bothFalse_throwsRuntimeException() {
    ViolationException ex = violationOf(new BusinessViolation(MSG1));
    BindingResult br = newBindingResult();

    assertThatThrownBy(() -> ViolationBindingResultMapper
        .addViolationErrorsToBindingResult(ex, br, false, false, Locale.ROOT))
        .isInstanceOf(RuntimeException.class).hasMessageContaining("shown-at-each-item")
        .hasMessageContaining("add-field-error-messages-to-global-errors");
  }

  // =========================================================================
  // BusinessViolation: no itemPropertyPath
  // =========================================================================

  @Nested
  class BusinessViolation_NoPath {

    @Test
    void atTop_only__global1_field0() {
      // No itemPropertyPath → forced fallback to at-top
      ViolationException ex = violationOf(new BusinessViolation(MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrorCount()).isEqualTo(0);
    }

    @Test
    void atItem_only__global1_field0() {
      // No itemPropertyPath → cannot attach to a field, falls back to at-top
      ViolationException ex = violationOf(new BusinessViolation(MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      // Even with atItem=true, an empty path falls back to top
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrorCount()).isEqualTo(0);
    }

    @Test
    void atBoth__global1_field0_noSummary() {
      // atEachItemAdded=false, so no summary row is added → global=1
      ViolationException ex = violationOf(new BusinessViolation(MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrorCount()).isEqualTo(0);
    }
  }

  // =========================================================================
  // BusinessViolation: with itemPropertyPath (single path)
  // =========================================================================

  @Nested
  class BusinessViolation_WithPath {

    @Test
    void atTop_only__global1_field1_noSummary() {
      // atTop=true, atItem=false → field error IS registered (for is-invalid styling),
      // but atEachItemAdded=false so the summary is not added.
      ViolationException ex = violationOf(new BusinessViolation(new String[] {"name"}, MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
    }

    @Test
    void atItem_only__field1_global1_withSummary() {
      // atItem=true, atTop=false → field error + summary
      // The summary is added whenever at least one field error exists,
      // regardless of the atTop setting.
      ViolationException ex = violationOf(new BusinessViolation(new String[] {"name"}, MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atBoth__field1_global2_includingSummary() {
      // atItem=true, atTop=true → field error + at-top error + summary
      // globalErrorCount = at-top(1) + summary(1) = 2
      ViolationException ex = violationOf(new BusinessViolation(new String[] {"name"}, MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, true,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(2);
    }

    /**
     * The field error is shown by resolving it with the {@code MessageSource}
     * ({@code #fields.errors(...)} in Thymeleaf). It must result in the already formatted
     * message, not the raw message of the message ID without arguments ("{0}" left as is).
     */
    @Test
    void atItem_messageWithArgs__resolvedWithArgsByMessageSource() {
      ViolationException ex = violationOf(
          new BusinessViolation(new String[] {"name"}, MSG_WITH_ARG, "argument"));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(new PropertiesFileUtilMessageSource().getMessage(br.getFieldErrors().get(0),
          Locale.ROOT)).isEqualTo("Test violation with argument");
    }
  }

  // =========================================================================
  // BusinessViolation: SplibGeneralForm target + auto-fallback
  //
  // When the BindingResult targets a SplibGeneralForm, each BV itemPropertyPath
  // is checked against the form's records.
  // - If found, the error is stored under the qualified path ("testRecord.name").
  // - If not found, the error automatically falls back to a global error
  // to prevent it from being silently lost.
  // =========================================================================

  @Nested
  class BusinessViolation_SplibFormTarget {

    private BindingResult brWithTestForm() {
      return new BeanPropertyBindingResult(new TestForm(), "testForm");
    }

    @Test
    void atItem_pathExists__qualifiedFieldError_withSummary() {
      // path="name" resolves to "testRecord.name"
      // → field error stored under the qualified path + summary
      ViolationException ex = violationOf(new BusinessViolation(new String[] {"name"}, MSG1));
      BindingResult br = brWithTestForm();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atItem_pathNotFound__globalFallback() {
      // path="nonExistent" cannot be resolved in any record of the form
      // → auto-fallback: registered as a global error (prevents silent loss)
      ViolationException ex =
          violationOf(new BusinessViolation(new String[] {"nonExistent"}, MSG1));
      BindingResult br = brWithTestForm();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }
  }

  // =========================================================================
  // BusinessViolation: multiple itemPropertyPaths
  // =========================================================================

  @Nested
  class BusinessViolation_MultiPath {

    @Test
    void atItem_only__field2_global1_withSummary() {
      // Two paths → two field errors + one summary
      ViolationException ex =
          violationOf(new BusinessViolation(new String[] {"name", "email"}, MSG1));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(2);
      assertThat(br.getFieldErrors().stream().map(e -> e.getField()).toList())
          .containsExactlyInAnyOrder("name", "email");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }
  }

  // =========================================================================
  // Multiple BusinessViolations
  // =========================================================================

  @Nested
  class MultipleBusinessViolations {

    @Test
    void atTop_only__global2_field0() {
      ViolationException ex = violationOf(new BusinessViolation(MSG1), new BusinessViolation(MSG2));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(2);
      assertThat(br.getFieldErrorCount()).isEqualTo(0);
    }

    @Test
    void atItem_only__mixed_paths__global2_field1() {
      // One violation has no path (top fallback), the other has a path (field error)
      ViolationException ex = violationOf(new BusinessViolation(MSG1),
          new BusinessViolation(new String[] {"name"}, MSG2));
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      // MSG1: no path → top fallback → global(1)
      // MSG2: has path → field(1)
      // A field error exists, so the summary is added → global(+1)
      assertThat(br.getGlobalErrorCount()).isEqualTo(2); // top fallback(1) + summary(1)
      assertThat(br.getFieldErrorCount()).isEqualTo(1);
    }
  }

  // =========================================================================
  // ConstraintViolation: field-level (propertyPath = "name")
  //
  // Verifies the basic field-level CV behavior.
  // No special MessageParameters are set (default values apply).
  // =========================================================================

  @Nested
  class ConstraintViolation_FieldLevel {

    private ViolationException cvOf() {
      return new ViolationException(new Violations().validate(new CvBean()));
    }

    @Test
    void atItem_only__field1_global1_withSummary() {
      // @NotNull violation (name=null) → propertyPath="name" → field error + summary
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(cvOf(), br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atTop_only__global1_field1_noSummary() {
      // atTop=true, atItem=false → field error IS registered (for is-invalid styling),
      // but atEachItemAdded=false so the summary is not added.
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(cvOf(), br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
    }

    @Test
    void atBoth__field1_global2_includingSummary() {
      // atItem=true, atTop=true → field error + global error + summary
      // globalErrorCount = at-top(1) + summary(1) = 2
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(cvOf(), br, true, true,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(2);
    }
  }

  // =========================================================================
  // ConstraintViolation: class-level (propertyPath = "")
  //
  // "Class-level CV" covers two different patterns:
  //
  // - Pattern B (tested here): a constraint whose validator does NOT implement
  //   ClassValidator, annotated directly on a class/record, producing a CV with
  //   propertyPath="". It's not linked to any item, so no property paths are resolved
  //   and it falls back to a global error. The message is built by ExceptionUtil
  //   (without item names) like the other violations, so the locale is applied.
  // - Pattern A: a constraint whose validator DOES implement ClassValidator
  //   (e.g. @AnyNotNull), even when placed at the class/root level (empty
  //   beanPath). This does NOT short-circuit - annotationPaths is guaranteed
  //   non-empty by MultiplePropertyPathsValidator.initialize(), so it always
  //   reaches addViolation() with a real, nameable target property. See
  //   ConstraintViolation_ClassValidatorBased.splibFormTarget_pathNotFound__globalMessageIncludesItemName
  //   for this pattern.
  // =========================================================================

  @Nested
  class ConstraintViolation_ClassLevel {

    private ViolationException classLevelCvOf() {
      return new ViolationException(new Violations().validate(new ClassLevelBean()));
    }

    @Test
    void atItem_only__globalFallback_becauseNoField() {
      // propertyPath="" → no field to attach → needsMsgAtTop forced to true
      // → registered as a global error even though atTop=false
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(classLevelCvOf(), br, true,
          false, Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }

    @Test
    void atBoth__globalOnly_noSummary() {
      // propertyPath="" → atEachItemAdded=false → no summary
      // global: at-top(1) only
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(classLevelCvOf(), br, true,
          true, Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }

    @Test
    void atTop_only__usesConstraintMessage() {
      // AlwaysFailClassLevel's message() attribute is a plain string rather than a "{...}"
      // bundle-key reference, so it's shown as it is.
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(classLevelCvOf(), br, false,
          true, Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrors().get(0).getDefaultMessage())
          .isEqualTo("jp.ecuacion.splib.web.test.violation1");
    }

    @Test
    void atTop_only__messageIsBuiltForLocale() {
      // The message is built by ExceptionUtil for the given locale,
      // not the one interpolated by Hibernate Validator for the default locale.
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(
          new ViolationException(new Violations().validate(new ClassLevelWithKeyBean())), br,
          false, true, Locale.JAPANESE);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrors().get(0).getDefaultMessage()).isEqualTo("フォームが不正です。");
    }
  }

  // =========================================================================
  // ConstraintViolation: SplibGeneralForm target + auto-fallback
  //
  // When the BindingResult targets a SplibGeneralForm, the CV propertyPath is
  // checked against the form's records. If the path cannot be resolved,
  // the error automatically falls back to a global error (prevents silent loss).
  // This is the CV counterpart of BusinessViolation_SplibFormTarget.atItem_pathNotFound.
  // =========================================================================

  @Nested
  class ConstraintViolation_SplibFormTarget {

    private BindingResult brWithTestForm() {
      return new BeanPropertyBindingResult(new TestForm(), "testForm");
    }

    @Test
    void atItem_pathFound__qualifiedFieldError_withSummary() {
      // @NotNull violation (name=null) → propertyPath="name"
      // TestRecord has "name" → qualifyForForm(testForm, "name") = "testRecord.name"
      // → field error stored under the qualified path + summary
      ViolationException ex = new ViolationException(new Violations().validate(new CvBean()));
      BindingResult br = brWithTestForm();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atItem_pathNotFound__globalFallback() {
      // Validate CvBeanEmail ("email") → propertyPath="email"
      // TestRecord only has "name"; "email" does not exist
      // → qualifyForForm(testForm, "email") = null → auto-fallback: global error
      ViolationException ex = new ViolationException(new Violations().validate(new CvBeanEmail()));
      BindingResult br = brWithTestForm();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }

    @Test
    void atTop_pathNotFound__globalMessageIncludesItemName() {
      // Same violation as atItem_pathNotFound__globalFallback, but verifies the actual
      // message TEXT, not just error counts. This reproduces the real bug report shape:
      // a ConstraintViolation validated against an object that isn't part of the current
      // form at all (e.g. ecuacion-util-excel-table validating an Excel-row bean) still
      // has a real, nameable property ("email") - it just has no matching form field.
      // Since there's no field to visually pair the message with, the top message must
      // include the item name to be understandable on its own; withItemName must not be
      // tied to whether a form field happened to be found.
      ViolationException ex = new ViolationException(new Violations().validate(new CvBeanEmail()));
      BindingResult br = brWithTestForm();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrors().get(0).getDefaultMessage()).contains("email");
    }
  }

  // =========================================================================
  // ConstraintViolation: SplibGeneralForm target, propertyPath already fully qualified
  //
  // Reproduces the real production shape: the whole form is validated directly
  // (matching SplibControllerPrepareHelper#validateForm / SplibGeneralForm#validate),
  // so a plain constraint failing deep inside a @Valid-cascaded nested bean produces a
  // ConstraintViolation whose propertyPath is already fully qualified from the form root
  // (e.g. "rec.acc.mailAddress"). This must be used as-is (verifyFormPath), not re-resolved
  // as a record-relative path via qualifyForForm (which would fail to find a "rec" field on
  // the record class itself and silently drop the error - the bug this test guards against).
  // =========================================================================

  @Nested
  class ConstraintViolation_SplibFormTarget_FullyQualifiedPath {

    @Test
    void atItem__fieldErrorOnFullyQualifiedPath_withSummary() {
      TestFormWithValidNested form = new TestFormWithValidNested();
      ViolationException ex = new ViolationException(new Violations().validate(form));
      BindingResult br = new BeanPropertyBindingResult(form, "testFormWithValidNested");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("rec.acc.mailAddress");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atTop_only__globalMessageIncludesItemName() {
      // atItem=false, atTop=true: field error is still registered (for is-invalid styling),
      // and since propertyPaths is non-empty, the top message is built withItemName=true -
      // covering the "message lacks item name" half of the original bug report.
      TestFormWithValidNested form = new TestFormWithValidNested();
      ViolationException ex = new ViolationException(new Violations().validate(form));
      BindingResult br = new BeanPropertyBindingResult(form, "testFormWithValidNested");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("rec.acc.mailAddress");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }
  }

  // =========================================================================
  // ConstraintViolation: ClassValidator-based, SplibGeneralForm target,
  // beanPath already fully qualified
  //
  // Reproduces the real production shape for a ClassValidator (e.g. @NotEmptyWhen) declared
  // directly on a @Valid-cascaded, directly (non-generically) typed record field - matching
  // CloudServiceEditForm.cloudService / CloudServiceEditRecord's @NotEmptyWhen. The whole form
  // is validated directly, so beanPath (cv.getPropertyPath()) is already fully qualified from
  // the form root (e.g. "rec"), and beanPath + "." + annotationPath (e.g. "rec.name") must be
  // used as-is (resolveFormPath), not re-resolved as record-relative via qualifyForForm alone.
  // =========================================================================

  @Nested
  class ConstraintViolation_ClassValidatorBased_SplibFormTarget_FullyQualifiedBeanPath {

    @Test
    void atItem__unconvertibleValue__fieldErrorOnlyOnThatProperty() {
      // baselinePropertyPath "limit" cannot be converted:
      // the error is on "rec.limit", not on "rec.amount" (the annotation's propertyPath)
      TestFormWithLessThanRecord form = new TestFormWithLessThanRecord("500", "abc");
      ViolationException ex = new ViolationException(new Violations().validate(form));
      BindingResult br = new BeanPropertyBindingResult(form, "testFormWithLessThanRecord");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("rec.limit");
      assertThat(br.getFieldErrors().get(0).getDefaultMessage()).contains("must be a number");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atItem__comparisonViolation__fieldErrorOnAnnotationPropertyPath() {
      TestFormWithLessThanRecord form = new TestFormWithLessThanRecord("500", "100");
      ViolationException ex = new ViolationException(new Violations().validate(form));
      BindingResult br = new BeanPropertyBindingResult(form, "testFormWithLessThanRecord");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("rec.amount");
    }

    @Test
    void atItem__fieldErrorOnFullyQualifiedPath_withSummary() {
      TestFormWithDirectClassValidatorRecord form = new TestFormWithDirectClassValidatorRecord();
      ViolationException ex = new ViolationException(new Violations().validate(form));
      BindingResult br =
          new BeanPropertyBindingResult(form, "testFormWithDirectClassValidatorRecord");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("rec.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }
  }

  // =========================================================================
  // ConstraintViolation: ClassValidator-based (@AnyNotNull)
  //
  // Constraints whose validator extends ClassValidator have
  // isClassValidatorConstraint=true. Field paths are resolved from the
  // annotation's propertyPath attribute rather than from cv.getPropertyPath().
  // - Plain Object target: annotation paths are used as-is.
  // - SplibGeneralForm target: paths are qualified through qualifyItemPropertyPaths.
  //
  // This differs from @NotNull (a standard ConstraintValidator), where the
  // validator itself carries the field name in cv.getPropertyPath().
  // =========================================================================

  @Nested
  class ConstraintViolation_ClassValidatorBased {

    private ViolationException anyNotNullCvOf() {
      return new ViolationException(new Violations().validate(new AnyNotNullBean()));
    }

    @Test
    void plainTarget_atItem_only__fieldAtAnnotationPath_withSummary() {
      // @AnyNotNull(propertyPath={"name"}) → isClassValidatorConstraint=true
      // beanPath="", annotationPaths=["name"]
      // target=Object → qualifyItemPropertyPaths returns ["name"] unchanged
      // atItem=true → field error at "name" + summary
      BindingResult br = newBindingResult(); // target=Object

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(anyNotNullCvOf(), br, true,
          false, Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void splibFormTarget_atItem_only__qualifiesPath_withSummary() {
      // @AnyNotNull(propertyPath={"name"}) → isClassValidatorConstraint=true
      // beanPath="", annotationPaths=["name"]
      // target=TestForm → qualifyForForm → "testRecord.name"
      // atItem=true → field error at "testRecord.name" + summary
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(anyNotNullCvOf(), br, true,
          false, Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void splibFormTarget_pathNotFound__globalFallback() {
      // @AnyNotNull(propertyPath={"email"}) → isClassValidatorConstraint=true
      // beanPath="", annotationPaths=["email"]
      // target=TestForm → qualifyForForm("email") = null (TestRecord has no "email" field)
      // → anyPathNotFound=true → needsMsgAtTop forced true → global error (no silent loss)
      ViolationException ex =
          new ViolationException(new Violations().validate(new AnyNotNullBeanWithEmail()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }

    @Test
    void splibFormTarget_pathNotFound__globalMessageIncludesItemName() {
      // Pattern A of "class-level CV": AnyNotNullBeanWithEmail is validated standalone, so
      // beanPath (cv.getPropertyPath()) is empty - the constraint fires at the class/root
      // level, exactly like ClassLevelBean in ConstraintViolation_ClassLevel. Unlike that
      // pattern-B case, this DOES reach addViolation() (annotationPaths=["email"] is
      // guaranteed non-empty), and even though "email" doesn't resolve to a TestForm field,
      // the annotation still names a real target property - so the top message must include
      // its item name, same as the plain-CV case above.
      ViolationException ex =
          new ViolationException(new Violations().validate(new AnyNotNullBeanWithEmail()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
      assertThat(br.getGlobalErrors().get(0).getDefaultMessage()).contains("email");
    }
  }

  // =========================================================================
  // Mixed CV and BV
  //
  // Verifies that when both CV and BV exist in the same ViolationException,
  // each loop processes them independently but the atEachItemErrorAdded flag
  // and the summary are aggregated correctly.
  // =========================================================================

  @Nested
  class MixedCvAndBv {

    /**
     * Builds a {@code ViolationException} holding both a CV and a BV.
     *
     * <p>CV has {@code propertyPath = "name"}; BV has {@code itemPropertyPath = "email"}.</p>
     */
    private ViolationException mixedEx() {
      Violations violations = new Violations().validate(new CvBean()) // CV: "name"
          .add(new BusinessViolation(new String[] {"email"}, MSG1)); // BV: "email"
      return new ViolationException(violations);
    }

    @Test
    void atItem_only__field2_global1_withSummary() {
      // CV("name") + BV("email") → both registered as field errors + summary
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(mixedEx(), br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(2);
      assertThat(br.getFieldErrors().stream().map(e -> e.getField()).toList())
          .containsExactlyInAnyOrder("name", "email");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void atBoth__field2_global3_includingSummary() {
      // CV("name") + BV("email") processed with atBoth
      // field: CV(1) + BV(1) = 2
      // global: CV at-top(1) + BV at-top(1) + summary(1) = 3
      // Even though both CV and BV contribute to atEachItemErrorAdded,
      // the summary is added only once.
      BindingResult br = newBindingResult();

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(mixedEx(), br, true, true,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(2);
      assertThat(br.getFieldErrors().stream().map(e -> e.getField()).toList())
          .containsExactlyInAnyOrder("name", "email");
      assertThat(br.getGlobalErrorCount()).isEqualTo(3);
    }
  }

  // =========================================================================
  // BusinessViolation: itemPropertyPath is already fully form-qualified
  //
  // Callers that already know the record field name (SplibGeneralForm#validateNotEmpty,
  // SplibValidationHelper) qualify their BusinessViolation's itemPropertyPath up front
  // (e.g. "testRecord.name") rather than leaving it record-relative ("name"). addBusinessViolation
  // must accept that shape directly via resolveFormPath (try as-is first), the same way plain
  // ConstraintViolations are resolved - not go straight to qualifyForForm's record-relative-only
  // resolution, which would fail to find "testRecord.name" as a property of TestRecord itself
  // and incorrectly fall back to a global error.
  // =========================================================================

  @Nested
  class BusinessViolation_AlreadyQualifiedPath {

    @Test
    void atItem__fieldErrorOnAlreadyQualifiedPath_withSummary() {
      ViolationException ex =
          violationOf(new BusinessViolation(new String[] {"testRecord.name"}, MSG1));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }
  }

  // =========================================================================
  // ConstraintViolation: nested @Valid bean with ClassValidator-based constraint
  //
  // When a class-level ClassValidator constraint fires on a nested @Valid bean,
  // cv.getPropertyPath() is non-empty (e.g., "nestedBean" or "nestedList[0]").
  // This is the else-branch of the beanPath.isEmpty() check.
  //
  // Before the fix, the else branch skipped qualifyForForm entirely:
  // - record field prefix was never prepended (wrong path registered)
  // - anyPathNotFound was never set (top fallback never fired)
  // → result: FieldError registered at a path that no th:errors can bind,
  // but the summary "messagesLinkedToItemsExist" was still shown.
  //
  // After the fix, the else branch also calls qualifyForForm(form, beanPath+"."+path):
  // - path found → qualified path ("testRecord.nestedBean.name") used for FieldError
  // - path not found → anyPathNotFound=true → top fallback fires (no silent loss)
  // =========================================================================

  @Nested
  class ConstraintViolation_NestedClassValidatorBased {

    @Test
    void nestedBean_splibFormTarget_pathFound__qualifiedFieldError_withSummary() {
      // TestRecordWithNested has @Valid AnyNotNullBean nestedBean (name=null → always fails)
      // validate(TestRecordWithNested) → CV: propertyPath="nestedBean", annotationPaths=["name"]
      // beanPath="nestedBean" (non-empty → else branch)
      // qualifyForForm(TestFormWithNested, "nestedBean.name") → "testRecord.nestedBean.name"
      ViolationException ex =
          new ViolationException(new Violations().validate(new TestRecordWithNested()));
      BindingResult br =
          new BeanPropertyBindingResult(new TestFormWithNested(), "testFormWithNested");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.nestedBean.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }

    @Test
    void nestedBean_splibFormTarget_pathNotFound__globalFallback() {
      // CV: propertyPath="nestedBean", annotationPaths=["name"] (from TestRecordWithNested)
      // Target: TestForm (record=TestRecord, which has only "name", no "nestedBean" field)
      // qualifyForForm(TestForm, "nestedBean.name") → null (TestRecord has no nestedBean)
      // → anyPathNotFound=true → needsMsgAtTop forced true → global error (top fallback)
      ViolationException ex =
          new ViolationException(new Violations().validate(new TestRecordWithNested()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(0);
      assertThat(br.getGlobalErrorCount()).isEqualTo(1);
    }

    @Test
    void nestedList_splibFormTarget_pathFound__qualifiedFieldError_withSummary() {
      // TestRecordWithNestedList has @Valid List<AnyNotNullBean> nestedList
      // nestedList[0].name=null → CV: propertyPath="nestedList[0]", annotationPaths=["name"]
      // beanPath="nestedList[0]" (non-empty → else branch)
      // qualifyForForm(TestFormWithNestedList, "nestedList[0].name")
      // → "testRecord.nestedList[0].name"
      // This is the exact scenario from the bug report.
      ViolationException ex =
          new ViolationException(new Violations().validate(new TestRecordWithNestedList()));
      BindingResult br =
          new BeanPropertyBindingResult(new TestFormWithNestedList(), "testFormWithNestedList");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.nestedList[0].name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }
  }

  // =========================================================================
  // ConstraintViolation errors are registered in the same way as
  // the validator of ecuacion-splib-core (ViolationErrors).
  // =========================================================================

  /**
   * Test bean for {@code @AssertTrueWithPropertyPath}, which is not a {@code ClassValidator}
   * but designates the items by its {@code propertyPath} attribute.
   *
   * <p>Must be public: Hibernate Validator requires public access to discover method-level
   * constraints on getter methods.</p>
   */
  public static class AssertTrueWithPropertyPathBean {
    @SuppressWarnings("unused")
    @Nullable
    String name;

    @AssertTrueWithPropertyPath(propertyPath = {"name"})
    public boolean isNameValid() {
      return false;
    }
  }

  @Nested
  class ConstraintViolation_SameAsStarter {

    @Test
    void fieldError_hasErrorCodes_andViolation() {
      ViolationException ex = new ViolationException(new Violations().validate(new CvBean()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      FieldError error = br.getFieldErrors().get(0);
      assertThat(error.getField()).isEqualTo("testRecord.name");
      assertThat(error.getCodes()).contains("NotNull.testForm.testRecord.name", "NotNull");
      assertThat(error.unwrap(ConstraintViolation.class)).isNotNull();
    }

    @Test
    void globalError_hasViolation() {
      ViolationException ex = new ViolationException(new Violations().validate(new CvBean()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, false, true,
          Locale.ROOT);

      ObjectError error = br.getGlobalErrors().get(0);
      assertThat(error.getCodes()).contains("NotNull");
      assertThat(error.unwrap(ConstraintViolation.class)).isNotNull();
    }

    @Test
    void assertTrueWithPropertyPath__fieldErrorOnAnnotationPropertyPath() {
      // Linked to "name" by the propertyPath attribute, not to the getter ("nameValid").
      ViolationException ex =
          new ViolationException(new Violations().validate(new AssertTrueWithPropertyPathBean()));
      BindingResult br = new BeanPropertyBindingResult(new TestForm(), "testForm");

      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, false,
          Locale.ROOT);

      assertThat(br.getFieldErrorCount()).isEqualTo(1);
      assertThat(br.getFieldErrors().get(0).getField()).isEqualTo("testRecord.name");
      assertThat(br.getGlobalErrorCount()).isEqualTo(1); // summary only
    }
  }

  // =========================================================================
  // showItemNamePath (jp.ecuacion.splib.core.validation.show-item-name-path)
  // =========================================================================

  @Nested
  class ShowItemNamePath {

    private BindingResult addErrors(boolean showItemNamePath) {
      // CV: propertyPath="nestedList[0]", annotationPaths=["name"]
      ViolationException ex =
          new ViolationException(new Violations().validate(new TestRecordWithNestedList()));
      BindingResult br =
          new BeanPropertyBindingResult(new TestFormWithNestedList(), "testFormWithNestedList");
      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, true,
          showItemNamePath, Locale.ROOT);
      return br;
    }

    @Test
    void appliedOnlyToGlobalErrors() {
      BindingResult without = addErrors(false);
      BindingResult with = addErrors(true);

      // The field error is shown next to the item, so the path is not added.
      assertThat(with.getFieldErrors().get(0).getDefaultMessage())
          .isEqualTo(without.getFieldErrors().get(0).getDefaultMessage());
      assertThat(with.getGlobalErrors().get(0).getDefaultMessage())
          .isNotEqualTo(without.getGlobalErrors().get(0).getDefaultMessage());
    }

    @Test
    void violationsMessageParametersNotChanged() {
      ViolationException ex =
          new ViolationException(new Violations().validate(new TestRecordWithNestedList()));
      BindingResult br =
          new BeanPropertyBindingResult(new TestFormWithNestedList(), "testFormWithNestedList");
      ViolationBindingResultMapper.addViolationErrorsToBindingResult(ex, br, true, true, true,
          Locale.ROOT);

      assertThat(ex.getViolations().messageParameters().showsItemNamePath()).isFalse();
    }
  }
}
