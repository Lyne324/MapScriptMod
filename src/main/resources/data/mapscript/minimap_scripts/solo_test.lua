local label = Minimap.getArg(1) or "solo"

print("MapScript single-player test: argument=" .. label)
Minimap.setOverviewMap("arena_blue")
Minimap.setRotationMode("all", "fixed", 37)
Minimap.setOffset("all", 48, -32)
Minimap.setPlayerTracking(false)

Minimap.setIcon("solo-ability-" .. label, 48, -32, "ability", {
  texture = "minecraft:textures/item/ender_pearl.png",
  color = "#66CCFF",
  scale = 1.5,
  rotation = 35,
  alpha = 0.85
})

Minimap.drawShape("solo-zone-" .. label, "circle", {
  { x = 48, z = -32 },
  { x = 60, z = -32 }
}, {
  color = "#66CCFF",
  fillAlpha = 0.18,
  lineWidth = 2
})

Minimap.drawShape("solo-click-targets-" .. label, "polygon", {
  { x = 48, z = -96 },
  { x = 112, z = -32 },
  { x = 48, z = 32 },
  { x = -16, z = -32 }
}, {
  color = "#FFFF55",
  fillAlpha = 0.12,
  lineWidth = 3
})

Minimap.onMapClick(function(event)
  if event.button == 0 then
    Minimap.setIcon("solo-pin-" .. label, event.x, event.z, "ally", {
      color = "#FFCC44",
      scale = 1.1
    })
    print(string.format("MapScript single-player click: x=%.2f z=%.2f", event.x, event.z))
  end
end)

Minimap.onPlayerEvent("player_death", "mapscript:minimap/solo_player_event_test")
Minimap.onPlayerEvent("player_respawn", "mapscript:minimap/solo_player_event_test")
Minimap.onPlayerEvent("player_dimension_change", "mapscript:minimap/solo_player_event_test")
