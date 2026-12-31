# ecuacion-splib-core

> [!WARNING]
> This module is **pre-release** and under development, regardless of its version number: breaking changes
> may be made in any release, including minor and patch releases.
> The exception is the features used through the starters (`ecuacion-xxx-spring-boot-starter`), described in the
> [reference documentation](https://ecuacion-jp.github.io/ecuacion-splib/), which are officially released.
> See [Pre-release Modules](https://github.com/ecuacion-jp/ecuacion-splib#pre-release-modules).

## What is it?

`ecuacion-splib-core` is a `spring boot` based core libraries.

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.lib:ecuacion-lib-core`

### Manual Load Needed Libraries

- (If you use the validators of `ecuacion-lib-validation`, add `jp.ecuacion.splib:ecuacion-validation-spring-boot-starter`.
  It replaces Spring Boot's `defaultValidator`, so `@Valid` gets the messages of ecuacion.
  The other modules of ecuacion-splib already include it.)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter`
- `org.springframework.security:spring-security-crypto`

(modules depending on `ecuacion-lib-core`)
- `org.apache.commons:commons-lang3`

### Manual Load Needed Libraries

- (If you use `SplibMailUtil`, add `org.springframework.boot:spring-boot-starter-mail`.)
- (If you use the `ClientHttpRequestFactory` bean of `SplibHttpClientConfig`, add `org.springframework:spring-web`. If you also set proxy credentials, add `org.apache.httpcomponents.client5:httpclient5`.)

## Documentation

- Official reference documentation - [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home)
- javadoc - [javadoc.io](https://javadoc.io/doc/jp.ecuacion.splib/ecuacion-splib-core/latest/index.html)

## Installation

Check [Installation](https://github.com/ecuacion-jp/ecuacion-splib) part of `README` in `ecuacion-splib`.  
The description of dependent `ecuacion` modules is as follows.

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-splib-core</artifactId>
    <!-- No version tag needed since ecuacion-splib-parent has dependencyManagement versions. -->
</dependency>
```
