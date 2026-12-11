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

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.jspecify.annotations.Nullable;

/**
 * Is a class-level constraint which is not a validator of ecuacion-lib,
 *     so that its violation is not linked to any item.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = AlwaysInvalid.Validator.class)
public @interface AlwaysInvalid {

  /** Returns the message. */
  String message() default "always invalid";

  /** Returns the groups. */
  Class<?>[] groups() default {};

  /** Returns the payload. */
  Class<? extends Payload>[] payload() default {};

  /** Is the validator of {@link AlwaysInvalid}. */
  class Validator implements ConstraintValidator<AlwaysInvalid, Object> {

    /*
     * The parameters are @Nullable to override the unannotated method
     * without Eclipse null analysis errors.
     */
    @Override
    public boolean isValid(@Nullable Object value, @Nullable ConstraintValidatorContext context) {
      return false;
    }
  }
}
