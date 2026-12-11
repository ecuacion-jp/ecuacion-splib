# Messages and Item Names

The messages of the errors are built by ecuacion-lib, with item names, in the locale of the
request.

## Item names

Write the item names in the message files that Spring Boot already reads
(`messages.properties` by default, or the files designated by `spring.messages.basename`).
The key of an item is `<class name with a lowercase first letter>.<field name>`:

```properties
bookingForm.guestName=Guest name
bookingForm.checkIn=Check-in date
bookingForm.checkOut=Check-out date
```

The key is the same as the one Spring's standard validator uses for the item name (`{0}`) of a
message. And with `th:text="#{bookingForm.checkIn}"` for the label of the item, the label and
the item name in the messages are managed by one key.

Inside a nested bean or a list, the class part of the key is the name of the field that leads
there:

```java
public record OrderRequest(@Valid Address shippingAddress, @Valid List<OrderLine> lines) {}
```

```properties
shippingAddress.postalCode=Postal code
lines.productCode=Product code
```

So the same class can have different names in different places.
To name a class once for all the places, use `@ItemNameKeyClass`.
See [ItemNameKey](https://ecuacion-jp.github.io/ecuacion-lib/item/item-name-key/) in the
ecuacion-lib reference for the details.

!!! note "item_names.properties"
    To manage item names apart from the messages, write them in `item_names.properties`.
    ecuacion-lib looks for the key in `item_names.properties` first, and then in
    `messages.properties`.
    See [Loading Behavior and Advanced Settings](https://ecuacion-jp.github.io/ecuacion-lib/properties-file-util/loading-rules/)
    in the ecuacion-lib reference.

!!! note "spring.messages.basename"
    ecuacion-lib reads the message files by itself, not through Spring's `MessageSource`.
    The [Core Starter](../core-starter/overview.md), included in this starter, registers the
    base names of `spring.messages.basename` to ecuacion-lib at startup, so the files with any
    names (like `i18n/app-messages`) are read by ecuacion-lib too, as files of
    `messages.properties`. A key defined in more than one of the files
    (including `messages.properties` on the root of the classpath) is reported as an error.

## Languages

The messages are built in the locale of the request (`LocaleContextHolder`), decided by Spring's
`LocaleResolver` (by default, the `Accept-Language` header). Nothing needs to be configured.

The messages of ecuacion-lib-validation are bundled for 36 languages, so translating the item
names is all you need:

```properties
# messages_ja.properties
bookingForm.checkIn=チェックイン日
bookingForm.checkOut=チェックアウト日
```

!!! warning "fallback-to-system-locale"
    When there is no `messages_xx.properties` for the locale of the request, Spring Boot's
    `MessageSource` uses the file of the locale of the JVM (like `messages_ja.properties` in a
    Japanese environment) before the default `messages.properties`. Then, for example, only the
    labels are shown in Japanese for a request in English. To always fall back to
    `messages.properties`, set:

    ```properties
    spring.messages.fallback-to-system-locale=false
    ```

## User-friendly messages

The standard messages are written in the same style as the standard messages of
Hibernate Validator, like `must not be empty`. For messages written for the end users of the
application, add `ecuacion-lib-validation-business-messages` to the dependencies:

```xml
<dependency>
    <groupId>jp.ecuacion.lib</groupId>
    <artifactId>ecuacion-lib-validation-business-messages</artifactId>
    <version>(version)</version>
</dependency>
```

To change individual messages, override them in `messages.properties` of the application. See
[ecuacion-lib-validation-business-messages](https://ecuacion-jp.github.io/ecuacion-lib/#ecuacion-lib-validation-business-messages)
in the ecuacion-lib reference.

To change the message of an error at a specific item, you can also use the
[error codes](binding-result.md#error-codes) of Spring.
