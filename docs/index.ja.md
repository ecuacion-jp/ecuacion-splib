# ecuacion-splib リファレンス

業務アプリ向けの Spring Boot ベースのライブラリ群である ecuacion-splib（モジュール名：`ecuacion-splib-xxx`）と、
同じリポジトリからリリースしている `ecuacion-validation-spring-boot-starter` のリファレンスです。

## 内容

| モジュール | 状態 | ドキュメント |
| --- | --- | --- |
| `ecuacion-validation-spring-boot-starter` | 正式版 | 本サイトの [Validation Starter](validation-starter/overview.md) |
| `ecuacion-splib-xxx`（core, web, rest, batch など） | プレリリース | [ecuacion-references-splib](https://references.ecuacion.jp/ecuacion-references-splib/public/showMarkdown/page?id=home)（今後本サイトへ移設予定） |

## ecuacion-validation-spring-boot-starter

依存に足すだけで、[ecuacion-lib-validation](https://ecuacion-jp.github.io/ecuacion-lib/ja/) の
バリデーターとメッセージを、Spring の `@Valid` のまま使えるようにする Spring Boot starter です。

- 「チェックイン日 < チェックアウト日」のような項目間のチェックをアノテーションで書け、そのエラーが正しい項目の横に出ます。
- メッセージに項目名が入り、リクエストの言語で出ます。

ecuacion-splib の他のモジュールには依存しないため、どの Spring Boot アプリでも使えます。
まずは [概要](validation-starter/overview.md) をご覧ください。

## 動作環境

- JDK 21 以上
- Spring Boot 4

## リンク

- GitHub: <https://github.com/ecuacion-jp/ecuacion-splib>
- Javadoc: <https://javadoc.io/doc/jp.ecuacion.splib/>
- ecuacion-lib リファレンス: <https://ecuacion-jp.github.io/ecuacion-lib/ja/>
