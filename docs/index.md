# ecuacion-splib reference

This is the reference for ecuacion-splib (module name: `ecuacion-splib-xxx`), a set of
Spring Boot based libraries for business applications, and for
`ecuacion-validation-spring-boot-starter`, which is released from the same repository.

## Contents

| Module | Status | Documentation |
| --- | --- | --- |
| `ecuacion-validation-spring-boot-starter` | Stable | [Validation Starter](validation-starter/overview.md) on this site |
| `ecuacion-splib-xxx` (core, web, rest, batch, ...) | Pre-release | [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home) (to be moved to this site) |

## ecuacion-validation-spring-boot-starter

A Spring Boot starter which makes the validators and messages of
[ecuacion-lib-validation](https://ecuacion-jp.github.io/ecuacion-lib/) work with Spring's `@Valid`,
just by adding it to your dependencies:

- Cross-field rules like "check-in date < check-out date" are written as annotations,
  and their errors are shown next to the right items.
- The messages have item names, and are shown in the language of the request.

It does not depend on the other ecuacion-splib modules, so it can be used in any Spring Boot
application. See [Overview](validation-starter/overview.md) to start.

## System Requirements

- JDK 21 or above
- Spring Boot 4

## Links

- GitHub: <https://github.com/ecuacion-jp/ecuacion-splib>
- Javadoc: <https://javadoc.io/doc/jp.ecuacion.splib/>
- ecuacion-lib reference: <https://ecuacion-jp.github.io/ecuacion-lib/>
