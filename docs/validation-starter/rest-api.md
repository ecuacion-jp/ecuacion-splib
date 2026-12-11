# REST APIs

The starter works in the same way for `@Valid @RequestBody` and Spring's method validation.
This page shows how to return the errors from a REST API.

## The request

```java
@LessThanOrEqualTo(propertyPath = "orderDate", baselinePropertyPath = "deliveryDate")
public record OrderRequest(
    @NotEmpty String customerName,
    LocalDate orderDate,
    LocalDate deliveryDate,
    @Valid Address shippingAddress,
    @Valid @NotEmpty List<OrderLine> lines) {
}

public record Address(@NotEmpty String postalCode, @NotEmpty String city) {
}

@NotEmptyWhen(propertyPath = "giftMessage", conditionPropertyPath = "gift",
    conditionValueBoolean = true)
public record OrderLine(@NotEmpty String productCode, @Positive int quantity, boolean gift,
    String giftMessage) {
}
```

```java
@PostMapping("/orders")
public String create(@Valid @RequestBody OrderRequest request) {
  // ...
}
```

An invalid request raises `MethodArgumentNotValidException`, whose `getBindingResult()` has the
errors registered by the starter. (A controller method which also has a constraint on another
parameter raises `HandlerMethodValidationException` instead, in the same way as Spring.)

## Returning the field errors

Spring Boot does not return the errors in the response by default, so write a handler.
The common shape of the response is a list of fields and messages:

```java
@RestControllerAdvice
public class ValidationErrorHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handle(MethodArgumentNotValidException ex) {
    List<FieldErrorItem> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(e -> new FieldErrorItem(e.getField(), e.getDefaultMessage()))
        .toList();
    return ResponseEntity.badRequest().body(new ErrorResponse(errors));
  }

  public record FieldErrorItem(String field, String message) {}

  public record ErrorResponse(List<FieldErrorItem> errors) {}
}
```

Post this order:

```json
{
  "customerName": "",
  "orderDate": "2026-12-20",
  "deliveryDate": "2026-12-18",
  "shippingAddress": { "postalCode": "", "city": "Paris" },
  "lines": [
    { "productCode": "A-1", "quantity": 1, "gift": false },
    { "productCode": "", "quantity": 0, "gift": true, "giftMessage": "" }
  ]
}
```

and you get:

```json
{
  "errors": [
    { "field": "customerName", "message": "must not be empty" },
    { "field": "orderDate", "message": "must be less than or equal to the value of 'Delivery date'" },
    { "field": "shippingAddress.postalCode", "message": "must not be empty" },
    { "field": "lines[1].productCode", "message": "must not be empty" },
    { "field": "lines[1].quantity", "message": "must be greater than 0" },
    { "field": "lines[1].giftMessage", "message": "must not be empty when 'Gift wrapping' is true" }
  ]
}
```

The cross-field errors have the right paths: the error of `@LessThanOrEqualTo` has `orderDate`,
and the error of `@NotEmptyWhen` on `OrderLine` has `lines[1].giftMessage`.
The errors are in the order of the declarations of the fields and the indexes of the lists.

## Returning messages for a list

When the client just shows a list of messages (a simple admin page, the result of an import,
a log), set the following properties
(see [Configuration Properties](properties.md)):

```properties
jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true
jp.ecuacion.splib.core.validation.show-item-name-path=true
```

and return the global errors too:

```java
List<String> messages = ex.getBindingResult().getGlobalErrors().stream()
    .map(ObjectError::getDefaultMessage)
    .toList();
```

```json
"messages": [
  "'Customer name' must not be empty.",
  "'Order date' must be less than or equal to the value of 'Delivery date'.",
  "'Postal code' in 'Shipping address' must not be empty.",
  "'Product code' in element 2 of 'Order lines' must not be empty.",
  "'Quantity' in element 2 of 'Order lines' must be greater than 0. (input: 0)",
  "'Gift message' in element 2 of 'Order lines' must not be empty when 'Gift wrapping' in element 2 of 'Order lines' is true."
]
```

These messages are meant to be read apart from the form, so some of them also show the input
value (`(input: 0)`). For the same reason, the elements of a list are numbered from 1
(`element 2` for `lines[1]`); see [show-item-name-path](properties.md#show-item-name-path) to
show the index instead.

The messages are in the language of the `Accept-Language` header
(see [Messages and Item Names](messages.md#languages)).

## Validating in your service

When you validate an object in your own code and throw `ConstraintViolationException`, the
starter is not involved (no `BindingResult`), and `ConstraintViolation#getMessage()` of the
annotations of ecuacion-lib is the message key, like
`{jp.ecuacion.lib.validation.constraints.LessThanOrEqualTo.message}`.
The messages of ecuacion-lib are built when they are read, not when the object is validated.
Build them with `ExceptionUtil` in the locale of the request:

```java
@ExceptionHandler(ConstraintViolationException.class)
public ResponseEntity<ErrorResponse> handle(ConstraintViolationException ex) {
  List<String> messages =
      ExceptionUtil.getMessageList(ex, LocaleContextHolder.getLocale(), true);
  // ...
}
```

The `true` builds the messages with item names. The errors of the cross-field rules have the
names of the items designated by `propertyPath`, and the messages are in the order of the
declarations of the fields.

!!! note "The status of a ConstraintViolationException"
    Spring Boot answers a `ConstraintViolationException` with `500` by default, and for a reason:
    it's also thrown by JPA when Hibernate validates an entity before saving it, which is a bug on
    the server, not a bad request. To return the checks of a request as `400`, consider throwing
    your own exception from the service.
