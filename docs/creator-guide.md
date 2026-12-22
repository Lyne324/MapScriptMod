# MapScript 制作者ガイド

このガイドは、アリーナ用ミニマップ、能力マーカー、ピン、スコアボード連携をデータパック／リソースパックから制作する方向けです。Lua APIの全引数は[Lua APIリファレンス](./lua-api.md)を参照してください。

## 仕組みと役割分担

MapScriptはミニマップを操作する基盤です。エージェントの能力ルールやラウンド進行は自動では実装しません。

| 作るもの | 配置先 | 主な用途 |
|---|---|---|
| Luaスクリプト、mcfunction | サーバーのデータパック | 表示状態、マーカー、図形、イベント処理 |
| 固定ベースマップ画像・メタデータ | 各クライアントで有効なリソースパック、またはModリソース | マップ画像とMinecraft座標の対応 |
| アイコン画像 | 各クライアントで有効なリソースパック、またはModリソース | 能力・スパイク・ピン等の描画 |
| ゲーム状態・検知ルール | 自作Mod／データパック | scoreboard等から状態を読み、MapScriptへ通知 |

データパックの画像はクライアントへ自動配信されません。サーバー配布リソースパック、またはModに同梱するなど、**全クライアントで同じ画像リソースを利用可能にしてください**。

## 最小構成

Minecraft 1.20.1向けのデータパックの例です。`pack_format`は15です。

```text
arena_pack/
├── pack.mcmeta
└── data/
    └── arena/
        ├── minimap_scripts/
        │   └── round_start.lua
        └── functions/
            └── minimap/
                └── ping_here.mcfunction
```

`pack.mcmeta`:

```json
{
  "pack": {
    "pack_format": 15,
    "description": "Arena minimap scripts"
  }
}
```

データパックをワールドの`datapacks`へ入れて`/reload`し、次のように実行します。

```text
/minimap script run arena:round_start
```

LuaファイルのリソースIDは`<namespace>:<path>`です。上の例では`arena:round_start`が
`data/arena/minimap_scripts/round_start.lua`に対応します。デフォルトnamespaceの`mapscript`なら
`/minimap script run demo`のようにnamespaceを省略できます。実行者には権限レベル2以上が必要です。

スクリプト実行時の追加引数は空白区切りです。引用符による空白入り引数には対応しません。

```text
/minimap script run arena:round_start blue 42
```

```lua
local team = Minimap.getArg(1) or "blue"
local round = tonumber(Minimap.args[2]) or 1
```

## 座標・表示範囲

- アイコン、図形、画像範囲はMinecraftのワールド`x`/`z`座標を使います。高さ`y`は描画位置に使いません。
- プレイヤー位置が通常のミニマップ中心です。`Minimap.setOffset`は表示中心をずらします。
- 画像の`minX`/`maxX`/`minZ`/`maxZ`は、PNGが対応するワールド座標の端です。
- 画像上端は`minZ`、画像左端は`minX`に対応します。北を上にした画像では通常、北端の負のZを`minZ`にします。
- Minecraftのディメンション間で座標変換はしません。独自の座標系を使う場合は自作Mod／Lua側で変換してください。

## 固定ベースマップのリソースパック

俯瞰画像のメタデータはMapScript namespace固定です。`id`には小文字英数字、`_`、`-`を1〜64文字で使います。

```text
arena_resources/
└── assets/
    ├── mapscript/
    │   └── minimap/
    │       └── ascent.json
    └── arena/
        └── textures/
            └── minimap/
                └── ascent.png
```

`assets/mapscript/minimap/ascent.json`:

```json
{
  "texture": "arena:textures/minimap/ascent.png",
  "minX": -320.0,
  "maxX": 320.0,
  "minZ": -160.0,
  "maxZ": 160.0,
  "textureWidth": 1024,
  "textureHeight": 512
}
```

このJSONは`assets/mapscript/minimap/<id>.json`から読み込まれます。`texture`は任意namespaceのリソースIDで、
上の例は`assets/arena/textures/minimap/ascent.png`を参照します。`textureWidth`と`textureHeight`にはPNGの実寸を指定してください。
`maxX`は`minX`より大きく、`maxZ`は`minZ`より大きくする必要があります。
リソースパック自体もMinecraft 1.20.1用の`pack.mcmeta`（`pack_format: 15`）を含め、
各プレイヤーのリソースパック一覧で有効にしてください。

```lua
Minimap.setOverviewMap("ascent")
```

`Minimap.setOverviewBounds(minX, maxX, minZ, maxZ)`は選択中画像の座標範囲を一時的に上書きします。
画像が見つからない場合はグリッド表示になります。データパック内のPNG配信、動的地形の生成、
タイル分割はMapScriptの機能ではありません。

## アイコン画像

アイコンの`texture`には、リソースパック内PNGのリソースIDを指定します。

```text
assets/arena/textures/minimap/flash.png
```

```lua
Minimap.setIcon("flash-1", 120, -40, "ability", {
  texture = "arena:textures/minimap/flash.png",
  color = "#FFFFFF",
  scale = 1.2,
  rotation = 0,
  alpha = 1,
  visibleTo = "team:attackers"
})
```

描画は16×16のテクスチャを前提とします。透過PNGを推奨します。`color`はテクスチャにも乗算される色味です。
元画像の色を保つ場合は`#FFFFFF`を指定してください。`texture`を省略した場合は`iconKey`に応じた単色の四角マーカーになります。

## Lua API早見表

| API | 用途・重要な仕様 |
|---|---|
| `Minimap.args`, `Minimap.getArg(index)` | 実行時引数。配列は1始まり、引数は文字列 |
| `Minimap.setIcon(id,x,z,key,opts)` | アイコンを追加／同じIDを更新。`scale` 0.01–8、`rotation` ±36000度、`alpha` 0–1、`color` `#RRGGBB`または整数、`texture`、`visibleTo` |
| `Minimap.removeIcon(id)` | アイコン削除 |
| `Minimap.drawShape(id,type,points,style)` | `line`、`rect`、`circle`、`polygon`等を追加／更新。座標点は`{x=...,z=...}` |
| `Minimap.removeShape(id)` | 図形削除 |
| `Minimap.setRotationMode(target,mode[,degrees])` | `north_up`、`player_facing`、`fixed`。現状、設定は全プレイヤー共通で`target`は予約引数 |
| `Minimap.setOffset(target,dx,dz)` | 表示中心のオフセット。現状、全プレイヤー共通で`target`は予約引数 |
| `Minimap.setOverviewMap(id)` | 固定ベースマップ選択 |
| `Minimap.setOverviewBounds(minX,maxX,minZ,maxZ)` | 選択中画像の座標範囲を上書き |
| `Minimap.setVisibilityPolicy(policy)` | `client`、`force_visible`、`force_hidden` |
| `Minimap.setPlayerTracking(enabledOrMode)` | 標準「他プレイヤー」マーカーの表示モード（全員／味方のみ／非表示）を切り替え |
| `Minimap.setEntityVisibility(target,visible[,iconKey])` | プレイヤー名／UUIDまたは`team:<name>`を標準プレイヤーマーカーから隠す／表示する。全クライアント共通のルール |
| `Minimap.reset()` | アイコン、図形、ルール、全スクリプトのコールバック、共有回転／オフセット／俯瞰図／可視性設定をリセット |
| `Minimap.onTick(callback)` | 約10回/秒のサーバーコールバック |
| `Minimap.onMapClick(callback)` | 拡大／手元マップのクリックをLuaで受信 |
| `Minimap.onMapClickFunction(functionId)` | クリックをデータパック関数へ通知 |
| `Minimap.onMapHover(callback)` | 拡大／手元マップのホバー位置をLuaで受信（2tick毎・変化時のみ） |
| `Minimap.onMapHoverFunction(functionId)` | ホバー位置をデータパック関数へ通知 |
| `Minimap.onPlayerEvent(event,functionId)` | プレイヤーの参加、退出、死亡、リスポーン、ディメンション移動を関数へ通知 |

`drawShape`のstyleは`color`、`fillAlpha`、`lineAlpha`、`lineWidth`、`visibleTo`、`ttlTicks`を受け取ります。
`circle`は最初の点を中心、2点目を円周上の点として半径を決めます。`rect`は最初の2点を対角とする矩形です。
`polygon`は点列を閉じて塗りつぶします。その他のtypeは点列を結ぶ線として描画します。
アイコンと図形のどちらにも`ttlTicks`（1–72000）で自動削除を指定できます。

状態設定はサーバー全体に作用します。コールバックだけはスクリプトID別に置き換わるため、
同じスクリプトを再実行するとそのIDの古いコールバックが置き換わります。他スクリプトのコールバックは保持されます。
`Minimap.reset()`は全スクリプトのコールバックも消すため、ラウンド開始時などに注意してください。

## 表示対象と情報制御

アイコンと図形の`visibleTo`で、サーバーが受信者ごとに状態パケットを分けます。

| `visibleTo` | 対象 |
|---|---|
| 省略または`"all"` | 全員 |
| `"team:<scoreboard team名>"` | 指定Minecraft scoreboard team |
| `"player:<プレイヤー名>"` | 指定プレイヤー |
| `"player:<UUID>"` | 指定UUIDのプレイヤー |

チーム名の評価にはMinecraftのScoreboard teamを使います。ゲーム側が独自scoreboard値だけでチームを管理する場合、
Minecraft teamへ同期するか、許可対象者それぞれに`player:<UUID>`を指定してください。

敵の位置など秘匿情報では`visibleTo`を必ず限定してください。省略値は全員表示です。
MapScriptは送信前にアイコン／図形をフィルターしますが、**Minecraft本体や他Modが送るプレイヤーの位置情報までは保護しません**。
ゲーム本体で敵プレイヤーの位置同期・描画も適切に制御してください。

標準プレイヤーマーカーはクライアントが受信済みのMinecraftプレイヤー一覧から描画し、チーム別には分かれません。
敵位置の情報制御が必要なら`Minimap.setPlayerTracking(false)`にして、許可対象を指定したLua／NBTアイコンを使ってください。
`setEntityVisibility`も全体ルールであり、受信者ごとのfog-of-warにはなりません。

プレイヤー単位でミニマップ自体を隠すには管理者コマンドを使います。

```text
/minimap visibility <targets> off
/minimap visibility <targets> on
```

ミニマップの向きは管理者コマンドで全プレイヤー一括で切り替えられます。Luaの`Minimap.setRotationMode("all", ...)`と同じ設定です。

```text
/minimap rotation north_up
/minimap rotation player_facing
/minimap rotation fixed <角度>
/minimap rotation <targets> north_up
/minimap rotation <targets> player_facing
/minimap rotation <targets> fixed <角度>
/minimap rotation <targets> reset
```

セレクターを指定すると、そのプレイヤーだけに適用される上書き設定になります。`reset`で全体設定に戻ります。

`fixed`の角度は、北を上にした状態からの回転角度（度）です。

ミニマップ左上のタイトルもコマンドで変更できます。テキストコンポーネント（JSON）で色や太字などの装飾ができ、コンパクト・拡大・手元表示のすべてに反映されます。

```text
/minimap title {"text":"Ascent","color":"gold","bold":true}
/minimap title reset
/minimap title <targets> {"text":"Ascent","color":"gold","bold":true}
/minimap title <targets> reset
```

セレクターを指定すると、そのプレイヤーだけに適用される上書き設定になります。`reset`で全体設定に戻ります。

手元表示の倍率（zoom）は対象プレイヤーを指定して変更できます。拡大表示のzoomとは別に保持されます。

```text
/minimap zoom <targets> <倍率>
```

倍率は0.5〜8.0です。

この非表示はプレイヤーのログアウト時に解除されます。期限付きvisibilityは組み込みAPIではないため、
データパックのtick／schedule処理などで解除イベントを発行してください。
`force_visible`でも個別に隠されたプレイヤーは表示されません。

## DataPack bridge（NBT storage）

自作Mod／データパックは`mapscript:bridge` CommandStorageに検証済みイベントを投入できます。
ルートに整数`version:1`とcompound配列`events`を置きます。イベントはサーバー側で処理され、処理済み要素はキューから除かれます。

| `op` | 必須フィールド | 主な任意フィールド |
|---|---|---|
| `icon_set` | `id`、数値`x`,`z` | `key`,`scale`,`rotation`,`color`,`alpha`,`texture`,`visibleTo`,`ttlTicks` |
| `icon_remove` | `id` | — |
| `shape_set` | `id`,`type`,`points` | `color`,`fillAlpha`,`lineAlpha`,`lineWidth`,`visibleTo`,`ttlTicks` |
| `shape_remove` | `id` | — |
| `player_visibility` | オンライン`player`名またはUUID、byte型`visible` | — |
| `player_tracking` | byte型`enabled`、または文字列`mode`（`all`/`team`/`off`） | — |

制限と形式:

- IDは`[a-zA-Z0-9._:-]`の1〜128文字、座標は±30,000,000です。
- shape点数は2〜128、アイコンscaleは0.01〜8、alphaは0〜1、TTLは1〜72,000 tickです。
- `visibleTo`は省略時`all`、または`all`、`team:<name>`、`player:<name/uuid>`です。空文字は指定せず、省略してください。
- `color`は整数RGB値（0〜16,777,215）。アイコンでは省略可能です。Lua APIでは`#RRGGBB`文字列も使えます。
- booleanはNBT byte型（`0b`／`1b`）で指定します。
- 20 tickは通常約1秒です。TTL削除は2 tickごとの処理時に行われ、最大約0.1秒遅れることがあります。
- Modは2 tickごとに最大64件処理し、残りを最大256件保持します。1回で320件を超えるキューは末尾が破棄されます。
- TTLはアイコンのみです。図形は`shape_remove`を別途送ってください。
- Lua本体は最大1,000,000命令／75ms、tick・click callbackは1回あたり最大250,000命令／25msです。重い処理は分割してください。

プレイヤー位置にチーム限定の一時マーカーを追加するmcfunctionの例:

```mcfunction
execute unless data storage mapscript:bridge {version:1} run data modify storage mapscript:bridge version set value 1
execute unless data storage mapscript:bridge events run data modify storage mapscript:bridge events set value []
data modify storage mapscript:bridge pending set value {op:"icon_set",id:"ability_ping",key:"ability",x:0.0d,z:0.0d,visibleTo:"team:blue",ttlTicks:100}
execute store result storage mapscript:bridge pending.x double 1 run data get entity @s Pos[0] 1
execute store result storage mapscript:bridge pending.z double 1 run data get entity @s Pos[2] 1
data modify storage mapscript:bridge events append from storage mapscript:bridge pending
data remove storage mapscript:bridge pending
```

`@s`を使うため、プレイヤーを実行者として呼び出します。

```text
/execute as <player> run function arena:minimap/ping_here
```

アイコンを更新すると同じIDの表示位置が更新されます。消す場合は同じIDで`icon_remove`を送ります。
頻繁な大量更新ではキュー上限と全状態パケットの同期コストに注意し、必要なら更新頻度を下げてください。
同じIDへ同じ値を再設定しても状態変更がなければ同期されませんが、移動中の座標など値が変わる更新はパケット同期を発生させます。

### アビリティ状態を更新する設計パターン

各オブジェクトに安定したIDを割り当て、状態変化時は同じIDで`icon_set`／`shape_set`を送り、
消滅時は対応する`*_remove`を送ります。能力ごとに別のIDを毎回生成すると、古いマーカーが残り続けます。

| ゲーム内イベント | MapScript側の操作例 |
|---|---|
| 味方がピンを置く | click callback内で`Minimap.setIcon("ping-" .. event.playerUuid, event.x, event.z, "ally", {visibleTo="team:blue"})` |
| 敵を索敵した | `icon_set`で敵位置を`visibleTo:"team:blue"`にし、必要なら`ttlTicks`を設定 |
| スモークを展開／移動 | 同一smoke IDの`icon_set`または`shape_set`で位置・半径・色を更新 |
| スパイクを設置／解除 | `icon_set`／`icon_remove`で固定IDを追加／削除 |
| ウルト予告を表示／解除 | `shape_set`で円を作り、`visibleTo:"player:<UUID>"`またはteam scopeにして`shape_remove` |
| プレイヤーのミニマップを一時非表示 | `player_visibility`で隠し、ゲーム側の期限管理から`visible:1b`を送って解除 |

動的な位置はデータパック関数や自作Modが計測し、MapScript bridgeへ渡します。
`Minimap.onTick`からLuaだけでMinecraftのプレイヤー位置やscoreboard値を直接取得するAPIはありません。
scoreboard／Modが権威ある状態を決め、必要な座標・表示先だけをサーバー側から送る構成にしてください。

## クリック／プレイヤーイベント関数

### マップクリック

`Minimap.onMapClick`はLuaテーブル`event`に`x`,`z`,`button`,`playerName`,`playerUuid`,`playerTeam`,`expanded`を渡します。`expanded`は拡大表示でのクリックならtrue、手元表示ならfalseです。
クリックは拡大表示または手元表示中に限り、サーバー側で距離・座標・頻度を検査します。
現在はプレイヤーからクリック地点まで4096ブロック以内、1プレイヤーあたり75msに1回までです。
コンパクト表示にはクリック入力がありません。

データパック関数を使う場合:

```lua
Minimap.onMapClickFunction("arena:minimap/map_click")
```

実行前に`mapscript:map_click`へクリック情報が入ります。関数は権限レベル2のサーバーコマンドソースで実行され、
クリックしたプレイヤーを`@s`では参照できません。ストレージ内の`playerName`／`playerUuid`を利用してください。

### マップホバー

`Minimap.onMapHover`はLuaテーブル`event`に`x`,`z`,`playerName`,`playerUuid`,`playerTeam`,`expanded`を渡します。
拡大表示または手元表示中にカーソルがマップ上にある間、2tickごとに位置が変わったときだけ通知されます。
データパック関数版`Minimap.onMapHoverFunction(functionId)`では、実行前に`mapscript:map_hover`へ同じ内容が入ります。

### プレイヤーイベント

```lua
Minimap.onPlayerEvent("player_death", "arena:minimap/player_event")
```

対応typeは`player_join`、`player_leave`、`player_death`、`player_respawn`、`player_dimension_change`です。
`mapscript:player_event`には`event`,`playerName`,`playerUuid`,`playerTeam`,`dimension`,`x`,`y`,`z`が入り、
ディメンション移動では`fromDimension`,`toDimension`も入ります。
関数はサーバー権限レベル2で実行されます。`@s`に依存せずstorageからイベント対象を特定してください。

## 動作確認とトラブルシューティング

```text
/reload
/minimap script run arena:round_start
/minimap debug
/data get storage mapscript:bridge
/data get storage mapscript:map_click
/data get storage mapscript:player_event
```

- `Script not found`: `data/<namespace>/minimap_scripts/<path>.lua`と実行IDのnamespace／pathを確認します。
- ベースマップがグリッドのまま: 有効な**クライアント**リソースパックにJSONとPNGがあるか、resource IDとPNG実寸が一致するか確認します。
- アイコン画像が単色／欠けて見える: texture resource ID、16×16寸法、`color`のtintを確認します。
- マーカーが見えない: ワールド座標、表示範囲、`visibleTo`と実Minecraft scoreboard team名、クライアント側リソースを確認します。
- bridgeが反映されない: `version`が整数1、`events`がcompound list、NBT数値・byte型が正しいか、キュー上限を超えていないか確認します。
- 実行時エラー: サーバーログを確認します。Luaスクリプトには命令数／実行時間上限があり、`io`,`os`,`debug`,`package`,`require`,`dofile`,`loadfile`は使用できません。

同梱例は`data/mapscript/minimap_scripts/`と`data/mapscript/functions/minimap/`にあります。
一人でできる確認手順は[Lua APIリファレンス](./lua-api.md)の「ゲーム内テスト（1人で実施）」節を参照してください。
