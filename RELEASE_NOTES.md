MapScript $TAG です。

Minecraft 1.20.1 / Forge 47.4.0 向けの、Luaスクリプトで操作できるアリーナ用ミニマップModです。

## 変更点

- アイコン `scale` の下限を0.1から0.01に下げました。Luaとデータパックの両方で、より小さいアイコンを指定できます（#9）。

## 主な機能

- 画面右上の常時表示ミニマップ（Mキーで表示切り替え、Nキーでコンパクト／拡大表示切り替え）
- Luaからアイコン、図形、回転モード、オフセット、表示状態を操作
- 拡大表示中のマップクリックをLuaの `Minimap.onMapClick` で受け取り
- リソースパックの固定俯瞰画像に対応し、アリーナごとに画像とワールド範囲を切り替え可能
- データパック内のLuaスクリプトを `/minimap script run <script_id>` で実行
- 表示対象をチームやプレイヤー単位で絞り込み可能

## 導入方法

1. Minecraft 1.20.1 と Forge 47.4.0 以降を用意してください。
2. `mapscript-$VERSION.jar` を `mods` フォルダに入れてください。
3. 同梱のデモは、権限レベル2以上で `/minimap script run demo` を実行すると確認できます。

詳しい使い方はリポジトリの README と `docs/creator-guide.md`、`docs/lua-api.md` を参照してください。
