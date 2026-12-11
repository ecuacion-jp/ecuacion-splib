# Configuration Properties

The starter has the following properties, set in `application.properties`.

| Key | Default | Description |
| --- | --- | --- |
| `jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors` | `false` | Also adds the messages of the field errors to the global errors, with item names. |
| `jp.ecuacion.splib.core.validation.error-order` | `declaration` | The order of the errors: `declaration` or `none`. |
| `jp.ecuacion.splib.core.validation.show-item-name-path` | `false` | Shows the item names in the messages of the global errors with the item names of their paths. |

The properties can be set in any way Spring Boot supports (like environment variables and
command line arguments). The same applies to the settings of ecuacion-lib in
`application.properties` (like `jp.ecuacion.lib.core.item-name.list-index-base`), since the
[Core Starter](../core-starter/overview.md), included in this starter, lets ecuacion-lib read them
from Spring's `Environment`.

## add-field-error-messages-to-global-errors

```properties
jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true
```

When `true`, a violation linked to items is registered not only as field errors but also as a
global error, so that all the messages can be shown at the top of the page. The message of the
global error has item names, since it's shown apart from the items:

```text
'Guest name' must not be empty.
'Check-in date' must be less than the value of 'Check-out date'.
'Company name' must not be empty when 'Corporate booking' is true.
```

The field errors stay as they are, so the messages can be shown both at the top and next to
each item. A violation not linked to any item is always registered as a global error,
regardless of this property.

## error-order

```properties
jp.ecuacion.splib.core.validation.error-order=none
```

| Value | Order |
| --- | --- |
| `declaration` (default) | The order of the declarations of the fields the errors are linked to, following nested beans, lists and maps (like `address.zipCode` and `rooms[0].type`). Errors not linked to any field come last. |
| `none` | The order in which Jakarta Validation returns the violations, as Spring's standard validator does. It may change with the input values or the locale. |

See [Order of the errors](binding-result.md#order-of-the-errors).

## show-item-name-path

```properties
jp.ecuacion.splib.core.validation.show-item-name-path=true
```

When `true`, the item names in the messages of the global errors are shown with the item names
of their paths:

```text
'Postal code' in 'Shipping address' must not be empty.
'Product code' in element 2 of 'Order lines' must not be empty.
```

It's useful for nested beans and lists (like the request body of a REST API), where the item name
alone does not tell which element it belongs to. Use it with
`add-field-error-messages-to-global-errors=true` to have the messages of all the errors.

It does not apply to the messages of the field errors, since they are shown next to the item,
and the other items in them (like the item of a condition) are usually in the same bean.

The elements of a list are numbered from 1 (`element 2` for `lines[1]`), since the messages are
read by end users, while the paths of the field errors (`lines[1]`) are indexes from 0.
To show the index instead (`element with index 1`), set
`jp.ecuacion.lib.core.item-name.list-index-base=0`. See
[Numbering of List Elements](https://ecuacion-jp.github.io/ecuacion-lib/messaging/collection-item-name/#numbering-of-list-elements)
in the ecuacion-lib reference.

The way the path is put together follows each language (like `dans l’élément 2 de ...` in
French). See [itemNamePath](https://ecuacion-jp.github.io/ecuacion-lib/messaging/item-name-path/)
in the ecuacion-lib reference.
