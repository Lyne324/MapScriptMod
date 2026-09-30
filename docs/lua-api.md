# MapScript Lua API

このページでは、MapScriptのサーバーサイドLuaスクリプトの配置方法、実行方法、公開APIを説明します。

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

## 表示範囲

アイコンと図形には`visibleTo`を指定できます。

| 値 | 表示対象 |
|---|---|
| 省略、`""`、`"all"` | 全プレイヤー |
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

## API

### `Minimap.setIcon(id, x, z, iconKey [, opts])`

アイコンを追加または更新します。同じ`id`を指定すると既存のアイコンが置き換えられます。

```lua
Minimap.setIcon("spike", 120.5, -40.0, "spike", {
  scale = 1.2,
  rotation = 0,
  visibleTo = "all"
})
```

引数:

- `id`: アイコンを識別する文字列
- `x`, `z`: ワールド座標
- `iconKey`: アイコン種別を表す文字列
- `opts.scale`: 表示倍率。省略時は`1.0`
- `opts.rotation`: アイコンの回転値。現在のMVP描画では保存されますが、描画方向には未反映です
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
- `style.color`: `"#RRGGBB"`形式の色。省略時は白
- `style.fillAlpha`: 塗りつぶし透明度。省略時は`0.3`
- `style.lineWidth`: 線幅。省略時は`2.0`
- `style.visibleTo`: 表示範囲。省略時は全プレイヤー

現在のMVPクライアント描画は、点を順番に結んだ線として描画します。`fillAlpha`と円・矩形などの`shapeType`固有の描画は、今後の拡張対象です。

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

### `Minimap.setOffset(target, dx, dz)`

表示中心に加えるワールド座標のオフセットを設定します。

```lua
Minimap.setOffset("all", 16, -8)
```

現在のMVPでは表示設定は全体で共有され、`target`は予約引数です。

### `Minimap.setEntityVisibility(target, visible [, overrideIconKey [, opts]])`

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

`visible`が`false`の場合、対象プレイヤーはミニマップに表示されません。`overrideIconKey`を指定すると、表示時の簡易アイコン色の判定に使用されます。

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

コールバックはサーバー側で実行され、現在は約10回/秒の頻度で呼び出されます。スクリプトを何度も実行するとコールバックも重複登録されるため、ラウンド開始など必要なタイミングで一度だけ登録してください。

### `Minimap.onMapClick(callback)`

拡大表示中のミニマップをクリックしたときに、サーバー側で呼び出す関数を登録します。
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
`playerUuid`はUUID文字列です。サーバーは座標、距離、クリック頻度を検証します。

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
