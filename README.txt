
MapScript
=========

Minecraft 1.20.1 Forge 47.4.0向けの、Luaスクリプトで操作できるアリーナ用ミニマップModです。

MVP
---

* 画面右上の常時表示ミニマップ（グリッドベース）
* `M` キーで表示を切り替え
* `N` キーでコンパクト表示と拡大表示を切り替え（拡大表示中はマウスホイールでズーム）
* 拡大表示中のマップクリックをLuaの`Minimap.onMapClick`で受け取り
* Luaからアイコン、図形、回転モード、オフセットを操作
* `visibleTo = "team:<scoreboard team>"` または
  `visibleTo = "player:<name or uuid>"` で表示対象を絞り込み
* データパックの `data/<namespace>/minimap_scripts/*.lua` を
  `/minimap script run <script_id>` で実行

同梱の `demo` スクリプトは `/minimap script run demo` で実行できます。
スクリプト実行権限にはレベル2以上が必要です。
`demo` のマーカーはワールド座標 `(0, 0)` 周辺に配置されるため、表示確認時は
`/tp @s 0 ~ 0` などで対象地点の近くへ移動してください。

Lua APIの詳細は [docs/lua-api.md](docs/lua-api.md) を参照してください。
動作確認時は `logs/latest.log` で `Loading MapScript Lua script`、
`Executed MapScript Lua script`、`Received MapScript state packet`、
`MapScript overlay rendering` を確認できます。
クリック確認は、拡大表示（`N`）にしてマップ内をクリックし、登録した
`Minimap.onMapClick(function(event) ... end)`から`event.x`、`event.z`、
`event.button`、`event.playerName`、`event.playerUuid`を確認してください。
開発環境では `./gradlew runClient`、コード変更後は `./gradlew build` または
利用可能なJava環境で `./gradlew compileJava` を実行します。

開発
----

`./gradlew build` でビルドできます。生成物は `build/libs/mapscript-1.0.0.jar` です。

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
