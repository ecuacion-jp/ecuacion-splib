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
package jp.ecuacion.splib.validation.starter;

/**
 * Is the marker class of {@code ecuacion-validation-spring-boot-starter}.
 *
 * <p>This module only gathers the dependencies, like the starters of Spring Boot,
 *     and intentionally provides no public API.
 *     The validator and its auto-configuration are in ecuacion-splib-core.</p>
 *
 * <p>This class exists solely so that the javadoc and sources jars, which Maven Central
 *     requires, are generated: {@code javadoc} fails with
 *     "No public or protected classes found to document" without any public class,
 *     and a placeholder javadoc jar without the Javadoc HTML is rejected by the validation of
 *     Maven Central (see ADR-0006 of ecuacion-lib, which has the same marker class).</p>
 */
public final class ValidationStarterModule {

  private ValidationStarterModule() {}
}
