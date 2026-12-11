# メッセージと項目名

エラーのメッセージは、ecuacion-lib が、項目名入りで、リクエストのロケールに合わせて組み立てます。

## 項目名

項目名は、Spring Boot がいつも読み込むメッセージファイル（既定では `messages.properties`。`spring.messages.basename` で指定した場合はそのファイル）に書きます。
キーは「クラス名（先頭小文字）.フィールド名」です。

```properties
bookingForm.guestName=宿泊者名
bookingForm.checkIn=チェックイン日
bookingForm.checkOut=チェックアウト日
```

このキーは、Spring 標準の validator がメッセージの項目名（`{0}`）を探すときのキーと同じです。
また、項目のラベルを `th:text="#{bookingForm.checkIn}"` と書けば、ラベルとメッセージ中の項目名を1つのキーで管理できます。

子の bean や `List` の中では、キーのクラス名の部分が、そこに至るフィールドの名前になります。

```java
public record OrderRequest(@Valid Address shippingAddress, @Valid List<OrderLine> lines) {}
```

```properties
shippingAddress.postalCode=郵便番号
lines.productCode=商品コード
```

そのため、同じクラスでも場所ごとに別の名前を付けられます。
クラス単位で1つの名前にしたい場合は、`@ItemNameKeyClass` を使います。
詳しくは、ecuacion-lib リファレンスの [ItemNameKey](https://ecuacion-jp.github.io/ecuacion-lib/ja/item/item-name-key/) をご覧ください。

!!! note "item_names.properties"
    項目名をメッセージと分けて管理したい場合は、`item_names.properties` に書くこともできます。
    ecuacion-lib は `item_names.properties` を先に探し、見つからなければ `messages.properties` を探します。
    ecuacion-lib リファレンスの [ロード動作・詳細設定](https://ecuacion-jp.github.io/ecuacion-lib/ja/properties-file-util/loading-rules/) をご覧ください。

!!! note "spring.messages.basename"
    ecuacion-lib は、Spring の `MessageSource` を通さず、メッセージファイルを自分で読みます。
    この starter に含まれる [Core Starter](../core-starter/overview.md) が、起動時に `spring.messages.basename` のベース名を ecuacion-lib に登録するため、
    `i18n/app-messages` のような名前のファイルも、`messages.properties` と同じ扱いで ecuacion-lib から読まれます。
    同じキーが複数のファイル（クラスパス直下の `messages.properties` を含む）にあると、エラーになります。

## 言語

メッセージは、リクエストのロケール（`LocaleContextHolder`）で組み立てます。
ロケールは Spring の `LocaleResolver` が決めます（既定では `Accept-Language` ヘッダー）。設定は不要です。

ecuacion-lib-validation のメッセージは36言語分が同梱されているため、項目名の翻訳を足すだけで済みます。

```properties
# messages.properties
bookingForm.checkIn=Check-in date
bookingForm.checkOut=Check-out date
```

!!! warning "fallback-to-system-locale"
    Spring Boot の `MessageSource` は、リクエストのロケール用の `messages_xx.properties` がないと、
    既定の `messages.properties` より先に、JVM のロケールのファイル（日本語の環境なら `messages_ja.properties`）を使います。
    そのため、たとえば日本語の環境で英語のリクエストを受けると、ラベルだけ日本語になります。
    常に `messages.properties` を使うには、次のように指定します。

    ```properties
    spring.messages.fallback-to-system-locale=false
    ```

## 利用者向けの言い回し

標準のメッセージは、Hibernate Validator の標準メッセージと同じ書きぶり（「空要素は許可されていません」など）です。
アプリの利用者向けの言い回しにしたい場合は、`ecuacion-lib-validation-business-messages` を依存に足します。

```xml
<dependency>
    <groupId>jp.ecuacion.lib</groupId>
    <artifactId>ecuacion-lib-validation-business-messages</artifactId>
    <version>(version)</version>
</dependency>
```

個々のメッセージを変えたい場合は、アプリの `messages.properties` で上書きできます。
ecuacion-lib リファレンスの [ecuacion-lib-validation-business-messages](https://ecuacion-jp.github.io/ecuacion-lib/ja/#ecuacion-lib-validation-business-messages) をご覧ください。

特定の項目のエラーのメッセージだけを変えたい場合は、Spring の [エラーコード](binding-result.md#エラーコード) も使えます。
