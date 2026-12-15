Minimap.reset()
Minimap.setOverviewMap("arena_blue")
Minimap.setRotationMode("all", "fixed", 0)
Minimap.setOffset("all", 0, 0)

Minimap.setIcon("ceiling-test-center", 0, 0, "ally", {
  scale = 1.4
})

Minimap.drawShape("ceiling-test-room-outline", "line", {
  { x = -8, z = -8 },
  { x = 8, z = -8 },
  { x = 8, z = 8 },
  { x = -8, z = 8 },
  { x = -8, z = -8 }
}, {
  color = "#FFFF55",
  fillAlpha = 1,
  lineWidth = 2
})
