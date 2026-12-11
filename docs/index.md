# ecuacion-splib reference

This is the reference for ecuacion-splib (module name: `ecuacion-splib-xxx`), a set of
Spring Boot based libraries for business applications, and for the Spring Boot starters
(`ecuacion-xxx-spring-boot-starter`), which are released from the same repository.

## Contents

| Module | Status | Documentation |
| --- | --- | --- |
| `ecuacion-core-spring-boot-starter` | Stable | [Core Starter](core-starter/overview.md) on this site |
| `ecuacion-validation-spring-boot-starter` | Stable | [Validation Starter](validation-starter/overview.md) on this site |
| `ecuacion-splib-xxx` (core, web, rest, batch, ...) | Pre-release | [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home) (to be moved to this site) |

## ecuacion-validation-spring-boot-starter

A Spring Boot starter which makes the validators and messages of
[ecuacion-lib-validation](https://ecuacion-jp.github.io/ecuacion-lib/) work with Spring's `@Valid`,
just by adding it to your dependencies:

- Cross-field rules like "check-in date < check-out date" are written as annotations,
  and their errors are shown next to the right items.
- The messages have item names, and are shown in the language of the request.

It can be used in any Spring Boot application, without the other ecuacion-splib modules.
See [Overview](validation-starter/overview.md) to start.

## ecuacion-core-spring-boot-starter

A Spring Boot starter which makes [ecuacion-lib](https://ecuacion-jp.github.io/ecuacion-lib/)
read the configuration of Spring Boot: its settings in `application.properties` from Spring's
`Environment`, and the message files of `spring.messages.basename`.
It's included in `ecuacion-validation-spring-boot-starter`.
See [Core Starter](core-starter/overview.md).

!!! note "ecuacion-splib-core"
    The starters bring `ecuacion-splib-core`, where their features are implemented.
    The features described in this reference are the public API of the starters.
    The other classes of `ecuacion-splib-core` are pre-release, and may change.

## System Requirements

- JDK 21 or above
- Spring Boot 4

## Links

- GitHub: <https://github.com/ecuacion-jp/ecuacion-splib>
- Javadoc: <https://javadoc.io/doc/jp.ecuacion.splib/>
- ecuacion-lib reference: <https://ecuacion-jp.github.io/ecuacion-lib/>
