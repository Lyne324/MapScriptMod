Minimap.reset()
Minimap.setOverviewMap("arena_blue")
Minimap.setRotationMode("all", "fixed", 37)
Minimap.setOffset("all", 48, -32)

Minimap.drawShape("click-regression-targets", "polygon", {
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
  Minimap.setIcon("click-regression-last", event.x, event.z, "bomb")
  print(string.format(
    "MapScript click regression: button=%d x=%.2f z=%.2f",
    event.button, event.x, event.z
  ))
end)
