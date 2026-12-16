# Run as the player whose position should become the shared demo ping.
execute unless data storage mapscript:bridge {version:1} run data modify storage mapscript:bridge version set value 1
execute unless data storage mapscript:bridge events run data modify storage mapscript:bridge events set value []
data modify storage mapscript:bridge pending set value {op:"icon_set",id:"datapack_ping",key:"ally",scale:1.0f,rotation:0.0f,visibleTo:"all",x:0.0d,z:0.0d}
execute store result storage mapscript:bridge pending.x double 1 run data get entity @s Pos[0] 1
execute store result storage mapscript:bridge pending.z double 1 run data get entity @s Pos[2] 1
data modify storage mapscript:bridge events append from storage mapscript:bridge pending
data remove storage mapscript:bridge pending
