# ecuacion-validation-spring-boot-starter

## What is it?

`ecuacion-validation-spring-boot-starter` makes the validators and messages of
`ecuacion-lib-validation` work with Spring's `@Valid`, just by adding it to your dependencies.

It does not depend on the other `ecuacion-splib` modules, so it can be used
in any `Spring Boot` application.

**What it provides:**

- Replaces Spring Boot's default validator (`defaultValidator`) with
  `EcuacionLocalValidatorFactoryBean`, which registers violations to `BindingResult` as follows.
  - The messages are built by `ecuacion-lib` (`ExceptionUtil`): message keys of
    `ecuacion-lib-validation`, item names and the locale of the request are resolved.
  - A violation of a class-level validator (like `@LessThan`) is registered as a field error
    on the items designated by its `propertyPath`, so it's shown by `th:errors` of each item.
  - A field error has the message without item names, since it is shown next to the item.
    A violation not linked to any item is registered as a global error with item names.
- It works with `@Valid @ModelAttribute`, `@Valid @RequestBody` (`MethodArgumentNotValidException`)
  and Spring's method validation (`HandlerMethodValidationException`).

Nothing is replaced when your application defines its own `jakarta.validation.Validator` bean.

### Example

```java
@LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
@NotEmptyWhen(propertyPath = "companyName", conditionPropertyPath = "corporate",
    conditionValueBoolean = true)
public class BookingForm { ... }
```

```properties
# item_names.properties
bookingForm.checkIn=Check-in date
bookingForm.checkOut=Check-out date
bookingForm.corporate=Corporate booking
bookingForm.companyName=Company name
```

```java
@PostMapping("/booking")
String book(@Valid @ModelAttribute BookingForm form, BindingResult bindingResult) { ... }
```

`bindingResult` has field errors like:

- `checkIn`: `must be less than the value of 'Check-out date'`
- `companyName`: `must not be empty when 'Corporate booking' is selected`

### Properties

| Key | Default | Description |
| --- | --- | --- |
| `jp.ecuacion.validation.spring.global-errors-with-item-names` | `false` | When `true`, a global error with item names (like `'Check-in date' must be less than the value of 'Check-out date'.`) is also registered for a violation linked to items, so that all the messages can be shown at the top of the page. |
| `jp.ecuacion.validation.spring.error-order` | `none` | The order in which the errors are registered to `BindingResult` (and returned by `getGlobalErrors()` / `#fields.globalErrors()`). With `none`, the order Jakarta Validation returns the violations in, as Spring's standard validator does; it may change with the input values or the locale. With `declaration`, the order of the declarations of the fields the errors are linked to, following nested beans, lists and maps (like `address.zipCode` and `rooms[0].type`); errors not linked to any field come last. |

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.lib:ecuacion-lib-validation`

(modules depending on `ecuacion-lib-validation`)
- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter-validation`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

(none)

## Documentation

- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-validation-spring-boot-starter/latest/index.html)

## Installation

Add the dependency to your `pom.xml`.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-validation-spring-boot-starter</artifactId>
    <!-- Put the latest release version, or omit it when you import ecuacion-splib-parent as a BOM -->
    <version>x.x.x</version>
</dependency>
```
