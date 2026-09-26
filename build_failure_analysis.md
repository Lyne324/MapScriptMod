# ビルド失敗の解析と改善指示（jarJarのバージョン指定エラー）

## 1. 発生している問題

`./gradlew clean build --no-daemon` の実行時、`:jarJar` タスクの依存解決段階で毎回失敗している。

```
* What went wrong:
Could not determine the dependencies of task ':jarJar'.
> The given version specification is invalid: 3.0.1. If you used gradle based range versioning like 2.+, convert this to a maven compatible format: [2.0,3.0).
```

## 2. 原因

ForgeGradleの`jarJar`（依存ライブラリをMod jarに同梱する仕組み）は、`version`フィールドに**Mavenのバージョン範囲構文**（例：`[3.0,4.0)`、`[3.0.1,3.0.2)`）を要求する。単一の固定バージョン文字列（例：`3.0.1`）をそのまま渡すと、今回のエラーになる。

おそらく`build.gradle`内で、LuaJ（`org.luaj:luaj-jse`）などの依存を`jarJar`ブロックに追加する際、通常の依存指定と同じ感覚で

```groovy
jarJar(implementation('org.luaj:luaj-jse:3.0.1'))
```

のように**固定バージョンをそのまま**書いてしまっている。これが「毎回同じ理由で失敗する」根本原因。ビルド前に依存を1つ追加・変更するたびに同じ罠を踏んでいる可能性が高い。

## 3. 修正方法（2案）

### 案A：range指定＋pinで固定バージョンを明示する（jarJarを使い続ける場合）

```groovy
dependencies {
    implementation 'org.luaj:luaj-jse:3.0.1'

    jarJar('org.luaj:luaj-jse:[3.0.1,3.0.2)') {
        jarJar.pin(it, '3.0.1')
    }
}
```

- `jarJar(...)`側の第1引数はrange（実行時にどのバージョン範囲を許容するか）
- `jarJar.pin(it, 'x.y.z')`で実際に同梱する固定バージョンを指定

### 案B：jarJarをやめてshadowプラグインで同梱する

jarJarのrange構文は間違えやすく、今後も同種のエラーを繰り返しやすい。単に「依存をjarに含めたいだけ」であれば、`com.github.johnrengelman.shadow`（Shadowプラグイン）で同梱する方がシンプルで、range構文の制約自体が存在しない。プロジェクトの規模的にはこちらへの切り替えも検討価値あり。

## 4. Agentに伝える改善点（再発防止）

- **jarJarの`version`フィールドは常にrange構文（`[x,y)`）で書く**というルールを徹底すること。固定バージョン文字列をそのまま渡すのは禁止パターンとして明示的に覚えておくこと。
- 新しい依存をjarJar経由で追加・変更した際は、コミット前に`build.gradle`の該当箇所を見直し、「rangeになっているか」「pinで固定バージョンを指定しているか」の2点を自己チェックすること。
- **実行環境にJavaランタイムがなくローカルビルド検証ができない**ため、ビルド可否の確認は必ず人間（Lyne）側の`./gradlew clean build`実行結果を待つ運用になる。そのぶん、Gradle設定ファイルを変更する際は通常より慎重にセルフレビューし、今回のような既知の落とし穴（jarJarのバージョン範囲、Forge/Mixinのマッピングバージョン不整合など）に該当しないか事前に確認してから提出すること。
- 依存を追加するたびに何度も同じ失敗を繰り返さないよう、一度指摘された失敗パターンは以後のコード生成時に恒常的なチェック項目として扱うこと。
