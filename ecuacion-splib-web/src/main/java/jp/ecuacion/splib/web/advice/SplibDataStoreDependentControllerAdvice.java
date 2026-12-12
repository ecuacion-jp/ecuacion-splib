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
package jp.ecuacion.splib.web.advice;

import java.util.Objects;
import jp.ecuacion.splib.core.record.SplibRecord;
import jp.ecuacion.splib.web.service.SplibDataStoreDependentControllerAdviceService;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Provides the function that puts logged-in accounts info to {@code Model}. 
 * Additionally, login-related procedure is done here.
 * 
 * <p>You can use the function by creating a class extends this.
 *     If the app you're creating doesn't have login feature, you don't need this.</p>
 * 
 * <p>If you store the account info to a database and use JPA to access the database, 
 *     Use {@code jp.ecuacion.splib.web.jpa.advice.SplibJpaAccountControllerAdvice}
 *     in {@code ecuacion-splib-web-jpa}.</p>
 */
public abstract class SplibDataStoreDependentControllerAdvice {

  @SuppressWarnings("null")
  SplibDataStoreDependentControllerAdviceService service;

  @Autowired
  private void setService(SplibDataStoreDependentControllerAdviceService service) {
    this.service = service;
  }

  /**
   * Sets account info into a {@code Model}.
   *
   * <p>A user with an authority starting with {@code ROLE_ADMIN} is treated as an admin
   *     ({@link #executeForAdmin(UserDetails)}), and the others as general users. So name every
   *     admin role so that it starts with {@code ADMIN}: an admin role named otherwise is treated
   *     as a general user's, and the admin's data restrictions (like the AdminScope filter) are
   *     not applied to it.</p>
   * 
   * @param model model
   * @param loginUser UserDetails
   */
  @ModelAttribute
  protected void setAccountInfo(Model model,
      @Nullable @AuthenticationPrincipal UserDetails loginUser) {

    executeForAll();

    // Return if not logged in. If a systemAdmin role exists, process as systemAdmin.
    if (loginUser == null) {
      return;
    }

    boolean isAdmin =
        loginUser.getAuthorities().stream().anyMatch(auth -> auth.getAuthority() != null
            && Objects.requireNonNull(auth.getAuthority()).startsWith("ROLE_ADMIN"));

    SplibRecord loginAcc =
        isAdmin ? service.getAccAdmin(loginUser) : service.getAccGeneral(loginUser);

    if (isAdmin) {
      executeForAdmin(loginUser);

    } else {
      executeForAccountBelongingToGroup(loginAcc);
    }

    model.addAttribute("loginAcc", loginAcc);
  }

  /**
   * Additional procedure for both general accounts and admin accounts
   * can be define by overriding the method.
   */
  protected void executeForAll() {

  }

  /**
   * Additional procedure for accounts belonging to group can be define by overriding the method.
   */
  protected void executeForAccountBelongingToGroup(SplibRecord acc) {

  }

  /**
   * Additional procedure for admin accounts can be define by overriding the method.
   *
   * @param loginUser UserDetails of the logged-in admin account
   */
  protected void executeForAdmin(UserDetails loginUser) {

  }
}
