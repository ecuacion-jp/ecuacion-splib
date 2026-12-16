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
package jp.ecuacion.splib.rest.exceptionhandler;

import jakarta.validation.ConstraintViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import jp.ecuacion.lib.core.exception.ViolationException;
import jp.ecuacion.lib.core.logging.DetailLogger;
import jp.ecuacion.lib.core.util.ConstraintViolationUtil;
import jp.ecuacion.lib.core.util.ExceptionUtil;
import jp.ecuacion.lib.core.util.ItemUtil;
import jp.ecuacion.lib.core.util.LogUtil;
import jp.ecuacion.lib.core.util.PropertiesFileUtil;
import jp.ecuacion.lib.core.violation.BusinessViolation;
import jp.ecuacion.lib.core.violation.Violations;
import jp.ecuacion.lib.core.violation.Violations.MessageParameters;
import jp.ecuacion.splib.core.exceptionhandler.SplibExceptionHandlerAction;
import jp.ecuacion.splib.core.exceptionhandler.SplibRestExceptionHandlerAction;
import jp.ecuacion.splib.core.validation.internal.ValidationSettings;
import jp.ecuacion.splib.core.validation.internal.ViolationErrors;
import jp.ecuacion.splib.rest.dto.ViolationsResponse;
import jp.ecuacion.splib.rest.dto.ViolationsResponse.FieldErrorItem;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Handles the three kinds of exceptions a splib-rest endpoint can raise, each with a
 * deliberately different treatment because each has a different <em>audience</em>.
 *
 * <ul>
 *   <li>{@link ViolationException} — for a business/validation failure whose message is meant
 *       to reach an actual human end user, e.g. a local/desktop app that calls this API on a
 *       user's behalf and displays the failure to them. Handled by
 *       {@link #handleViolationException}: the message(s) are localized to the locale resolved
 *       by the app's {@code LocaleResolver} ({@link LocaleContextHolder}), every violation
 *       {@code exception} carries is included (not just the first), and
 *       the status is always {@code 400 Bad Request} — no variety of statuses is needed because
 *       nothing on the calling side is expected to branch on it, only display the text.
 *       The violations of Jakarta Validation in controllers
 *       ({@code MethodArgumentNotValidException} for {@code @Valid} and
 *       {@code HandlerMethodValidationException} for constraints on parameters) are handled
 *       in the same way, with the messages of ecuacion
 *       ({@link #handleMethodArgumentNotValid}, {@link #handleHandlerMethodValidationException}).
 *       The body is a {@link ViolationsResponse}, whose {@code errors} have the paths of the
 *       items, and whose {@code messages} have the messages with item names.
 *       A {@code ConstraintViolationException} (like a violation of {@code @Validated} in a
 *       service, or of an entity validated by JPA) is not handled here, as in Spring: it may
 *       come from data the server built, so it's treated as an unanticipated exception.
 *       To return a violation in a service as a {@code 400 Bad Request}, throw
 *       {@link ViolationException} (like
 *       {@code new Violations().addAll(validator.validate(request)).throwIfAny()}).</li>
 *   <li>{@link org.springframework.web.server.ResponseStatusException} (and anything else
 *       {@link ResponseEntityExceptionHandler}'s built-in handling deals with) — for a failure
 *       whose message is meant for the developer/system on the other end of the API call (e.g.
 *       a server calling this API programmatically), not a human end user. Handled by
 *       {@link #handleExceptionInternal}: the message is used as-is, not localized, and the
 *       throwing code picks whichever status (any {@code 4xx}/{@code 5xx}) fits — callers are
 *       expected to branch on it.</li>
 *   <li>Anything else — a genuinely unanticipated exception (a bug, not a reported failure).
 *       Handled by {@link #handleThrowable}: logged as a system error, optionally alerted on via
 *       {@link #actionOnThrowable}, and answered with a generic {@code 500} — there is no
 *       meaningful message to return either a human or a developer in this case.</li>
 * </ul>
 *
 * <p>This advice applies only to {@link RestController} beans, and is ordered by
 *     {@link #ORDER} ahead of advices without an explicit order. Both are needed so that it
 *     can coexist with {@code ecuacion-splib-web} in one application: the app's
 *     {@code SplibWebExceptionHandler} subclass is an unscoped, unordered
 *     {@code @ControllerAdvice} that also handles {@link ViolationException} and
 *     {@link Throwable}, and Spring MVC uses the first advice (in order) that has a matching
 *     handler. Without the scope, a page controller's exception could be answered as JSON;
 *     without the order, a REST endpoint's exception could be answered as an HTML error page.
 *     (This mirrors {@code SplibControllerAdvice}, which likewise skips {@link RestController}
 *     requests.)</p>
 *
 * <p>As a consequence, an exception not raised from a {@link RestController} — e.g. a
 *     {@code 404} for a URL no controller maps — is not handled here, but by whatever else
 *     handles it (Spring Boot's {@code /error} handling when nothing else does).</p>
 */
@RestControllerAdvice(annotations = RestController.class)
@Order(SplibRestExceptionHandler.ORDER)
public class SplibRestExceptionHandler extends ResponseEntityExceptionHandler
    implements EnvironmentAware {

  /**
   * The {@link Order} value of this advice: ahead of advices without an explicit order
   *     ({@link Ordered#LOWEST_PRECEDENCE}), with room left for an app's own advice to be
   *     placed ahead of this one.
   */
  public static final int ORDER = Ordered.LOWEST_PRECEDENCE - 100;

  /** The message of a value which failed to be bound, used instead of Spring's message. */
  private static final String MSG_ID_BINDING_FAILURE =
      "jp.ecuacion.splib.core.validation.message.bindingFailure";

  private final DetailLogger dtlLogger = new DetailLogger(this);

  @Nullable
  private final SplibRestExceptionHandlerAction actionOnThrowable;

  private ValidationSettings validationSettings = ValidationSettings.defaults();

  /**
   * Constructs a new instance.
   *
   * <p>{@code restAction} takes priority when both are registered. When only
   *     {@code fallbackAction} ({@link SplibExceptionHandlerAction}) is registered — the common
   *     case for an app that hasn't defined REST-specific behavior — it's used as-is, per
   *     {@link SplibRestExceptionHandlerAction}'s Javadoc.</p>
   *
   * @param restAction REST-specific action, may be {@code null}
   * @param fallbackAction shared action used when {@code restAction} is absent, may be
   *     {@code null}
   */
  public SplibRestExceptionHandler(@Nullable SplibRestExceptionHandlerAction restAction,
      @Nullable SplibExceptionHandlerAction fallbackAction) {
    this.actionOnThrowable =
        restAction != null ? restAction : fallbackAction == null ? null : fallbackAction::execute;
  }

  /**
   * Reads the settings of the validation
   *     ({@code jp.ecuacion.splib.core.validation.*}), which are also applied to the responses
   *     of validation errors.
   *
   * @param environment environment
   */
  @Override
  public void setEnvironment(Environment environment) {
    this.validationSettings = ValidationSettings.of(environment);
  }

  /**
   * Handles {@link ViolationException} — see the class Javadoc for why this gets different
   * treatment (localized, all violations included, fixed status) from
   * {@link org.springframework.web.server.ResponseStatusException}.
   *
   * <p>Logged at {@code WARN}, like any other {@code 4xx}: a violation reports bad input, not a
   * server-side fault, so it gets neither the {@code "=== system error occurred ==="} marker nor
   * a stack trace (see {@link #handleExceptionInternal}) nor {@link #actionOnThrowable}.</p>
   *
   * @param exception the violation exception
   * @param request request (not used; the locale comes from {@link LocaleContextHolder} so
   *     that an app's {@code LocaleResolver} is honored. Kept for signature compatibility)
   * @return {@code 400 Bad Request} with every violation's message, localized
   *     (see {@link ViolationsResponse} for how they are put into {@code errors} and
   *     {@code messages})
   */
  @ExceptionHandler(ViolationException.class)
  public ResponseEntity<@NonNull ViolationsResponse> handleViolationException(
      ViolationException exception, WebRequest request) {

    ViolationsResponse body = toResponse(exception.getViolations());
    warn(body);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
  }

  /**
   * Handles {@link MethodArgumentNotValidException} ({@code @Valid} on a parameter like
   *     {@code @RequestBody}), returning the errors registered by the validator of
   *     ecuacion-splib-core as a {@link ViolationsResponse}.
   *
   * @return {@code 400 Bad Request} with the field errors in {@code errors}
   *     and the global errors in {@code messages}
   */
  @Override
  protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status,
      WebRequest request) {

    List<@NonNull String> messages = new ArrayList<>();
    List<@NonNull FieldErrorItem> errors = new ArrayList<>();
    addErrors(ex.getBindingResult(), "", messages, errors);
    ViolationsResponse body = new ViolationsResponse(messages, errors);
    warn(body);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(body);
  }

  /**
   * Handles {@link HandlerMethodValidationException} (constraints on the parameters of
   *     a controller method, like {@code @RequestParam @Min(1) int page}), returning
   *     the messages of ecuacion as a {@link ViolationsResponse}.
   *
   * <p>The violation of a parameter is linked to the name of the parameter. A parameter
   *     validated by {@code @Valid} has the errors registered by the validator of ecuacion,
   *     as in {@link #handleMethodArgumentNotValid}.</p>
   *
   * @return {@code 400 Bad Request} with the errors linked to the parameters in
   *     {@code errors} and the other messages in {@code messages}
   */
  @Override
  protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
      HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status,
      WebRequest request) {

    Locale locale = LocaleContextHolder.getLocale();
    MessageParameters params = Violations.newMessageParameters();
    MessageParameters globalParams =
        ViolationErrors.forGlobalErrors(params, validationSettings.showItemNamePath());
    List<@NonNull String> messages = new ArrayList<>();
    List<@NonNull FieldErrorItem> errors = new ArrayList<>();

    for (ParameterValidationResult result : ex.getParameterValidationResults()) {
      String parameterName = Objects.requireNonNullElse(
          result.getMethodParameter().getParameterName(), "arg" + result.getMethodParameter()
              .getParameterIndex());
      String prefix = parameterName + containerElementPath(result);

      if (result instanceof ParameterErrors parameterErrors) {
        addErrors(parameterErrors, prefix + ".", messages, errors);
        continue;
      }

      for (MessageSourceResolvable error : result.getResolvableErrors()) {
        ConstraintViolation<?> violation = unwrapOrNull(result, error);
        if (violation == null) {
          errors.add(new FieldErrorItem(prefix, Objects.toString(error.getDefaultMessage())));
          continue;
        }

        errors.add(new FieldErrorItem(prefix,
            ViolationErrors.getMessage(violation, locale, false, params)));
        if (ViolationErrors.isRegisteredAsGlobalError(true,
            validationSettings.addFieldErrorMessagesToGlobalErrors())) {
          messages.add(ViolationErrors.getMessage(violation, locale, true, globalParams));
        }
      }
    }

    for (MessageSourceResolvable error : ex.getCrossParameterValidationResults()) {
      messages.add(Objects.toString(error.getDefaultMessage()));
    }

    ViolationsResponse body = new ViolationsResponse(messages, errors);
    warn(body);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(body);
  }

  /**
   * Builds a {@link ViolationsResponse} from {@code violations}, in the same way as
   *     the validator of ecuacion-splib-core registers errors to
   *     {@code BindingResult}.
   *
   * <p>A violation is put into {@code errors} for each item it is linked to, with the message
   *     without item names. It is also put into {@code messages}, with item names, when it is
   *     not linked to any item or
   *     {@code jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors} is
   *     {@code true}. The order of {@code violations} is kept.</p>
   */
  private ViolationsResponse toResponse(Violations violations) {
    Locale locale = LocaleContextHolder.getLocale();
    MessageParameters params = violations.messageParameters();
    MessageParameters globalParams =
        ViolationErrors.forGlobalErrors(params, validationSettings.showItemNamePath());
    boolean addFieldErrorMessagesToGlobalErrors =
        validationSettings.addFieldErrorMessagesToGlobalErrors();
    List<@NonNull String> messages = new ArrayList<>();
    List<@NonNull FieldErrorItem> errors = new ArrayList<>();

    for (ConstraintViolation<?> violation : violations.getConstraintViolations()) {
      String[] fields =
          ItemUtil.getItemPropertyPaths(ConstraintViolationUtil.toBeanViolation(violation));
      if (fields.length > 0) {
        String message = ViolationErrors.getMessage(violation, locale, false, params);
        for (String field : fields) {
          errors.add(new FieldErrorItem(field, message));
        }
      }
      if (ViolationErrors.isRegisteredAsGlobalError(fields.length > 0,
          addFieldErrorMessagesToGlobalErrors)) {
        messages.add(ViolationErrors.getMessage(violation, locale, true, globalParams));
      }
    }

    for (BusinessViolation violation : violations.getBusinessViolations()) {
      String[] fields = violation.getItemPropertyPaths();
      if (fields.length > 0) {
        String message = ExceptionUtil.getMessageList(
            new Violations().messageParameters(params).add(violation), locale, false).get(0);
        for (String field : fields) {
          errors.add(new FieldErrorItem(field, message));
        }
      }
      if (ViolationErrors.isRegisteredAsGlobalError(fields.length > 0,
          addFieldErrorMessagesToGlobalErrors)) {
        messages.add(ExceptionUtil.getMessageList(
            new Violations().messageParameters(globalParams).add(violation), locale, true)
            .get(0));
      }
    }

    return new ViolationsResponse(messages, errors);
  }

  /**
   * Adds the field errors of {@code bindingResult} to {@code errors} (with {@code prefix}
   *     prepended to the paths) and its global errors to {@code messages}.
   *
   * <p>The message of a value which failed to be bound (like {@code "abc"} for a
   *     {@code LocalDate}) is replaced with a generic one, since Spring's message tells the Java
   *     types and the conversion internals to the client. The original message is logged.</p>
   */
  private void addErrors(Errors bindingResult, String prefix,
      List<@NonNull String> messages, List<@NonNull FieldErrorItem> errors) {
    for (FieldError error : bindingResult.getFieldErrors()) {
      String message;
      if (error.isBindingFailure()) {
        dtlLogger.warn("Failed to bind " + prefix + error.getField() + ": "
            + error.getDefaultMessage());
        message = PropertiesFileUtil.getMessage(LocaleContextHolder.getLocale(),
            MSG_ID_BINDING_FAILURE);

      } else {
        message = Objects.toString(error.getDefaultMessage());
      }

      errors.add(new FieldErrorItem(prefix + error.getField(), message));
    }
    for (ObjectError error : bindingResult.getGlobalErrors()) {
      messages.add(Objects.toString(error.getDefaultMessage()));
    }
  }

  /**
   * Returns the path of the element of a container (like {@code [0]} of a {@code List}),
   *     or an empty string when the parameter is not an element of a container.
   */
  private static String containerElementPath(ParameterValidationResult result) {
    if (result.getContainerIndex() != null) {
      return "[" + result.getContainerIndex() + "]";
    }
    if (result.getContainerKey() != null) {
      return "[" + result.getContainerKey() + "]";
    }
    return "";
  }

  private static @Nullable ConstraintViolation<?> unwrapOrNull(ParameterValidationResult result,
      MessageSourceResolvable error) {
    try {
      return result.unwrap(error, ConstraintViolation.class);
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }

  private void warn(ViolationsResponse body) {
    var logs = new ArrayList<>(body.messages());
    body.errors().forEach(error -> logs.add(error.field() + ": " + error.message()));
    dtlLogger.warn(String.join(" / ", logs));
  }

  /**
   * Logs every exception {@link ResponseEntityExceptionHandler}'s built-in handling deals with
   * (this includes {@link org.springframework.web.server.ResponseStatusException} and
   * {@link org.springframework.web.ErrorResponseException}, plus e.g.
   * {@code HttpMessageNotReadableException} — anything
   * reaching {@code handleException(Exception, WebRequest)}) before producing the response.
   *
   * <p>Without this override, none of those exceptions were logged anywhere: they're handled by
   * the superclass's own {@code @ExceptionHandler} method — which is {@code final}, so an
   * application (or this class) cannot add its own competing handler for the same types — and
   * that bypasses {@link #handleThrowable}, the only place in this class that logs (and fires
   * {@link #actionOnThrowable}). A {@code ResponseStatusException(INTERNAL_SERVER_ERROR, "...")}
   * thrown deliberately by application code to report a config/environment problem (e.g. a
   * script file that doesn't exist) would reach the client's response body just fine, but never
   * appear in the server's own logs.</p>
   *
   * <p>{@link #actionOnThrowable} (e.g. sending an error mail) is deliberately NOT fired here —
   * only {@link #handleThrowable} does that, for exceptions the application never anticipated at
   * all. Every exception handled here was, by definition, already turned into a well-formed
   * HTTP response by the throwing code (or by Spring itself for a request-shape problem like a
   * missing parameter) — routine enough that alerting on every one would be noise, not signal.</p>
   *
   * <p>For the same reason, this logs the message only — never via {@code DetailLogger}'s
   * {@code error(Throwable)}/{@code warn(Throwable)} overloads, which stamp a
   * {@code "=== system error occurred ==="} marker and a full stack trace onto the log.
   * A non-4xx status here is not necessarily an actual system fault either — e.g. a
   * {@code ResponseStatusException(INTERNAL_SERVER_ERROR, "scriptFilePath '...' not found")} is
   * an anticipated, cleanly-handled report of an operator's config mistake, and mislabeling it
   * as a "system error" would send operators chasing a code bug that isn't there. That marker
   * stays reserved for {@link #handleThrowable}, where it's actually true.</p>
   */
  @Override
  protected @Nullable ResponseEntity<Object> handleExceptionInternal(Exception ex,
      @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {

    dtlLogger.info("SplibRestExceptionHandler#handleExceptionInternal called. "
        + "statusCode = " + statusCode);

    if (statusCode.is4xxClientError()) {
      dtlLogger.warn(ex.getMessage());
    } else {
      dtlLogger.error(ex.getMessage());
    }

    return super.handleExceptionInternal(ex, body, headers, statusCode, request);
  }

  /**
   * Handles Throwable.
   * 
   * @param exception exception 
   * @return ErrorResponse
   */
  @ExceptionHandler(Throwable.class)
  public ErrorResponse handleThrowable(Throwable exception) {

    dtlLogger.info("SplibRestExceptionHandler#handleThrowable called.");
    LogUtil.logSystemError(dtlLogger, exception);

    // app dependent procedures, like sending mail.
    if (actionOnThrowable != null) {
      Objects.requireNonNull(actionOnThrowable).execute(exception);
    }

    return ErrorResponse.create(exception, HttpStatusCode.valueOf(500), "Internal Server Error...");
  }
}
