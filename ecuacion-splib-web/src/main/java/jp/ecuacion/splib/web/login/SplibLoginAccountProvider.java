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
package jp.ecuacion.splib.web.login;

import org.jspecify.annotations.Nullable;

/**
 * Provides the state of an account to {@link SplibLoginSessionCheck}.
 *
 * <p>Implement it and register it as a bean when
 *     {@code jp.ecuacion.splib.web.login.session-check.enabled} is {@code true}.</p>
 */
@FunctionalInterface
public interface SplibLoginAccountProvider {

  /**
   * Finds the account of {@code loginId} which can still log in, and returns the source of its
   *     stamp.
   *
   * <p>The source of the stamp is the values which log out the sessions of the account when
   *     changed, joined into a string, like the role and the hash of the password. Include the
   *     role, since the roles are kept in the session from the login. Its SHA-256 hash is kept in
   *     the session (the value itself is not), and compared on every request.</p>
   *
   * <p>Whether the account can log in (valid, not deleted, and so on) is decided by the app.
   *     Use the same conditions as the ones of the login. It's called at the login and on every
   *     request of the logged-in users to {@code /account/**} and {@code /public/**}, so it
   *     should be fast. It's called outside of the controllers, so filters of the persistence
   *     provider like the one of the soft delete may not be enabled.</p>
   *
   * @param loginId the login ID, which is returned by {@code Authentication#getName()}
   * @return the source of the stamp, {@code null} if the account is not found or cannot log in
   */
  @Nullable
  String findStampSource(String loginId);
}
