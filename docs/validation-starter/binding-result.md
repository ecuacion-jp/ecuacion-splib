# How Errors Are Registered

This page describes how the starter registers the violations of Jakarta Validation to
`BindingResult` (Spring's `Errors`). The same applies to `@Valid @ModelAttribute`,
`@Valid @RequestBody` and the `@Valid` parameters in Spring's method validation.

## Field errors and global errors

| Violation | Registered as | Message |
| --- | --- | --- |
| Linked to items | A field error of each item | Without the name of the item itself (`must not be empty`) |
| Not linked to any item | A global error | With item names (`'Check-in date' must be ...`) |

A violation is linked to items as follows:

- A constraint on a field (like `@NotEmpty` on `guestName`) is linked to the field, as with
  Spring's standard validator. A field of a nested bean or of a list element is linked
  with its path, like `address.zipCode` or `rooms[0].type`.
- A class-level validator of ecuacion-lib-validation (like `@LessThan` or `@NotEmptyWhen`) is
  linked to the items designated by its `propertyPath`, not to the class it's declared on.
  When `propertyPath` designates several items, a field error is registered to each of them.

A message of a field error is shown next to the item, so it does not have the name of the item
itself. The other items in it (like the baseline of `@LessThan` or the condition of
`@NotEmptyWhen`) are shown by their names. A message of a global error is shown apart from the
items, so it has the item names.

To show the messages of the field errors also at the top of the page, set
`jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true`
(see [Configuration Properties](properties.md)).

In Thymeleaf, the field errors are shown by `th:errors`, and the global errors by
`#fields.globalErrors()`:

```html
<form th:action="@{/booking}" th:object="${bookingForm}" method="post">
  <ul th:if="${#fields.hasGlobalErrors()}">
    <li th:each="err : ${#fields.globalErrors()}" th:text="${err}"></li>
  </ul>
  <input type="date" th:field="*{checkIn}">
  <div class="error" th:errors="*{checkIn}"></div>
  <!-- ... -->
</form>
```

## Order of the errors

The errors are registered in the order of the declarations of the fields they are linked to.
Nested beans, lists and maps are followed in the order of their declarations and indexes
(like `address.zipCode` and then `rooms[0].type`). Errors not linked to any field come last.
So `getFieldErrors()`, `getGlobalErrors()` and `#fields.globalErrors()` always return the errors
in the same order as the items on the page.

With Spring's standard validator, the order is not decided: Hibernate Validator returns the
violations in a `Set`, and the order may change with the input values or the locale.
To use that order, set `jp.ecuacion.splib.core.validation.error-order=none`.

## Fields that failed to be bound

As with Spring's standard validator, no error is registered for a field whose value failed to be
bound (like `abc` for an `Integer` field), since the binding error is already registered.

## Error codes

The errors have the same error codes as Spring's standard validator. For example, a field error
of `@LessThan` on `checkIn` of `bookingForm` has:

```text
LessThan.bookingForm.checkIn
LessThan.checkIn
LessThan.java.time.LocalDate
LessThan
```

So, as usual, a message defined for one of the codes in the `MessageSource`
(`messages.properties`) is used in place of the message of ecuacion-lib:

```properties
LessThan.bookingForm.checkIn=Check-in date must be before the check-out date.
```

The messages of ecuacion-lib are already formatted, so they are not formatted again by
`MessageFormat`, even with `spring.messages.always-use-message-format=true`.
(Single quotes in them, like `'Check-out date'`, are kept.)

## The original ConstraintViolation

As with Spring's standard validator, the original `ConstraintViolation` can be obtained from an
error:

```java
ConstraintViolation<?> violation = error.unwrap(ConstraintViolation.class);
```

## Method validation

The same applies to the parameters validated by `@Valid` in Spring's method validation (like a
controller method which also has a constraint on another parameter, which raises
`HandlerMethodValidationException`). The value of the parameter is treated as the root bean,
so the item names and paths are the same as with `@Valid @ModelAttribute`.
A violation which cannot be treated so is registered in the same way as Spring's standard
validator.
