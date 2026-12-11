# ecuacion-validation-spring-boot-starter

## What is it?

`ecuacion-validation-spring-boot-starter` makes the validators and messages of
`ecuacion-lib-validation` work with Spring's `@Valid`, just by adding it to your dependencies.

It can be used in any `Spring Boot` application, without the other `ecuacion-splib` modules.
It includes `ecuacion-core-spring-boot-starter`, which makes `ecuacion-lib` read the configuration
of `Spring Boot` (like `spring.messages.basename`).

This module only gathers the dependencies. The validator and its auto-configuration are
implemented in `ecuacion-splib-core`: the features described in the reference documentation are
the public API of the starter, and the other classes of `ecuacion-splib-core` are pre-release.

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
- `companyName`: `must not be empty when 'Corporate booking' is true`

### Properties

| Key | Default | Description |
| --- | --- | --- |
| `jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors` | `false` | When `true`, the messages of the field errors are also added to the global errors, so that all the messages can be shown at the top of the page. They have item names (like `'Check-in date' must be less than the value of 'Check-out date'.`), since they are shown apart from the items. |
| `jp.ecuacion.splib.core.validation.error-order` | `declaration` | The order in which the errors are registered to `BindingResult` (and returned by `getGlobalErrors()` / `#fields.globalErrors()`). With `declaration`, the order of the declarations of the fields the errors are linked to, following nested beans, lists and maps (like `address.zipCode` and `rooms[0].type`); errors not linked to any field come last. With `none`, the order Jakarta Validation returns the violations in, as Spring's standard validator does; it may change with the input values or the locale. |
| `jp.ecuacion.splib.core.validation.show-item-name-path` | `false` | When `true`, the item names in the messages are shown with the item names of their paths, like `'Product code' in element 2 of 'Order lines' must not be empty.`, in the messages of global errors (not of field errors, which are shown next to the item). Useful for nested beans and lists (like the request body of a REST API), where the item name alone does not tell which element it belongs to. |

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.splib:ecuacion-core-spring-boot-starter`
- `jp.ecuacion.lib:ecuacion-lib-validation`

(modules depending on `ecuacion-core-spring-boot-starter`)
- `jp.ecuacion.splib:ecuacion-splib-core`
- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter-validation`

(modules depending on `ecuacion-core-spring-boot-starter`)
- `org.springframework.boot:spring-boot-starter`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

(none)

## Documentation

- Reference documentation - [ecuacion-splib reference](https://ecuacion-jp.github.io/ecuacion-splib/validation-starter/overview/)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-core/latest/index.html)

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
