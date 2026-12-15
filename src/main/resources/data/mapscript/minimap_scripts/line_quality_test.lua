Minimap.reset()
Minimap.setRotationMode("all", "fixed", 23)
Minimap.setOffset("all", 0, 0)

Minimap.drawShape("line-quality-shallow", "line", {
  { x = -240, z = -110 },
  { x = 240, z = 110 }
}, {
  color = "#FF5555",
  fillAlpha = 1,
  lineWidth = 1
})

Minimap.drawShape("line-quality-steep", "line", {
  { x = -240, z = 120 },
  { x = 240, z = -120 }
}, {
  color = "#55FFFF",
  fillAlpha = 1,
  lineWidth = 3
})

Minimap.drawShape("line-quality-polyline", "line", {
  { x = -180, z = -210 },
  { x = -60, z = -150 },
  { x = 60, z = -210 },
  { x = 180, z = -150 }
}, {
  color = "#FFFF55",
  fillAlpha = 0.75,
  lineWidth = 2
})
