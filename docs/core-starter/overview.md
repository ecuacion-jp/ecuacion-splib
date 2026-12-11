# Overview

`ecuacion-core-spring-boot-starter` makes
[ecuacion-lib](https://ecuacion-jp.github.io/ecuacion-lib/) read the configuration of
Spring Boot, just by adding it to your dependencies.

ecuacion-lib does not depend on Spring, and reads `application.properties` and the message files
by itself. The starter connects them to the configuration of Spring Boot.

`ecuacion-validation-spring-boot-starter` includes this starter, so you don't need to add it
when you use the [Validation Starter](../validation-starter/overview.md).

## What it does

### Settings in application.properties

The settings of ecuacion-lib (like `jp.ecuacion.lib.core.item-name.list-index-base`) are read
from Spring's `Environment`.

Without the starter, ecuacion-lib reads `application.properties` on the classpath by itself,
so a setting given in the other ways Spring Boot supports is not applied, like:

- `config/application.properties` next to the jar
- environment variables and command line arguments
- profiles (`application-xxx.properties`)

With the starter, the settings can be given in any of these ways, as the settings of
Spring Boot.

### Message files of spring.messages.basename

ecuacion-lib reads the item names and the messages from `messages.properties` and
`item_names.properties` by itself, not through Spring's `MessageSource`.
The starter registers the base names of `spring.messages.basename` (default `messages`) to
ecuacion-lib at startup, so that the message files of your application are read by ecuacion-lib
too, whatever their names are:

```properties
spring.messages.basename=messages,i18n/app-messages
```

- A base name following the convention of ecuacion-lib (`messages_xxx`, `item_names_xxx`,
  `enum_names_xxx` or `messages_with_item_names_xxx`, on the root of the classpath) is read with
  the other files of the same postfix (like `item_names_xxx.properties`).
- The others (like `i18n/app-messages`) are read as files of `messages.properties`.

A key defined in more than one of the files (including `messages.properties` on the root of the
classpath) is reported as an error.
See [Loading Behavior and Advanced Settings](https://ecuacion-jp.github.io/ecuacion-lib/properties-file-util/loading-rules/)
in the ecuacion-lib reference for how the files are read.

## Installation

Add the dependency to your `pom.xml`.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-core-spring-boot-starter</artifactId>
    <!-- Put the latest release version, or omit it when you import ecuacion-splib-parent as a BOM -->
    <version>(version)</version>
</dependency>
```

`ecuacion-lib-core` and `spring-boot-starter` come with it.

!!! note "ecuacion-splib-core"
    The starter brings `ecuacion-splib-core`, where the features of the starters are
    implemented. The features described in this reference are the public API of the starters.
    The other classes of `ecuacion-splib-core` are pre-release, and may change.
