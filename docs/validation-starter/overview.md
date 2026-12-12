# Overview

`ecuacion-validation-spring-boot-starter` makes the validators and messages of
[ecuacion-lib-validation](https://ecuacion-jp.github.io/ecuacion-lib/) work with Spring's `@Valid`,
just by adding it to your dependencies. Controllers and templates stay as usual:
`@Valid`, `BindingResult` and `th:errors`.

It can be used in any Spring Boot application, without the other ecuacion-splib modules.
It includes the [Core Starter](../core-starter/overview.md), which makes ecuacion-lib read the
configuration of Spring Boot.

## What it solves

With Spring Boot's standard validator:

- A rule between items, like "check-in date < check-out date" or "company name is required when
  it's a corporate booking", needs a class-level `ConstraintValidator` of your own, which attaches
  the error to an item with `addPropertyNode(...)`.
- The messages have no item names, like `must not be empty`. It's fine next to the item, but not
  when the messages are shown together at the top of the page.

With the starter:

- Cross-field rules are written with the annotations of ecuacion-lib-validation
  (`@LessThan`, `@NotEmptyWhen` and so on), and their errors are registered to the items
  designated by `propertyPath`, so they are shown by `th:errors` of each item.
- The messages are built by ecuacion-lib with item names, in the locale of the request.
  Messages of 37 languages are bundled.

## Installation

Add the dependency to your `pom.xml`.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-validation-spring-boot-starter</artifactId>
    <!-- Put the latest release version, or omit it when you import ecuacion-splib-parent as a BOM -->
    <version>(version)</version>
</dependency>
```

`spring-boot-starter-validation`, `ecuacion-lib-validation` (with `ecuacion-lib-core`) and
`ecuacion-core-spring-boot-starter` come with it, so nothing else is needed.
The features described in this reference are the public API of the starter. It also brings
`ecuacion-splib-core`, where the validator is implemented, whose other classes are pre-release
and may change.

The auto-configuration replaces Spring Boot's default validator (`defaultValidator`) with
`EcuacionLocalValidatorFactoryBean`. It's registered in the same way as Spring Boot's (the same
bean name, `ValidationConfigurationCustomizer`s and message interpolator), so it's used by
`@Valid` and Spring's method validation as usual. Since it's a `LocalValidatorFactoryBean`,
you can also inject it as `jakarta.validation.Validator` or Spring's `Validator`, and your own
`ConstraintValidator`s can have Spring beans injected, as with Spring Boot's standard validator.

!!! note "When your application defines its own Validator bean"
    Nothing is replaced when your application defines its own `jakarta.validation.Validator` bean
    (like a `LocalValidatorFactoryBean`). Remove the definition, or define it with
    `EcuacionLocalValidatorFactoryBean`.

## Example

A booking form with two cross-field rules:

```java
@LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
@NotEmptyWhen(propertyPath = "companyName", conditionPropertyPath = "corporate",
    conditionValueBoolean = true)
public class BookingForm {

  @NotEmpty
  private String guestName;

  @DateTimeFormat(iso = ISO.DATE)
  private LocalDate checkIn;

  @DateTimeFormat(iso = ISO.DATE)
  private LocalDate checkOut;

  private boolean corporate;

  private String companyName;

  // getters and setters
}
```

The item names go to the `messages.properties` that Spring Boot already reads
(see [Messages and Item Names](messages.md)).

```properties
bookingForm.guestName=Guest name
bookingForm.checkIn=Check-in date
bookingForm.checkOut=Check-out date
bookingForm.corporate=Corporate booking
bookingForm.companyName=Company name
```

The controller and the template are as usual:

```java
@PostMapping("/booking")
public String book(@Valid @ModelAttribute BookingForm form, BindingResult result) {
  if (result.hasErrors()) {
    return "booking";
  }
  return "booked";
}
```

```html
<input type="date" th:field="*{checkIn}">
<div class="error" th:errors="*{checkIn}"></div>
```

Submit an empty guest name, check-in 2026-12-20, check-out 2026-12-18, and "corporate booking"
checked with an empty company name, and the errors are shown next to the items:

| Item | Message |
| --- | --- |
| Guest name | must not be empty |
| Check-in date | must be less than the value of 'Check-out date' |
| Company name | must not be empty when 'Corporate booking' is true |

The error of `@LessThan`, declared on the class, is registered to `checkIn`, designated by its
`propertyPath`. The messages next to the items don't have the name of the item itself,
but the other items (the baseline and the condition) are shown by their names.

To show all the messages at the top of the page with item names, see
[Configuration Properties](properties.md).

## Next steps

- [How Errors Are Registered](binding-result.md): field errors, global errors, the order and
  the error codes.
- [Messages and Item Names](messages.md): where to write item names, languages and
  user-friendly messages.
- [Configuration Properties](properties.md): the three properties of the starter.
- [REST APIs](rest-api.md): `@RequestBody`, method validation and validation in services.
- The annotations themselves: [Custom Validators](https://ecuacion-jp.github.io/ecuacion-lib/validator/overview/)
  in the ecuacion-lib reference.

## Samples

- Thymeleaf form: [ecuacion-validation-spring-boot-starter-booking](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-booking)
- REST API: [ecuacion-validation-spring-boot-starter-order-rest](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-order-rest)
