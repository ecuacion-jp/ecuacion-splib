# 設定プロパティ

starter には、`application.properties` で指定する次の設定があります。

| キー | 既定値 | 説明 |
| --- | --- | --- |
| `jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors` | `false` | field error のメッセージを、項目名入りで global error にも追加する |
| `jp.ecuacion.splib.core.validation.error-order` | `declaration` | エラーの順番（`declaration` または `none`） |
| `jp.ecuacion.splib.core.validation.show-item-name-path` | `false` | global error のメッセージ中の項目名を、パスの項目名付きで出す |

これらの設定は、Spring Boot が対応するどの方法（環境変数・コマンドライン引数など）でも指定できます。
`application.properties` に書く ecuacion-lib の設定（`jp.ecuacion.lib.core.item-name.list-index-base` など）も同様です。
この starter に含まれる [Core Starter](../core-starter/overview.md) が、ecuacion-lib にそれらの値を Spring の `Environment` から読ませるためです。

## add-field-error-messages-to-global-errors

```properties
jp.ecuacion.splib.core.validation.add-field-error-messages-to-global-errors=true
```

`true` にすると、項目に紐づく違反が、field error だけでなく global error としても登録され、
すべてのメッセージを画面の上部に出せるようになります。
global error は項目から離れた場所に出すため、メッセージに項目名が入ります。

```text
「宿泊者名」に空要素は許可されていません。
「チェックイン日」は「チェックアウト日」より小さな値にしてください。
「会社名」は、「法人予約」がtrueの場合は空欄以外にしてください。
```

field error はそのまま残るため、画面の上部と各項目の横の両方にメッセージを出せます。
どの項目にも紐づかない違反は、この設定に関係なく、常に global error として登録されます。

## error-order

```properties
jp.ecuacion.splib.core.validation.error-order=none
```

| 値 | 順番 |
| --- | --- |
| `declaration`（既定） | エラーが紐づくフィールドの宣言順。子の bean・`List`・`Map` もたどる（`address.zipCode`・`rooms[0].type` など）。どのフィールドにも紐づかないエラーは最後 |
| `none` | Jakarta Validation が違反を返した順（Spring 標準の validator と同じ）。入力値やロケールによって変わることがある |

[エラーの順番](binding-result.md#エラーの順番) もご覧ください。

## show-item-name-path

```properties
jp.ecuacion.splib.core.validation.show-item-name-path=true
```

`true` にすると、global error のメッセージ中の項目名が、パスの項目名付きで出ます。

```text
「配送先住所」の「郵便番号」に空要素は許可されていません。
「注文明細」の2番目の要素の「商品コード」に空要素は許可されていません。
```

子の bean や `List`（REST API のリクエストボディなど）で、項目名だけではどの要素のエラーか分からない場合に便利です。
すべてのエラーのメッセージを得るには、`add-field-error-messages-to-global-errors=true` と合わせて使います。

field error のメッセージには適用されません。項目の横に出すうえ、メッセージ中の他の項目（条件の項目など）は
たいてい同じ bean にあるためです。

List の要素の番号は1始まりです（`lines[1]` は「2番目の要素」）。メッセージは利用者が読むためです。
一方、field error のパス（`lines[1]`）は0始まりの添字です。
添字のまま表示したい場合（「indexが1の要素」）は、`jp.ecuacion.lib.core.item-name.list-index-base=0` を指定します。
ecuacion-lib リファレンスの [List の要素の番号](https://ecuacion-jp.github.io/ecuacion-lib/ja/messaging/collection-item-name/#list-の要素の番号) をご覧ください。

パスのつなぎ方は言語ごとの言い回しに従います。
ecuacion-lib リファレンスの [itemNamePath](https://ecuacion-jp.github.io/ecuacion-lib/ja/messaging/item-name-path/) をご覧ください。
