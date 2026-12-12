# 概要

`ecuacion-validation-spring-boot-starter` は、依存に足すだけで、
[ecuacion-lib-validation](https://ecuacion-jp.github.io/ecuacion-lib/ja/) のバリデーターとメッセージを
Spring の `@Valid` のまま使えるようにする starter です。
Controller もテンプレートも、いつもの `@Valid`・`BindingResult`・`th:errors` のままです。

ecuacion-splib の他のモジュールなしで、どの Spring Boot アプリでも使えます。
ecuacion-lib が Spring Boot の設定を読むようにする [Core Starter](../core-starter/overview.md) も含んでいます。

## 何が解決するか

Spring Boot 標準の validator では、次のようになります。

- 「チェックイン日 < チェックアウト日」「法人予約なら会社名は必須」のような項目間のルールには、
  class-level の `ConstraintValidator` を自作し、`addPropertyNode(...)` でエラーを項目に付ける必要があります。
- メッセージに項目名が入りません（「空要素は許可されていません」）。項目の横に出すなら分かりますが、
  画面の上部にまとめて出すと、どの項目のエラーか分からなくなります。

starter を使うと、次のようになります。

- 項目間のルールを ecuacion-lib-validation のアノテーション（`@LessThan`・`@NotEmptyWhen` など）で書けます。
  そのエラーは `propertyPath` で指定した項目に登録されるため、各項目の `th:errors` で表示されます。
- メッセージは ecuacion-lib が、項目名入りで、リクエストのロケールに合わせて組み立てます。
  37言語分のメッセージが同梱されています。

## 導入

`pom.xml` に依存を足します。

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-validation-spring-boot-starter</artifactId>
    <!-- 最新のリリース版を指定。ecuacion-splib-parent を BOM として import している場合は省略可 -->
    <version>(version)</version>
</dependency>
```

`spring-boot-starter-validation`、`ecuacion-lib-validation`（と `ecuacion-lib-core`）、`ecuacion-core-spring-boot-starter` は、
この依存から一緒に入るため、ほかに足すものはありません。
starter の公開 API は、このリファレンスに書かれている機能です。
バリデーターを実装している `ecuacion-splib-core` も一緒に入りますが、そのほかのクラスはプレリリースで、今後変わる可能性があります。

自動設定により、Spring Boot の既定の validator（`defaultValidator`）が `EcuacionLocalValidatorFactoryBean` に置き換わります。
Spring Boot と同じ方法（同じ Bean 名・`ValidationConfigurationCustomizer`・message interpolator）で登録されるため、
`@Valid` や Spring のメソッドバリデーションでいつもどおり使われます。
`LocalValidatorFactoryBean` なので、`jakarta.validation.Validator` や Spring の `Validator` として inject でき、
自作の `ConstraintValidator` に Spring の Bean を inject することも、Spring Boot 標準と同じようにできます。

!!! note "アプリで独自に Validator の Bean を定義している場合"
    アプリで独自に `jakarta.validation.Validator` の Bean（`LocalValidatorFactoryBean` など）を定義している場合、
    starter は何も置き換えません。その Bean の定義を外すか、`EcuacionLocalValidatorFactoryBean` を使って定義してください。

## 例

項目間のルールを2つ持つ予約フォームです。

```java
@LessThan(propertyPath = "checkIn", baselinePropertyPath = "checkOut")
@NotEmptyWhen(propertyPath = "companyName", conditionPropertyPath = "corporate",
    conditionValueBoolean = true)
public class BookingForm {

  @NotEmpty
  private String guestName;

  @DateTimeFormat(iso = ISO.DATE)
  private LocalDate checkIn;

  @DateTimeFormat(iso = ISO.DATE)
  private LocalDate checkOut;

  private boolean corporate;

  private String companyName;

  // getter / setter は省略
}
```

項目名は、Spring Boot がいつも読み込む `messages.properties` に書きます（[メッセージと項目名](messages.md) 参照）。

```properties
# messages_ja.properties
bookingForm.guestName=宿泊者名
bookingForm.checkIn=チェックイン日
bookingForm.checkOut=チェックアウト日
bookingForm.corporate=法人予約
bookingForm.companyName=会社名
```

Controller とテンプレートは、いつもの書き方のままです。

```java
@PostMapping("/booking")
public String book(@Valid @ModelAttribute BookingForm form, BindingResult result) {
  if (result.hasErrors()) {
    return "booking";
  }
  return "booked";
}
```

```html
<input type="date" th:field="*{checkIn}">
<div class="error" th:errors="*{checkIn}"></div>
```

宿泊者名を空、チェックイン日を 2026-12-20、チェックアウト日を 2026-12-18、法人予約にチェックを入れて会社名を空で送ると、
各項目の横に次のエラーが出ます。

| 項目 | メッセージ |
| --- | --- |
| 宿泊者名 | 空要素は許可されていません |
| チェックイン日 | 「チェックアウト日」より小さな値にしてください |
| 会社名 | 「法人予約」がtrueの場合は空欄以外にしてください |

class に付けた `@LessThan` のエラーは、`propertyPath` で指定した `checkIn` に登録されます。
項目の横に出すメッセージには、その項目自身の名前は入りませんが、比較の相手や条件の項目は項目名で出ます。

すべてのメッセージを項目名入りで画面の上部に出す方法は、[設定プロパティ](properties.md) をご覧ください。

## 次に読むもの

- [エラーの登録のされ方](binding-result.md)：field error と global error、順番、エラーコード
- [メッセージと項目名](messages.md)：項目名の書き場所、言語、利用者向けの言い回し
- [設定プロパティ](properties.md)：starter の3つの設定
- [REST API](rest-api.md)：`@RequestBody`、メソッドバリデーション、サービスでの検証
- アノテーション自体の使い方：ecuacion-lib リファレンスの [独自バリデーター](https://ecuacion-jp.github.io/ecuacion-lib/ja/validator/overview/)

## サンプル

- Thymeleaf の画面：[ecuacion-validation-spring-boot-starter-booking](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-booking)
- REST API：[ecuacion-validation-spring-boot-starter-order-rest](https://github.com/ecuacion-jp/ecuacion-code-snippets/tree/main/ecuacion-validation-spring-boot-starter-order-rest)
