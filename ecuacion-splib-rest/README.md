# ecuacion-splib-rest

> [!WARNING]
> This module is **pre-release** and under development, regardless of its version number: breaking changes
> may be made in any release, including minor and patch releases.
> See [Pre-release Modules](https://github.com/ecuacion-jp/ecuacion-splib#pre-release-modules).

## What is it?

`ecuacion-splib-rest` is a `spring boot` based REST related libraries.

It is designed to release created war into `tomcat`.

**What it provides:**

- Endpoint-prefix security convention — every endpoint is placed under one of four security policies based on its URL prefix
- API key authentication — header-based (`X-Api-Key`) authentication with a pluggable lookup and plain/hashed comparison mode
- Common exception handling — `ViolationException`, `ResponseStatusException`, and other uncaught exceptions are each translated into an HTTP response
  - Validation errors (`ViolationException`, and `@Valid` or constraints on the parameters of a controller) are returned as `400 Bad Request` with the messages of ecuacion: `{"messages": [...], "errors": [{"field": "lines[1].quantity", "message": "..."}]}`. `errors` has the errors linked to items, with their paths; `messages` has the messages with item names, of the violations not linked to any item (and of all the violations when `jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true`).
  - A `ConstraintViolationException` (like `@Validated` in a service, or the validation of an entity by JPA) is treated as an unanticipated exception (`500`), as in Spring. To return a violation in a service as `400`, throw `ViolationException` (like `new Violations().addAll(validator.validate(request)).throwIfAny()`).

See [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=rest/overview) for details.

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.splib:ecuacion-splib-core`
- `jp.ecuacion.splib:ecuacion-validation-spring-boot-starter`

(modules depending on `ecuacion-splib-core`)
- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter-web-services`
- `org.springframework.boot:spring-boot-starter-security`

(modules depending on `ecuacion-validation-spring-boot-starter`)
- `org.springframework.boot:spring-boot-starter-validation`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

- (If you use `SplibMailUtil`, add `org.springframework.boot:spring-boot-starter-mail`.)


## Documentation

- Official reference documentation - [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=rest/overview)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-rest/latest/index.html)

## Installation

Check [Installation](https://github.com/ecuacion-jp/ecuacion-splib) part of `README` in `ecuacion-splib`.  
The description of dependent `ecuacion` modules is as follows.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-splib-rest</artifactId>
    <!-- No version tag needed since ecuacion-splib-parent has dependencyManagement versions. -->
</dependency>
```
