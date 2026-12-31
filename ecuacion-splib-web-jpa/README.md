# ecuacion-splib-web-jpa

> [!WARNING]
> This module is **pre-release** and under development, regardless of its version number: breaking changes
> may be made in any release, including minor and patch releases.
> See [Pre-release Modules](https://github.com/ecuacion-jp/ecuacion-splib#pre-release-modules).

## What is it?

`ecuacion-splib-web-jpa` is a `spring boot` based web and JPA related libraries.

It is designed to release created war into `tomcat`.

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.splib:ecuacion-splib-web`
- `jp.ecuacion.splib:ecuacion-splib-jpa`

(modules depending on `ecuacion-splib-web`)
- `jp.ecuacion.splib:ecuacion-splib-core`
- `jp.ecuacion.splib:ecuacion-validation-spring-boot-starter`

(modules depending on `ecuacion-splib-core`)
- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

(modules depending on `ecuacion-splib-web`)
- `org.springframework.boot:spring-boot-starter-web`
- `org.springframework.boot:spring-boot-starter-security`
- `org.springframework.data:spring-data-commons`
- `org.springframework.boot:spring-boot-starter-thymeleaf`
- `nz.net.ultraq.thymeleaf:thymeleaf-layout-dialect`
- `org.thymeleaf.extras:thymeleaf-extras-springsecurity6`

(modules depending on `ecuacion-splib-jpa`)
- `org.springframework.boot:spring-boot-starter-data-jpa`

(modules depending on `ecuacion-validation-spring-boot-starter`)
- `org.springframework.boot:spring-boot-starter-validation`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

- (If you use `SplibMailUtil`, add `org.springframework.boot:spring-boot-starter-mail`.)


## Documentation

- Official reference documentation - [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-web-jpa/latest/index.html)

## Installation

Check [Installation](https://github.com/ecuacion-jp/ecuacion-splib) part of `README` in `ecuacion-splib`.  
The description of dependent `ecuacion` modules is as follows.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-splib-web-jpa</artifactId>
    <!-- No version tag needed since ecuacion-splib-parent has dependencyManagement versions. -->
</dependency>
```
