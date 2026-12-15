local team = Minimap.getArg(1) or "blue"
local privatePlayer = Minimap.getArg(2)

Minimap.setPlayerTracking(false)
Minimap.setIcon("competition_ability_" .. team, 24, 16, "ability", {
  texture = "mapscript:textures/minimap/arena_blue.png",
  color = "#66CCFF",
  scale = 1.2,
  rotation = 35,
  alpha = 0.85,
  visibleTo = "team:" .. team
})

Minimap.setIcon("competition_enemy_sighting_" .. team, 60, -24, "enemy", {
  color = "#FF6655",
  scale = 1.0,
  visibleTo = "team:" .. team
})

Minimap.drawShape("competition_zone_" .. team, "circle", {
  { x = 24, z = 16 },
  { x = 36, z = 16 }
}, {
  color = "#66CCFF",
  fillAlpha = 0.18,
  lineWidth = 2,
  visibleTo = "team:" .. team
})

if privatePlayer then
  Minimap.setIcon("competition_private_" .. team, -24, 16, "ally", {
    color = "#FFCC44",
    scale = 1.1,
    alpha = 0.7,
    visibleTo = "player:" .. privatePlayer
  })
end

Minimap.onMapClick(function(event)
  if event.button == 0 then
    Minimap.setIcon("competition_pin_" .. team, event.x, event.z, "ally", {
      color = "#FFCC44",
      visibleTo = "team:" .. team
    })
  end
end)

for i = 1, 200 do
  Minimap.setIcon("competition_load_" .. team .. "_" .. i,
    -100 + (i % 20) * 10, -80 + math.floor(i / 20) * 8, "enemy", {
      color = "#FF6655",
      scale = 0.7,
      alpha = 0.75,
      visibleTo = "team:" .. team
    })
end

Minimap.onPlayerEvent("player_join", "mapscript:minimap/player_event_test")
Minimap.onPlayerEvent("player_leave", "mapscript:minimap/player_event_test")
Minimap.onPlayerEvent("player_death", "mapscript:minimap/player_event_test")
Minimap.onPlayerEvent("player_respawn", "mapscript:minimap/player_event_test")
Minimap.onPlayerEvent("player_dimension_change", "mapscript:minimap/player_event_test")
