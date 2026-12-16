# Run as the player whose current position should receive a temporary test marker.
execute unless data storage mapscript:bridge {version:1} run data modify storage mapscript:bridge version set value 1
execute unless data storage mapscript:bridge events run data modify storage mapscript:bridge events set value []
data modify storage mapscript:bridge pending set value {op:"icon_set",id:"solo_timed_ping",key:"ability",scale:1.2f,rotation:35.0f,alpha:0.85f,color:6737151,texture:"minecraft:textures/item/ender_pearl.png",visibleTo:"all",ttlTicks:100,x:0.0d,z:0.0d}
execute store result storage mapscript:bridge pending.x double 1 run data get entity @s Pos[0] 1
execute store result storage mapscript:bridge pending.z double 1 run data get entity @s Pos[2] 1
data modify storage mapscript:bridge events append from storage mapscript:bridge pending
data remove storage mapscript:bridge pending
