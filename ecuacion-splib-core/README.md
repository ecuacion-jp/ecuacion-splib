# ecuacion-splib-core

## What is it?

`ecuacion-splib-core` is a `spring boot` based core libraries.

## Dependent Ecuacion Libraries

### Automatically Loaded Libraries

- `jp.ecuacion.lib:ecuacion-lib-core`
- `jp.ecuacion.splib:ecuacion-validation-spring-boot-starter`
  (it replaces Spring Boot's `defaultValidator`, so `@Valid` gets the messages of ecuacion,
  and the modules of ecuacion-splib use its validator and settings)

### Manual Load Needed Libraries

(none)

## Dependent External Libraries

### Automatically Loaded Libraries

- `org.springframework.boot:spring-boot-starter-validation`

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
