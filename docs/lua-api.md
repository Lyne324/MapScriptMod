# MapScript Lua API

このページでは、MapScriptのサーバーサイドLuaスクリプトの配置方法、実行方法、公開APIを説明します。
データパック／リソースパックの導入構成、画像の作成、NBT bridgeの仕様を含む制作全体の手順は
[制作者ガイド](./creator-guide.md)を参照してください。

## 前提

- Minecraft 1.20.1
- Forge 47.4.0
- スクリプトはサーバー側で実行されます。
- スクリプト実行には権限レベル2以上が必要です。
- 座標はMinecraftワールドの`x`・`z`座標です。`y`座標は現在使用しません。

## スクリプトの配置

データパックまたはModのリソースとして、次の場所にLuaファイルを配置します。

```text
data/<namespace>/minimap_scripts/<script_id>.lua
```

例えば、`namespace`が`arena`、スクリプトIDが`round_start`の場合は次の場所です。

```text
data/arena/minimap_scripts/round_start.lua
```

## スクリプトの実行

デフォルトのnamespace（`mapscript`）を使う場合:

```text
/minimap script run round_start
```

別namespaceを指定する場合:

```text
/minimap script run arena:round_start
```

`<script_id>`には空白を含まない文字列を指定できます。namespaceとIDの区切りには`:`を使います。

スクリプトは実行時に読み込まれます。データパックを更新した場合は、必要に応じて`/reload`を実行してからスクリプトを実行してください。

追加引数は空白区切りで渡し、Luaの`Minimap.args`（1始まりの配列）または
`Minimap.getArg(index)`から文字列として取得できます。範囲外の`getArg`は`nil`を返します。

```text
/minimap script run arena:round_start blue Alice
```

```lua
local team = Minimap.getArg(1) or "blue"
local player = Minimap.args[2]
```

## 表示範囲

アイコンと図形には`visibleTo`を指定できます。

| 値 | 表示対象 |
|---|---|
| 省略、Lua APIの`""`、`"all"` | 全プレイヤー |
| `"team:<team_name>"` | 指定したScoreboardチームのプレイヤー |
| `"player:<name>"` | 指定したプレイヤー名のプレイヤー |
| `"player:<uuid>"` | 指定したUUIDのプレイヤー |

例:

```lua
Minimap.setIcon("attacker-spike", 120, -40, "spike", {
  visibleTo = "team:attacker"
})
```

未知の形式の`visibleTo`は表示されません。

## 手元表示

手元表示は、管理者がプレイヤーセレクターで対象を指定して切り替えます。

```text
/minimap handheld <targets>
/minimap handheld <targets> on
/minimap handheld <targets> off
/minimap handheld <targets> toggle
```

例えば、全プレイヤーを有効にする場合は`/minimap handheld @a on`、
最も近いプレイヤーだけを無効にする場合は`/minimap handheld @p off`です。
プレイヤー自身が実行する場合は、対象指定なしの
`/minimap handheld [on|off|toggle]`も利用できます。

手元表示は画面の小さい方の寸法の約50%で、経験値バーの少し上に表示されます。
`setOffset`で表示中心を変更した場合は、プレイヤーマーカーも中心からずれて表示されます。
手元表示中もカーソルが自由になり、マップ内のクリックが`onMapClick`へ送信されます。
マップ外のクリックは通常のゲーム入力として扱われます。

## データパックからの状態制御

管理者権限のデータパック関数から、scoreboard条件でプレイヤーごとのミニマップ表示を切り替えられます。

```text
/scoreboard objectives add minimap_hidden dummy
/execute as @a run scoreboard players set @s minimap_hidden 0
/execute as @a[scores={minimap_hidden=1..}] run minimap visibility @s off
/execute as @a[scores={minimap_hidden=0}] run minimap visibility @s on
```

目的のプレイヤーに`minimap_hidden`を1以上設定すると非表示、0に戻すと表示されます。
`/minimap visibility <targets> on|off`は対象プレイヤーだけに適用されます。
状態はプレイヤーのログアウト時に解除されます。Luaの全体表示ポリシーが`force_visible`でも、
この個別非表示は優先されます。

通常の追跡プレイヤーマーカーを全体で停止するには、次を使います。

```text
/minimap player-markers off
/minimap player-markers team
/minimap player-markers on
```

この設定はLuaの`Minimap.setPlayerTracking(enabled)`でも変更できます。`team`では同じスコアボードチームの味方だけが表示され、チーム未所属のプレイヤーは表示されません。Luaでは`Minimap.setPlayerTracking("team")`（`"all"`/`"off"`も可）です。
これは通常のプレイヤー追跡マーカーだけを止め、Lua／データパックが追加したアイコンは変更しません。
敵位置を扱う場合は標準追跡を止め、宛先を制限したアイコンだけをサーバーから配信してください。
サーバーはstate packetを生成する前に、受信者ごとに`visibleTo`を評価し、許可されたアイコン・図形・
エンティティ表示ルールのみをパケットへ含めます。したがって`team:red`のアイコン座標は他チーム向け
パケットには含まれません。標準追跡はクライアントのMinecraftプレイヤー一覧から描画するため、
この設定自体は個別の敵に対するfog-of-warではありません。発見した位置は`team:<name>`または
`player:<name/uuid>`の宛先を指定したstorage `icon_set`イベントとして送り、発見が失効したら
アイコンを更新または削除してください。データパックから渡される座標はサーバー側で信頼できる
ゲーム状態として管理してください。

### NBT storageイベントキュー

データパック関数は`mapscript:bridge` CommandStorageの`events`リストへcompoundイベントを追加できます。
storageには`version: 1`を設定してください。ModはサーバーTickの約10回/秒で最大64件を処理し、
残りは最大256件まで保持します。1回の処理後に320件を超える残りがあれば末尾を破棄します。
不正イベントは適用せずログへ記録します。

同梱の`mapscript:minimap/ping_here`関数は実行者の座標に共有アイコンを追加または更新する例です。
プレイヤーのscoreboard状態から表示を切り替える例は`mapscript:minimap/visibility_from_score`です。
後者では事前に`minimap_hidden` objectiveを作成し、全対象者へ0または1以上の値を設定してください。

| `op` | 必須フィールド | 任意フィールド |
|---|---|---|
| `icon_set` | `id`、数値`x`/`z` | `key`（既定`marker`）、`scale`（0.01–8）、`rotation`（-36000–36000）、`color`（0–16777215）、`alpha`（0–1）、`texture`（namespaced resource location）、`visibleTo`、`ttlTicks`（1–72000） |
| `icon_remove` | `id` | — |
| `shape_set` | `id`、`type`、`points`（`{x:double,z:double}`のcompoundを2–128個）、整数`color`（0–16777215） | `fillAlpha`（0–1、既定0.3）、`lineAlpha`（0–1、既定は`fillAlpha`）、`lineWidth`（0.1–32、既定2）、`visibleTo`、`ttlTicks`（1–72000） |
| `shape_remove` | `id` | — |
| `player_visibility` | オンライン`player`名またはUUID、byte型`visible` | — |
| `player_tracking` | byte型`enabled`、または文字列`mode`（`all`/`team`/`off`） | — |

アイコンID／図形IDはASCII英数字と`._:-`で1–128文字、座標は±30000000以内です。
`visibleTo`は`all`（既定）、`team:<team_name>`、`player:<nameまたはuuid>`です。
`icon_set`に`ttlTicks`を指定すると、指定Tick数後にアイコンを自動削除します（20 tick = 約1秒）。
処理は2 tickごとにまとめて実行され、期限到達から最大約0.1秒遅れて消える場合があります。
同じIDを再設定すると期限が更新され、`icon_remove`すると期限情報も破棄されます。
プレイヤー可視性イベントでは`visible:0b`が非表示、`visible:1b`が表示を意味します。
NBT booleanフィールドはbyte型で指定してください。

関数からイベントを追加する基本形:

```mcfunction
execute unless data storage mapscript:bridge {version:1} run data modify storage mapscript:bridge version set value 1
execute unless data storage mapscript:bridge events run data modify storage mapscript:bridge events set value []
data modify storage mapscript:bridge events append value {op:"icon_set",id:"team_ping",x:12.0d,z:-8.0d,key:"ally",visibleTo:"team:blue",ttlTicks:200}
```

## API

## 俯瞰図リソース

クライアントのリソースパックに次の2ファイルを配置すると、グリッドの代わりに
固定俯瞰画像を表示できます。

```text
assets/mapscript/minimap/default.json
assets/mapscript/textures/minimap/default.png
```

`default.json`の例:

```json
{
  "texture": "mapscript:textures/minimap/default.png",
  "minX": -128,
  "maxX": 128,
  "minZ": -128,
  "maxZ": 128,
  "textureWidth": 256,
  "textureHeight": 256
}
```

`minX`/`maxX`/`minZ`/`maxZ`は画像が対応するワールド範囲です。
画像が存在しない場合は従来のグリッド表示になります。

### `Minimap.setOverviewMap(id)`

俯瞰画像を切り替えます。`id`には小文字英数字、`_`、`-`を使い、対応する
`assets/mapscript/minimap/<id>.json`とテクスチャをリソースパックまたはModリソースに配置します。
JSONのワールド範囲がそのマップの表示範囲になります。この関数を呼ぶと、以前の
`setOverviewBounds`による上書きは解除されます。

```lua
Minimap.setOverviewMap("arena_blue")
```

画像を個別に作らずに切り替え動作を確認するサンプルとして、
`/minimap script run mapscript:overview_arena_green`と
`/minimap script run mapscript:overview_arena_blue`を利用できます。
`/minimap script run mapscript:overview_custom_bounds`は選択中の画像に
X=-160..160、Z=-80..80の範囲を上書きする例です。
`Minimap.reset()`は`default`マップに戻します。

### `Minimap.setOverviewBounds(minX, maxX, minZ, maxZ)`

俯瞰画像を対応させるワールド座標範囲を変更します。画像ファイルのピクセル寸法を
変更せずに、選択中の画像の表示範囲とアスペクト比をスクリプトごとに上書きできます。
マップ固有の範囲へ戻すには`Minimap.setOverviewMap(id)`を呼び直します。

```lua
-- 横256ブロック、縦128ブロックの範囲として表示
Minimap.setOverviewBounds(-128, 128, -64, 64)
```

`maxX`は`minX`より大きく、`maxZ`は`minZ`より大きくする必要があります。
値はサーバーからクライアントへ同期されます。`Minimap.reset()`を実行すると
`default`マップのメタデータ範囲へ戻ります。

### `Minimap.setIcon(id, x, z, iconKey [, opts])`

アイコンを追加または更新します。同じ`id`を指定すると既存のアイコンが置き換えられます。

```lua
Minimap.setIcon("spike", 120.5, -40.0, "spike", {
  scale = 1.2,
  rotation = 35,
  texture = "mapscript:textures/minimap/ability.png",
  color = "#66CCFF",
  alpha = 0.85,
  visibleTo = "all"
})
```

引数:

- `id`: アイコンを識別する文字列
- `x`, `z`: ワールド座標
- `iconKey`: アイコン種別を表す文字列
- `opts.scale`: 表示倍率。省略時は`1.0`
- `opts.rotation`: アイコンの回転角度（度）
- `opts.texture`: クライアントのリソースパックにあるnamespaced texture resource location。省略時は簡易色のマーカーを描画
- `opts.color`: `"#RRGGBB"`または`0`〜`16777215`の色。省略時は`iconKey`に対応した色
- `opts.alpha`: 透明度（0〜1）。省略時は`1.0`
- `opts.visibleTo`: 表示範囲。省略時は全プレイヤー

MVPのクライアント描画では、`iconKey`に応じて簡易色を使用します。

| `iconKey` | 色 |
|---|---|
| `"spike"`、`"bomb"` | 赤 |
| `"ally"`、`"friend"` | 青 |
| `"enemy"` | 赤 |
| その他 | 黄色 |

### `Minimap.removeIcon(id)`

指定したIDのアイコンを削除します。

```lua
Minimap.removeIcon("spike")
```

### `Minimap.drawShape(id, shapeType, points, style)`

図形を追加または更新します。同じ`id`を指定すると既存の図形が置き換えられます。

```lua
Minimap.drawShape("site-a", "polygon", {
  { x = 80, z = -20 },
  { x = 110, z = -20 },
  { x = 110, z = 10 },
  { x = 80, z = 10 },
  { x = 80, z = -20 }
}, {
  color = "#55AAFF",
  fillAlpha = 0.3,
  lineWidth = 2,
  visibleTo = "all"
})
```

引数:

- `id`: 図形を識別する文字列
- `shapeType`: `"circle"`、`"rect"`、`"line"`、`"polygon"`などの文字列
- `points`: `{ x = number, z = number }`形式の点の配列
- `style.color`: `"#RRGGBB"`または`0`〜`16777215`の色。省略時は白
- `style.fillAlpha`: 塗りつぶしのアルファ。省略時は`0.3`
- `style.lineAlpha`: 輪郭線のアルファ。省略時は`fillAlpha`と同じ
- `style.ttlTicks`: 図形を自動削除するまでのtick数（1–72000）。省略時は無期限
- `style.lineWidth`: 線幅。省略時は`2.0`
- `style.visibleTo`: 表示範囲。省略時は全プレイヤー

クライアントでは、点を順番に結んだ線を小数座標のまま描画します。
線分ごとの矩形ストロークと低アルファの外縁を使い、長い斜線のギザつきと
移動時のピクセル単位の跳ねを抑えます。
`polygon`は点列の内側を塗りつぶし、輪郭を閉じます。
`rect`は最初の2点を対角とする矩形として描画します。
`circle`は最初の点を中心、2番目の点までの距離を半径として描画します。
いずれも`fillAlpha`で塗りつぶし、`lineWidth`を輪郭線へ反映します。
その他の`shapeType`は、現時点では点列を結ぶ線として扱われます。

### `Minimap.removeShape(id)`

指定したIDの図形を削除します。

```lua
Minimap.removeShape("site-a")
```

### `Minimap.setRotationMode(target, mode [, fixedRotation])`

ミニマップの回転モードを設定します。

```lua
Minimap.setRotationMode("all", "north_up")
Minimap.setRotationMode("all", "player_facing")
Minimap.setRotationMode("all", "fixed", 45)
```

現在のMVPでは表示設定は全体で共有され、`target`は予約引数です。

- `"north_up"`: 北固定
- `"player_facing"`: プレイヤーの向きに追従
- その他の値: `fixedRotation`の角度を使用

角度は度単位です。

### `Minimap.setTitle(title)`

ミニマップ左上のタイトル文字列を変更します。コンパクト・拡大・手元表示のすべてに反映されます。
通常の文字列はそのまま表示され、`{`で始まる文字列はテキストコンポーネントJSONとして解釈されます。
引数なし、または空文字列で既定のタイトルに戻ります。

```lua
Minimap.setTitle("Ascent")
Minimap.setTitle('{"text":"Ascent","color":"gold","bold":true}')
Minimap.setTitle()
```

コマンドからも変更できます。

```text
/minimap title {"text":"Ascent","color":"gold","bold":true}
/minimap title reset
```

### `Minimap.setOffset(target, dx, dz)`

表示中心に加えるワールド座標のオフセットを設定します。

```lua
Minimap.setOffset("all", 16, -8)
```

現在のMVPでは表示設定は全体で共有され、`target`は予約引数です。

### `Minimap.setVisibilityPolicy(policy)`

サーバーからミニマップの表示可否を指定します。

```lua
Minimap.setVisibilityPolicy("force_visible")
Minimap.setVisibilityPolicy("force_hidden")
Minimap.setVisibilityPolicy("client")
```

`"client"`では各クライアントの`M`キー設定に従います。
`"force_visible"`と`"force_hidden"`ではサーバー設定が優先され、クライアントの`M`キーでは変更できません。
アンカー、サイズ、透明度などの表示スタイルは引き続きクライアント設定です。
`Minimap.reset()`を実行すると`"client"`へ戻ります。

### `Minimap.setPlayerTracking(enabledOrMode)`

標準の追跡プレイヤーマーカーの表示モードを変更します。`true`/`"all"`で全員、`"team"`で同じスコアボードチームの味方のみ（未所属は非表示）、`false`/`"off"`で非表示です。能力・ピンなどのLuaアイコンには影響しません。

```lua
Minimap.setPlayerTracking("team")
```

### `Minimap.reset()`

アイコン、図形、エンティティ表示ルール、コールバック、回転、オフセットを初期状態へ戻します。

```lua
Minimap.reset()
```

同じ操作は管理者コマンドでも実行できます。

```text
/minimap reset
```

### `Minimap.setEntityVisibility(target, visible [, overrideIconKey])`

プレイヤーのミニマップ表示を制御します。

```lua
Minimap.setEntityVisibility("EnemyPlayer", false)
Minimap.setEntityVisibility("player-uuid", true, "ally")
Minimap.setEntityVisibility("team:attacker", true, "ally")
```

`target`には次を指定できます。

- プレイヤー名
- プレイヤーUUID
- `team:<team_name>`

`visible`が`false`の場合、対象プレイヤーは標準プレイヤーマーカーから隠れます。
`overrideIconKey`を指定すると、表示時の簡易アイコン色の判定に使用されます。
このルールは全クライアント共通で、受信者ごとの表示制御にはなりません。

### `Minimap.onTick(callback)`

サーバーTick時に呼び出す関数を登録します。

```lua
local pulse = false

Minimap.onTick(function()
  pulse = not pulse
  if pulse then
    Minimap.setIcon("marker", 100, 100, "ally")
  else
    Minimap.removeIcon("marker")
  end
end)
```

コールバックはサーバー側で実行され、現在は約10回/秒の頻度で呼び出されます。
登録はスクリプトID単位で管理され、同じスクリプトを再実行した場合はそのスクリプトの登録だけが置き換わります。
Lua実行には安全のため命令数と実行時間の上限があり、`while true do ... end`のような
無限ループは`LuaError`として中断されます。

### `Minimap.onMapClick(callback)`

拡大表示または手元表示中のミニマップをクリックしたときに、サーバー側で呼び出す関数を登録します。
イベントはJavaオブジェクトではなく、次のLuaテーブルとして渡されます。

```lua
Minimap.onMapClick(function(event)
  if event.button == 0 then
    Minimap.setIcon("last-click", event.x, event.z, "ally")
  end
  print(event.playerName .. " clicked " .. event.x .. ", " .. event.z)
end)
```

`event.x`/`event.z`は現在の中心、回転、オフセット、ズームを逆変換したワールド座標です。
`button`はマウスボタン番号、`playerName`はクリックしたプレイヤー名、
`playerUuid`はUUID文字列、`playerTeam`はスコアボードチーム名（未所属なら空文字列）、`expanded`は拡大表示でのクリックならtrue、手元表示ならfalseです。サーバーは座標、距離、クリック頻度を検証します。
回転37度・オフセット付きの座標変換を試すには、
`/minimap script run mapscript:click_regression`を実行します。
青いマップ上の黄色い菱形の頂点をクリックすると、報告座標に赤い応答アイコンが表示されます。

データパック関数にクリックイベントを渡すには、`Minimap.onMapClickFunction(functionId)`を登録します。
関数実行前に`mapscript:map_click`ストレージへ`x`、`z`、`button`、`playerName`、`playerUuid`、`playerTeam`、`expanded`（拡大表示なら`1b`、手元表示なら`0b`）が書き込まれます。
関数はサーバー権限レベル2で実行されます。例えば関数内で`data get storage mapscript:map_click`
を使って内容を確認できます。同梱の`mapscript:click_datapack_test`スクリプトは、
`mapscript:minimap/click_test`関数からクリック情報をチャットに表示します。

`onTick`、`onMapClick`、`onMapHover`、`onPlayerEvent`のコールバックはスクリプトIDごとに管理されます。
同じスクリプトの再実行でそのスクリプトの登録だけを置き換え、別スクリプトのコールバックは維持します。
コールバック内でLuaエラーが発生した場合はログに記録され、サーバーTickやクリック処理は継続します。
コールバックにも命令数と実行時間の上限が適用されるため、重い処理や無限ループで
サーバースレッド全体が停止することはありません。

### `Minimap.onMapHover(callback)` / `Minimap.onMapHoverFunction(functionId)`

拡大表示または手元表示中、カーソルがマップ上にある間のホバー位置を通知します。
クライアントは2tickごとに位置が変わったときだけ送信し、サーバーはクリックと同様に座標・距離・頻度（90msに1回まで）を検証します。
Luaテーブルには`x`、`z`、`playerName`、`playerUuid`、`playerTeam`、`expanded`が入ります。
データパック関数版では、実行前に`mapscript:map_hover`ストレージへ同じ内容（`expanded`は`1b`/`0b`）が書き込まれます。

```lua
Minimap.onMapHover(function(event)
  Minimap.drawShape("aim-preview", "circle", {
    { x = event.x, z = event.z },
    { x = event.x + 10, z = event.z }
  }, { fillAlpha = 0.15, lineAlpha = 0.9, visibleTo = "player:" .. event.playerUuid, ttlTicks = 10 })
end)
```

### `Minimap.onPlayerEvent(event, functionId)`

対応するプレイヤーイベントをデータパック関数へ通知します。イベント関数実行前に
`mapscript:player_event`ストレージへイベント情報が設定されます。

```lua
Minimap.onPlayerEvent("player_death", "arena:minimap/player_event")
Minimap.onPlayerEvent("player_dimension_change", "arena:minimap/player_event")
```

対応イベントは`player_join`、`player_leave`、`player_death`、`player_respawn`、
`player_dimension_change`です。ストレージには`event`、`playerName`、`playerUuid`、`playerTeam`、
`dimension`、`x`、`y`、`z`が入り、ディメンション移動では`fromDimension`と`toDimension`も入ります。
関数はサーバー権限レベル2で実行されます。イベント関数はロード済みのデータパック関数である必要があります。

## サンプル

```lua
-- data/arena/minimap_scripts/round_start.lua

Minimap.setRotationMode("all", "north_up")
Minimap.setOffset("all", 0, 0)

Minimap.setIcon("spike-site-a", 128, -32, "spike", {
  scale = 1.2,
  visibleTo = "team:attacker"
})

Minimap.drawShape("arena-boundary", "polygon", {
  { x = 64, z = -64 },
  { x = 192, z = -64 },
  { x = 192, z = 64 },
  { x = 64, z = 64 },
  { x = 64, z = -64 }
}, {
  color = "#55AAFF",
  lineWidth = 2,
  visibleTo = "all"
})

Minimap.setEntityVisibility("team:defender", false)
```

### ゲーム内テスト（1人で実施）

以下はシングルプレイまたは自分1人だけが参加するサーバーで確認できます。
チートまたはOP権限を有効にしてください。テストスクリプトは青いベースマップの中心付近を使うため、
クリエイティブで座標`0, 100, 0`へ移動して行うと見やすくなります。

#### 1. マーカー属性、Lua引数、クリックとコールバック共存

```text
/gamemode creative
/tp @s 0 100 0
/minimap reset
/minimap script run mapscript:solo_test selfcheck
/minimap script run mapscript:click_datapack_test
```

`solo_test`は、引数`selfcheck`をLuaから読み取り、青い固定マップ、回転・オフセット、
アイテム画像・色・サイズ・回転・透明度付きアイコン、円、クリック用の黄色い菱形を表示します。
拡大表示（既定`N`キー）にし、菱形の頂点をクリックします。
黄色いピンがクリック位置に追加され、クリックデータパック関数のチャット通知も出れば、
別スクリプト登録後もクリックコールバックが共存しています。

引数受け渡しは、ゲームの起動ログに`argument=selfcheck`が出ることでも確認できます。
スクリプトを再実行してもエラーが出ず、同じピンが更新されることを確認してください。

#### 2. プレイヤーイベント通知

`solo_test`が登録するのは、自分だけで発生させられる死亡・リスポーン・ディメンション移動です。
チャットにイベント名とプレイヤー、ディメンション情報が表示されることを確認します。

```text
/kill @s
/execute in minecraft:the_nether run tp @s 0 80 0
```

死亡後にリスポーンし、ネザーへ移動してください。`player_join`と`player_leave`は、
シングルプレイではサーバー停止・再接続の影響を受けるため、この手順の確認対象外です。

#### 3. DataPack入力と有効期限

```text
/function mapscript:minimap/solo_ping_here
```

現在位置に能力アイコンが表示され、約5秒（100 tick）後に消えることを確認します。
この関数は`visibleTo:"all"`のため、自分1人の環境で確認できます。

#### 4. 表示設定と操作

```text
/minimap visibility @s off
/minimap visibility @s on
/minimap handheld on
/minimap handheld off
/minimap player-markers off
/minimap player-markers team
/minimap player-markers on
```

非表示・再表示、手元表示の起動・解除、標準プレイヤーマーカー設定を確認します。
サーバー可視性ポリシーは次の順で実行し、強制表示・強制非表示では`M`キーで変わらず、
`client`へ戻すと`M`キーで切り替わることを確認します。

```text
/minimap script run mapscript:visibility_force_on
/minimap script run mapscript:visibility_force_off
/minimap script run mapscript:visibility_client
```

拡大表示中はマウスホイールでズームし、`R`キーで1.0倍へ戻します。
通常表示の切り替えは`M`キーで行います。

#### 5. 終了時のリセット

```text
/minimap handheld off
/minimap reset
```

#### 1人では確認できない項目

受信者ごとのチーム／個人マーカーの差、非許可クライアントへの座標非送信、
複数プレイヤー間の表示差は、1人のゲーム内テストでは確認できません。
これらは`./gradlew test`の受信者別packetテストで自動検証されますが、実機での宛先ごとの表示差と
座標非送信は複数クライアントで別途確認してください。
`competition_test.lua`と`competition_ping_here`は複数人用の素材であり、上記の1人用手順には含めません。

## 利用できないLua機能

安全性のため、次の機能は無効化されています。

- `io`
- `os`
- `debug`
- `package`
- `require`
- `dofile`
- `loadfile`

スクリプトからファイル、ネットワーク、MinecraftサーバーのJavaオブジェクトへ直接アクセスすることはできません。MapScriptが提供する`Minimap` APIだけを使用してください。
