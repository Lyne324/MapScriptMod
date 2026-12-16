
MapScript
=========

Minecraft 1.20.1 Forge 47.4.0向けの、Luaスクリプトで操作できるアリーナ用ミニマップModです。

MVP
---

* 画面右上の常時表示ミニマップ（グリッドベース）
* `M` キーで表示を切り替え
* `N` キーでコンパクト表示と拡大表示を切り替え（拡大表示中はマウスホイールでズーム）
* 拡大表示中は画面上の操作ヒントから縮小、非表示、ズームリセットを確認
* Luaからミニマップ表示をクライアント任せ、強制表示、強制非表示に設定
* `/minimap handheld <targets> [on|off|toggle]` で指定したプレイヤーに、
  経験値バーの少し上に画面幅・高さの小さい方の約50%サイズで手元表示を切り替え（権限レベル2以上）
* プレイヤー実行時は従来どおり `/minimap handheld [on|off|toggle]` も利用可能
* 手元表示中もカーソルを自由に動かしてマップ内をクリック可能（マップ外の入力は通常どおり）
* 拡大表示中のマップクリックをLuaの`Minimap.onMapClick`で受け取り
* Luaからアイコン、図形、回転モード、オフセットを操作
* `/minimap reset` またはLuaの `Minimap.reset()` でマップ状態を初期化
* Lua実行（本体・コールバック）には命令数/実行時間の上限があり、無限ループを自動中断
* 変更のないLua状態更新では再同期せず、サーバーTickごとのコールバック一覧コピーも行わない
* リソースパックの固定俯瞰画像に対応（画像未配置時はグリッド表示）
* `Minimap.setOverviewMap(id)`でアリーナごとの画像とワールド範囲を切り替え
* `Minimap.setOverviewBounds(minX, maxX, minZ, maxZ)`で俯瞰画像の対応範囲とアスペクト比を変更
* Mods画面のMapScript設定から、位置、各表示モードのサイズ、背景・枠線の透明度を変更（クライアントごとに保存）
* `visibleTo = "team:<scoreboard team>"` または
  `visibleTo = "player:<name or uuid>"` で表示対象を絞り込み
* `/minimap visibility <targets> on|off` とscoreboardからのデータパック関数呼び出しで、
  プレイヤーごとのミニマップ表示を制御
* `/minimap player-markers on|off` またはLua APIで標準プレイヤーマーカーを全体制御
* `mapscript:bridge` CommandStorageの検証済みNBTイベントキューからデータパックでアイコン・図形・表示状態を更新
* データパックの `data/<namespace>/minimap_scripts/*.lua` を
  `/minimap script run <script_id>` で実行

同梱の `demo` スクリプトは `/minimap script run demo` で実行できます。
スクリプト実行権限にはレベル2以上が必要です。
手元表示はカーソルを解放せず、拡大表示やクリック入力とは競合しません。
`demo` のマーカーはワールド座標 `(0, 0)` 周辺に配置されるため、表示確認時は
`/tp @s 0 ~ 0` などで対象地点の近くへ移動してください。

制作者向けのデータパック／リソースパック構成、導入、NBT bridge、Lua API早見表は
[docs/creator-guide.md](docs/creator-guide.md)を参照してください。
Lua APIの全引数とゲーム内確認手順は [docs/lua-api.md](docs/lua-api.md) を参照してください。
1人で実施できるゲーム内テスト手順も同ドキュメントの「ゲーム内テスト（1人で実施）」にまとめています。
動作確認時は `logs/latest.log` で `Loading MapScript Lua script`、
`Executed MapScript Lua script`、`Received MapScript state packet`、
`MapScript overlay rendering` を確認できます。
アリーナ別俯瞰画像は、`/tp @s 0 ~ 0`の後に
`/minimap script run mapscript:overview_arena_green`と
`/minimap script run mapscript:overview_arena_blue`を順に実行して確認できます。
緑の正方形から青い横長画像に変わり、プレイヤーマーカーが中央に残ることを確認してください。
コンパクト、拡大（`N`）、手元（`/minimap handheld on`）の各表示でも、
画像がミニマップ枠の外へ出ないことを確認してください。手元表示を終えるには
`/minimap handheld off`を実行します。
`/minimap script run mapscript:overview_custom_bounds`では緑の画像が小さい横長表示になり、
Luaで指定したワールド範囲の上書きを確認できます。
ログには選択したマップIDと画像範囲が`Loaded MapScript overview map`として出力されます。
クリック座標の回帰確認は、`/tp @s 0 ~ 0`の後に
`/minimap script run mapscript:click_regression`を実行し、
拡大表示（`N`）で青いマップ上の黄色い菱形の頂点をクリックしてください。
クリック位置に赤い応答マーカーが重なり、コンソールに出る座標が各頂点
（北48,-96、東112,-32、南48,32、西-16,-32）から
2〜3ブロック以内であることを確認します。
拡大中にズームの最小・最大、手元表示（`/minimap handheld on`）も試し、
回転・オフセットを含めて同じ精度で応答することを確認してください。
データパック関数連携は`/minimap script run mapscript:click_datapack_test`を実行し、
拡大表示中にマップをクリックしてください。チャットにクリック座標、プレイヤー名、ボタン番号が表示され、
`/data get storage mapscript:map_click`でも同じイベント内容を確認できます。
scoreboardによる個別非表示は、データパックに`minimap_hidden` dummy objectiveを作成して各プレイヤーへ0を設定し、
非表示にする対象を1以上にしてから`/function mapscript:minimap/visibility_from_score`を実行します。
0へ戻して同じ関数を実行すると再表示されます。storageキューへのアイコン登録は
`/execute as <player> run function mapscript:minimap/ping_here`で試せます。
同梱例は`/minimap player-markers off`で標準プレイヤーマーカーを停止し、
`/minimap player-markers on`で戻せます。データパックイベント形式と制限は
[docs/lua-api.md](docs/lua-api.md)を参照してください。
クリック確認は、拡大表示（`N`）にしてマップ内をクリックし、登録した
`Minimap.onMapClick(function(event) ... end)`から`event.x`、`event.z`、
`event.button`、`event.playerName`、`event.playerUuid`を確認してください。
表示状態の回帰確認は、拡大表示中に`M`で非表示にするとコンパクト状態に戻り、
マウス操作が通常状態へ戻ることを確認します。次に
`/minimap script run mapscript:visibility_force_on`を実行し、`M`を押しても表示が維持されること、
`/minimap script run mapscript:visibility_force_off`では`M`を押しても非表示のままであることを確認してください。
`/minimap script run mapscript:visibility_client`でクライアント制御へ戻せます。
`M`、`N`、ズームリセットキーはチャットや設定画面が開いている間はモードを変更しません。
拡大表示のズーム確認では、マウスホイールで最小0.5倍・最大4倍まで変更し、
画面上の操作ヒントを確認してください。`R`キーで1.0倍へ戻り、`N`キーで閉じて再度開いたときは
最後に選んだ倍率が維持されることを確認します（キー割り当ては操作設定から変更できます）。
クライアントUI設定はMods画面からMapScriptの設定を開いて確認します。アンカーを5種類切り替え、
解像度を変えて位置が保たれること、コンパクト・拡大・手元表示のサイズ、背景と枠線の透明度、
枠線のオン/オフが即時に反映されることを確認してください。ゲームを再起動して設定が維持されることも
確認してください。これらの表示設定はクライアント設定として保存され、サーバー状態の同期対象にはなりません。
線描画品質は`/tp @s 0 ~ 0`の後に`/minimap script run mapscript:line_quality_test`を実行し、
拡大表示（`N`）で細い斜線、太い斜線、折れ線を確認してください。ズームを変えながらゆっくり移動し、
線のギザつきとマーカー・図形のピクセル単位の跳ねが軽減され、描画負荷が急増しないことを確認します。
通常プレイ時は「ブロック地形を描画」をオフ（既定値）のままにしてください。オンにすると屋内判定とブロック色サンプリングが有効になり、描画負荷が増える場合があります。
天井透過はクライアント設定で有効にし、石の床（Y=63）と天井（Y=67）を持つ部屋を
`/fill -8 63 -8 8 63 8 minecraft:stone`、`/fill -8 67 -8 8 67 8 minecraft:stone`で作成します。
`/tp @s 0 64 0`の後に`/minimap script run mapscript:ceiling_transparency_test`を実行し、
屋根の下で拡大表示・ズームインしてください。ブロック色のサンプル表示へ切り替わり、
黄色い部屋の輪郭が見えること、屋外へ出ると俯瞰画像へ戻ることを確認します。
この屋内表示は粗い場合があるため、通常のマップ表示では無効のまま利用できます。
「屋内ブロック地形を描画」をオフ、「固定俯瞰画像を描画」をオンにすると、
低品質な屋内ブロック地形を出さずに固定画像を表示できることを確認します。
「固定俯瞰画像を描画」だけをオフにすると画像がグリッドへ切り替わり、
アイコンや図形は残ることを確認します。ブロック地形は既定でオフにし、品質確認時だけ任意でオンにしてください。
「屋内で天井を透過」をオフにした場合は、ブロック地形が有効でも屋内で固定俯瞰画像を表示します。
図形描画の確認は`/minimap script run testmap:shape_test`を実行し、
線、矩形、塗りつぶしポリゴン、円、透明度、線幅を確認してください。
開発環境では `./gradlew runClient`、コード変更後は `./gradlew build` または
利用可能なJava環境で `./gradlew compileJava` を実行します。

開発
----

`./gradlew build` でビルドできます。生成物は `build/libs/mapscript-<version>.jar` です。

Forge MDK source installation information
-------------------------------------------
This code follows the Minecraft Forge installation methodology. It will apply
some small patches to the vanilla MCP source code, giving you and it access 
to some of the data and functions you need to build a successful mod.

Note also that the patches are built against "un-renamed" MCP source code (aka
SRG Names) - this means that you will not be able to read them directly against
normal code.

Setup Process:
==============================

Step 1: Open your command-line and browse to the folder where you extracted the zip file.

Step 2: You're left with a choice.
If you prefer to use Eclipse:
1. Run the following command: `./gradlew genEclipseRuns`
2. Open Eclipse, Import > Existing Gradle Project > Select Folder 
   or run `gradlew eclipse` to generate the project.

If you prefer to use IntelliJ:
1. Open IDEA, and import project.
2. Select your build.gradle file and have it import.
3. Run the following command: `./gradlew genIntellijRuns`
4. Refresh the Gradle Project in IDEA if required.

If at any point you are missing libraries in your IDE, or you've run into problems you can 
run `gradlew --refresh-dependencies` to refresh the local cache. `gradlew clean` to reset everything 
(this does not affect your code) and then start the process again.

Mapping Names:
=============================
By default, the MDK is configured to use the official mapping names from Mojang for methods and fields 
in the Minecraft codebase. These names are covered by a specific license. All modders should be aware of this
license, if you do not agree with it you can change your mapping names to other crowdsourced names in your 
build.gradle. For the latest license text, refer to the mapping file itself, or the reference copy here:
https://github.com/MinecraftForge/MCPConfig/blob/master/Mojang.md

Additional Resources: 
=========================
Community Documentation: https://docs.minecraftforge.net/en/1.20.1/gettingstarted/
LexManos' Install Video: https://youtu.be/8VEdtQLuLO0
Forge Forums: https://forums.minecraftforge.net/
Forge Discord: https://discord.minecraftforge.net/
