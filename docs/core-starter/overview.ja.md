# 概要

`ecuacion-core-spring-boot-starter` は、依存に足すだけで、
[ecuacion-lib](https://ecuacion-jp.github.io/ecuacion-lib/ja/) が Spring Boot の設定を読むようにする starter です。

ecuacion-lib は Spring に依存せず、`application.properties` やメッセージファイルを自分で読みます。
この starter は、それらを Spring Boot の設定とつなぎます。

`ecuacion-validation-spring-boot-starter` はこの starter を含んでいるため、
[Validation Starter](../validation-starter/overview.md) を使う場合は、足す必要はありません。

## 何をするか

### application.properties の設定

ecuacion-lib の設定（`jp.ecuacion.lib.core.item-name.list-index-base` など）を、Spring の `Environment` から読みます。

starter がない場合、ecuacion-lib はクラスパス上の `application.properties` を自分で読みます。
そのため、Spring Boot が対応する次のような方法で指定した設定は反映されません。

- jar の横に置いた `config/application.properties`
- 環境変数やコマンドライン引数
- プロファイル（`application-xxx.properties`）

starter があれば、Spring Boot の設定と同じく、これらのどの方法でも指定できます。

### spring.messages.basename のメッセージファイル

ecuacion-lib は、項目名やメッセージを、Spring の `MessageSource` を通さず、
`messages.properties` や `item_names.properties` から自分で読みます。
starter は起動時に `spring.messages.basename`（既定は `messages`）のベース名を ecuacion-lib に登録するため、
アプリのメッセージファイルは、名前にかかわらず ecuacion-lib からも読まれます。

```properties
spring.messages.basename=messages,i18n/app-messages
```

- ecuacion-lib の命名規則に沿ったベース名（クラスパス直下の `messages_xxx`、`item_names_xxx`、`enum_names_xxx`、
  `messages_with_item_names_xxx`）は、同じ postfix のほかのファイル（`item_names_xxx.properties` など）と一緒に読まれます。
- それ以外（`i18n/app-messages` など）は、`messages.properties` と同じ扱いで読まれます。

同じキーが複数のファイル（クラスパス直下の `messages.properties` を含む）にあると、エラーになります。
ファイルの読まれ方は、ecuacion-lib リファレンスの
[ロード動作・詳細設定](https://ecuacion-jp.github.io/ecuacion-lib/ja/properties-file-util/loading-rules/) をご覧ください。

## 導入

`pom.xml` に依存を足します。

```xml
<dependency>
    <groupId>jp.ecuacion.splib</groupId>
    <artifactId>ecuacion-core-spring-boot-starter</artifactId>
    <!-- 最新のリリース版を指定。ecuacion-splib-parent を BOM として import している場合は省略可 -->
    <version>(version)</version>
</dependency>
```

`ecuacion-lib-core` と `spring-boot-starter` は、この依存から一緒に入ります。

!!! note "ecuacion-splib-core"
    starter の機能を実装している `ecuacion-splib-core` も一緒に入ります。
    starter の公開 API は、このリファレンスに書かれている機能です。
    `ecuacion-splib-core` のそれ以外のクラスはプレリリースで、今後変わる可能性があります。
