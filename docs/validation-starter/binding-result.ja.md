# エラーの登録のされ方

starter が Jakarta Validation の違反を `BindingResult`（Spring の `Errors`）にどう登録するかを説明します。
`@Valid @ModelAttribute`・`@Valid @RequestBody`・Spring のメソッドバリデーションの `@Valid` 引数のいずれでも同じです。

## field error と global error

| 違反 | 登録先 | メッセージ |
| --- | --- | --- |
| 項目に紐づく | 各項目の field error | その項目自身の名前なし（「空要素は許可されていません」） |
| どの項目にも紐づかない | global error | 項目名入り（「「チェックイン日」は…」） |

違反は、次のように項目に紐づきます。

- フィールドに付けた制約（`guestName` の `@NotEmpty` など）は、Spring 標準の validator と同じく、そのフィールドに紐づきます。
  子の bean や `List` の要素のフィールドは、`address.zipCode`・`rooms[0].type` のようなパスで紐づきます。
- ecuacion-lib-validation の class-level のバリデーター（`@LessThan`・`@NotEmptyWhen` など）は、
  付けた class ではなく、`propertyPath` で指定した項目に紐づきます。
  `propertyPath` に複数の項目を指定した場合は、それぞれに field error が登録されます。

field error のメッセージは項目の横に出すため、その項目自身の名前は入りません。
メッセージ中の他の項目（`@LessThan` の比較の相手や `@NotEmptyWhen` の条件など）は項目名で出ます。
global error のメッセージは項目から離れた場所に出すため、項目名が入ります。

field error のメッセージを画面の上部にも出したい場合は、
`jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true` を指定します
（[設定プロパティ](properties.md) 参照）。

Thymeleaf では、field error は `th:errors` で、global error は `#fields.globalErrors()` で表示します。

```html
<form th:action="@{/booking}" th:object="${bookingForm}" method="post">
  <ul th:if="${#fields.hasGlobalErrors()}">
    <li th:each="err : ${#fields.globalErrors()}" th:text="${err}"></li>
  </ul>
  <input type="date" th:field="*{checkIn}">
  <div class="error" th:errors="*{checkIn}"></div>
  <!-- ... -->
</form>
```

## エラーの順番

エラーは、紐づくフィールドの宣言順に登録されます。
子の bean・`List`・`Map` も、宣言順・添字順にたどります（`address.zipCode` の次に `rooms[0].type` など）。
どのフィールドにも紐づかないエラーは最後になります。
そのため、`getFieldErrors()`・`getGlobalErrors()`・`#fields.globalErrors()` は、常に画面の項目と同じ順でエラーを返します。

Spring 標準の validator では、順番は決まっていません。Hibernate Validator が違反を `Set` で返すため、
入力値やロケールによって変わります。その順番にしたい場合は、`jp.ecuacion.splib.core.validation.error-order=none` を指定します。

## バインドに失敗したフィールド

Spring 標準の validator と同じく、値のバインドに失敗したフィールド（`Integer` のフィールドに `abc` など）には、
エラーを登録しません。バインドのエラーがすでに登録されているためです。

## エラーコード

エラーには、Spring 標準の validator と同じエラーコードが付きます。
たとえば、`bookingForm` の `checkIn` の `@LessThan` の field error には、次のコードが付きます。

```text
LessThan.bookingForm.checkIn
LessThan.checkIn
LessThan.java.time.LocalDate
LessThan
```

そのため、いつもどおり、`MessageSource`（`messages.properties`）にいずれかのコードのメッセージを定義すると、
ecuacion-lib のメッセージの代わりにそれが使われます。

```properties
LessThan.bookingForm.checkIn=チェックイン日はチェックアウト日より前の日付にしてください。
```

ecuacion-lib のメッセージは組み立て済みのため、`spring.messages.always-use-message-format=true` でも
`MessageFormat` で再度整形されることはありません（メッセージ中の `'Check-out date'` のような単引用符も残ります）。

## 元の ConstraintViolation

Spring 標準の validator と同じく、エラーから元の `ConstraintViolation` を取り出せます。

```java
ConstraintViolation<?> violation = error.unwrap(ConstraintViolation.class);
```

## メソッドバリデーション

Spring のメソッドバリデーションで `@Valid` により検証される引数でも同じです
（別の引数にも制約を付けた Controller のメソッドなど。この場合は `HandlerMethodValidationException` になります）。
引数の値をルートの bean として扱うため、項目名やパスは `@Valid @ModelAttribute` と同じになります。
そのように扱えない違反は、Spring 標準の validator と同じ方法で登録されます。
