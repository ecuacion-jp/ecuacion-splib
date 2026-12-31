# ecuacion-splib

[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://www.oracle.com/java/technologies/downloads/)
[![Java CI](https://github.com/ecuacion-jp/ecuacion-splib/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/ecuacion-jp/ecuacion-splib/actions/workflows/ci.yml)
[![GitHub Release](https://img.shields.io/github/v/release/ecuacion-jp/ecuacion-splib)](https://github.com/ecuacion-jp/ecuacion-splib/releases)
[![Maven Central](https://img.shields.io/maven-central/v/jp.ecuacion.splib/ecuacion-validation-spring-boot-starter.svg)](https://search.maven.org/artifact/jp.ecuacion.splib/ecuacion-validation-spring-boot-starter)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)

## What is it?

`ecuacion-splib` provides `Spring Boot` starters which connect
[ecuacion-lib](https://github.com/ecuacion-jp/ecuacion-lib) to `Spring Boot`.

| Starter | What it does |
| --- | --- |
| [`ecuacion-validation-spring-boot-starter`](starter/ecuacion-validation-spring-boot-starter/README.md) | Makes the validators and messages of `ecuacion-lib-validation` work with Spring's `@Valid`. Includes `ecuacion-core-spring-boot-starter`. |
| [`ecuacion-core-spring-boot-starter`](starter/ecuacion-core-spring-boot-starter/README.md) | Makes `ecuacion-lib` read the configuration of `Spring Boot` (`application.properties` and `spring.messages.basename`), so that the item names and messages defined in your application are used in the validation messages. Usually you don't need to add it yourself, since the starter above includes it. |

They can be used in any `Spring Boot 4` application, just by adding the dependency.

> [!NOTE]
> The starters are the officially released part of this repository.
> The other modules (`ecuacion-splib-xxx`) are still under development.
> See [Pre-release Modules](#pre-release-modules).

### Example

With `ecuacion-validation-spring-boot-starter`, rules between items are written as annotations:

```java
@LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
@NotEmptyWhen(propertyPath = "companyName", conditionPropertyPath = "corporate",
    conditionValueBoolean = true)
public class BookingForm { ... }
```

The controller stays as usual:

```java
@PostMapping("/booking")
String book(@Valid @ModelAttribute BookingForm form, BindingResult bindingResult) { ... }
```

The errors are registered to the right items, with the item names you defined in the messages:

- `checkIn`: `must be less than the value of 'Check-out date'`
- `companyName`: `must not be empty when 'Corporate booking' is true`

Working samples:
[Thymeleaf form](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-booking) /
[REST API](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-order-rest)

## System Requirements

- JDK 21 or above.
- `Spring Boot 4`

## Installation

Add the starter to your `pom.xml`. Nothing else is needed.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-validation-spring-boot-starter</artifactId>
    <!-- Put the latest release version -->
    <version>x.x.x</version>
</dependency>
```

If you only need the features of `ecuacion-core-spring-boot-starter`, designate it as the `artifactId` instead.

## Documentation

- Reference documentation - [ecuacion-splib reference](https://ecuacion-jp.github.io/ecuacion-splib/)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-core/latest/index.html)
  (the features of the starters are implemented in `ecuacion-splib-core`)

## Versioning

This project follows the spirit of [Semantic Versioning](https://semver.org/). Major version increments indicate breaking changes.

This applies to the public API of the starters, which is the features described in the
[reference documentation](https://ecuacion-jp.github.io/ecuacion-splib/).
The starters bring `ecuacion-splib-core` as a dependency, but its other classes are pre-release.

---

## Pre-release Modules

> [!WARNING]
> The modules below are under development. They are published to Maven Central with the same version
> number as the starters, but they are **pre-release** regardless of that number:
> breaking changes may be made in any release, including minor and patch releases.

They are a set of `Spring Boot` based libraries that reduce boilerplate and accelerate development
of business applications.

| Module | Description |
| --- | --- |
| [`ecuacion-splib-core`](ecuacion-splib-core/README.md) | Common foundation (BL, exception handling, common beans / records). The features used through the starters are officially released. |
| [`ecuacion-splib-ui`](ecuacion-splib-ui/README.md) | UI display logic shared across `ecuacion-splib-web` / `ecuacion-splib-cli` |
| [`ecuacion-splib-webmvc`](ecuacion-splib-webmvc/README.md) | Spring MVC (servlet) logic shared across `ecuacion-splib-web` / `ecuacion-splib-rest` (audit log) |
| [`ecuacion-splib-web`](ecuacion-splib-web/README.md) | Web MVC (controllers, services, forms, Thymeleaf) |
| [`ecuacion-splib-web-jpa`](ecuacion-splib-web-jpa/README.md) | Web + JPA integration (Edit / SearchList operations) |
| `ecuacion-splib-web-markdown` | Markdown-based page rendering |
| [`ecuacion-splib-jpa`](ecuacion-splib-jpa/README.md) | JPA / Hibernate (Soft Delete, group filter, repositories) |
| [`ecuacion-splib-batch`](ecuacion-splib-batch/README.md) | Spring Batch (job and step listeners) |
| [`ecuacion-splib-cli`](ecuacion-splib-cli/README.md) | Lightweight foundation for one-shot CUI apps (no Spring Batch) |
| [`ecuacion-splib-rest`](ecuacion-splib-rest/README.md) | REST API (exception handling, Spring Security configuration) |

### Documentation of the Pre-release Modules

- Reference documentation - [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/)

### Installation of the Pre-release Modules

1. Import `ecuacion-splib-parent` as a BOM in your `pom.xml`. This also brings in Spring Boot's
   own dependency management, so you don't need to declare a Spring Boot version separately.
   (Other setup patterns — e.g. using `ecuacion-splib-parent` as the parent POM — are described in
   the `Setup` section of [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home).)

    ```xml
    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>jp.ecuacion.splib</groupId>
                <artifactId>ecuacion-splib-parent</artifactId>
                <!-- Put the latest release version -->
                <version>x.x.x</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>
    ```

2. Add the required `ecuacion` modules to your `pom.xml`.
   (The following is an example for the `ecuacion-splib-core` module. Check the `Installation` section of the `README` in the module you want to add to your project.)

    ```xml
    <dependency>
        <groupId>jp.ecuacion.splib</groupId>
        <artifactId>ecuacion-splib-core</artifactId>
        <!-- No version tag needed since ecuacion-splib-parent has dependencyManagement versions. -->
    </dependency>
    ```

3. Add the required external modules to your `pom.xml`.
   (Check the `Dependent External Libraries > Manual Load Needed Libraries` section of the `README` in the module you want to add to your project.)

---

## Contributing

Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) for how to report bugs, suggest features, and submit pull requests.
