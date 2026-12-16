# Run as a player on team blue to create or refresh a team-only, temporary ability marker.
execute unless data storage mapscript:bridge {version:1} run data modify storage mapscript:bridge version set value 1
execute unless data storage mapscript:bridge events run data modify storage mapscript:bridge events set value []
data modify storage mapscript:bridge pending set value {op:"icon_set",id:"competition_ability_ping",key:"ability",scale:1.2f,rotation:35.0f,alpha:0.85f,color:6737151,texture:"mapscript:textures/minimap/arena_blue.png",visibleTo:"team:blue",ttlTicks:200,x:0.0d,z:0.0d}
execute store result storage mapscript:bridge pending.x double 1 run data get entity @s Pos[0] 1
execute store result storage mapscript:bridge pending.z double 1 run data get entity @s Pos[2] 1
data modify storage mapscript:bridge events append from storage mapscript:bridge pending
data remove storage mapscript:bridge pending
