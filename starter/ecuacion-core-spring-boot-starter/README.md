# ecuacion-core-spring-boot-starter

## What is it?

`ecuacion-core-spring-boot-starter` makes `ecuacion-lib` read the configuration of `Spring Boot`,
just by adding it to your dependencies.

`ecuacion-lib` does not depend on `Spring`, and reads `application.properties` and the message
files by itself. This starter connects them to the configuration of `Spring Boot`.

**What it provides:**

- The settings of `ecuacion-lib` in `application.properties`
  (like `jp.ecuacion.lib.core.item-name.list-index-base`) are read from Spring's `Environment`,
  so they can be given in any way `Spring Boot` supports
  (like `config/application.properties` next to the jar, environment variables,
  command line arguments and profiles).
- The message files designated by `spring.messages.basename` (like `i18n/app-messages`)
  are read by `ecuacion-lib` too, as well as `messages.properties`.

`ecuacion-validation-spring-boot-starter` includes this starter.

This module only gathers the dependencies. The features are implemented in
`ecuacion-splib-core`: the features described in the reference documentation are the public API
of the starter, and the other classes of `ecuacion-splib-core` are pre-release.

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.splib:ecuacion-splib-core`
- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter`
- `org.apache.tomcat.embed:tomcat-embed-el`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

(none)

## Documentation

- Reference documentation - [ecuacion-splib reference](https://ecuacion-jp.github.io/ecuacion-splib/core-starter/overview/)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-core/latest/index.html)

## Installation

Add the dependency to your `pom.xml`.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-core-spring-boot-starter</artifactId>
    <!-- Put the latest release version, or omit it when you import ecuacion-splib-parent as a BOM -->
    <version>x.x.x</version>
</dependency>
```
