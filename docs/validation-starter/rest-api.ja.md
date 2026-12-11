# REST API

starter は、`@Valid @RequestBody` や Spring のメソッドバリデーションでも同じように動きます。
このページでは、REST API でエラーを返す方法を説明します。

## リクエスト

```java
@LessThanOrEqualTo(propertyPath = "orderDate", baselinePropertyPath = "deliveryDate")
public record OrderRequest(
    @NotEmpty String customerName,
    LocalDate orderDate,
    LocalDate deliveryDate,
    @Valid Address shippingAddress,
    @Valid @NotEmpty List<OrderLine> lines) {
}

public record Address(@NotEmpty String postalCode, @NotEmpty String city) {
}

@NotEmptyWhen(propertyPath = "giftMessage", conditionPropertyPath = "gift",
    conditionValueBoolean = true)
public record OrderLine(@NotEmpty String productCode, @Positive int quantity, boolean gift,
    String giftMessage) {
}
```

項目名は `messages_ja.properties` に書きます（[メッセージと項目名](messages.md) 参照）。

```properties
orderRequest.customerName=顧客名
orderRequest.orderDate=注文日
orderRequest.deliveryDate=配送日
orderRequest.shippingAddress=配送先住所
orderRequest.lines=注文明細
shippingAddress.postalCode=郵便番号
shippingAddress.city=市区町村
lines.productCode=商品コード
lines.quantity=数量
lines.gift=ギフト包装
lines.giftMessage=ギフトメッセージ
```

```java
@PostMapping("/orders")
public String create(@Valid @RequestBody OrderRequest request) {
  // ...
}
```

不正なリクエストでは `MethodArgumentNotValidException` が発生し、その `getBindingResult()` に starter が登録したエラーが入っています
（別の引数にも制約を付けた Controller のメソッドでは、Spring と同じく `HandlerMethodValidationException` になります）。

## field error を返す

Spring Boot の既定では、レスポンスにエラーの内容は入らないため、ハンドラーを書きます。
レスポンスは、項目とメッセージの一覧の形がよく使われます。

```java
@RestControllerAdvice
public class ValidationErrorHandler {

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handle(MethodArgumentNotValidException ex) {
    List<FieldErrorItem> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(e -> new FieldErrorItem(e.getField(), e.getDefaultMessage()))
        .toList();
    return ResponseEntity.badRequest().body(new ErrorResponse(errors));
  }

  public record FieldErrorItem(String field, String message) {}

  public record ErrorResponse(List<FieldErrorItem> errors) {}
}
```

次の注文を `Accept-Language: ja` で送ると、

```json
{
  "customerName": "",
  "orderDate": "2026-12-20",
  "deliveryDate": "2026-12-18",
  "shippingAddress": { "postalCode": "", "city": "Paris" },
  "lines": [
    { "productCode": "A-1", "quantity": 1, "gift": false },
    { "productCode": "", "quantity": 0, "gift": true, "giftMessage": "" }
  ]
}
```

次のレスポンスになります。

```json
{
  "errors": [
    { "field": "customerName", "message": "空要素は許可されていません" },
    { "field": "orderDate", "message": "「配送日」以下の値にしてください" },
    { "field": "shippingAddress.postalCode", "message": "空要素は許可されていません" },
    { "field": "lines[1].productCode", "message": "空要素は許可されていません" },
    { "field": "lines[1].quantity", "message": "0 より大きな値にしてください" },
    { "field": "lines[1].giftMessage", "message": "「ギフト包装」がtrueの場合は空欄以外にしてください" }
  ]
}
```

項目間のルールのエラーも正しいパスになります。`@LessThanOrEqualTo` のエラーは `orderDate`、
`OrderLine` に付けた `@NotEmptyWhen` のエラーは `lines[1].giftMessage` です。
エラーはフィールドの宣言順・`List` の添字順に並びます。

## 一覧表示用のメッセージを返す

クライアントがメッセージを一覧で出すだけの場合（簡単な管理画面、取り込み結果、ログなど）は、
次の設定を指定し（[設定プロパティ](properties.md) 参照）、

```properties
jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true
jp.ecuacion.splib.core.validation.show-item-name-path=true
```

global error も返します。

```java
List<String> messages = ex.getBindingResult().getGlobalErrors().stream()
    .map(ObjectError::getDefaultMessage)
    .toList();
```

```json
"messages": [
  "「顧客名」に空要素は許可されていません。",
  "「注文日」は「配送日」以下の値にしてください。",
  "「配送先住所」の「郵便番号」に空要素は許可されていません。",
  "「注文明細」の2番目の要素の「商品コード」に空要素は許可されていません。",
  "「注文明細」の2番目の要素の「数量」は0より大きな値にしてください。（入力値：0）",
  "「注文明細」の2番目の要素の「ギフトメッセージ」は、「注文明細」の2番目の要素の「ギフト包装」がtrueの場合は空欄以外にしてください。"
]
```

これらのメッセージは入力欄から離れて読まれる前提のため、一部には入力値も入ります（`（入力値：0）`）。
同じ理由で、List の要素の番号は1始まりです（`lines[1]` は「2番目の要素」）。添字のまま表示する方法は [show-item-name-path](properties.md#show-item-name-path) をご覧ください。

メッセージは `Accept-Language` ヘッダーの言語で出ます（[メッセージと項目名](messages.md#言語) 参照）。

## サービスで検証する場合

自分のコードでオブジェクトを検証して `ConstraintViolationException` を投げる場合、starter は関与しません（`BindingResult` がないため）。
このとき、ecuacion-lib のアノテーションの `ConstraintViolation#getMessage()` は、
`{jp.ecuacion.lib.validation.constraints.LessThanOrEqualTo.message}` のようなメッセージキーのままです。
ecuacion-lib のメッセージは、検証時ではなく読み出し時に組み立てるためです。
`ExceptionUtil` で、リクエストのロケールで組み立ててください。

```java
@ExceptionHandler(ConstraintViolationException.class)
public ResponseEntity<ErrorResponse> handle(ConstraintViolationException ex) {
  List<String> messages =
      ExceptionUtil.getMessageList(ex, LocaleContextHolder.getLocale(), true);
  // ...
}
```

```text
「顧客名」に空要素は許可されていません。
「注文日」は「配送日」以下の値にしてください。
「郵便番号」に空要素は許可されていません。
「商品コード」に空要素は許可されていません。
「数量」は0より大きな値にしてください。（入力値：0）
「ギフトメッセージ」は、「ギフト包装」がtrueの場合は空欄以外にしてください。
```

`true` は項目名入りで組み立てる指定です。項目間のルールのエラーには `propertyPath` で指定した項目の名前が入り、
メッセージはフィールドの宣言順に並びます。

!!! note "ConstraintViolationException のステータス"
    Spring Boot は、既定で `ConstraintViolationException` に `500` を返します。これには理由があり、
    この例外は、JPA が保存前に Hibernate でエンティティを検証したときにも発生し、その場合は不正なリクエストではなくサーバ側の不具合だからです。
    リクエストのチェックを `400` で返したい場合は、サービスから独自の例外を投げることを検討してください。
