# Create the objective once, then ensure every player has a score.
# 1 or higher hides the minimap; 0 makes it visible.
execute as @a[scores={minimap_hidden=1..}] run minimap visibility @s off
execute as @a[scores={minimap_hidden=0}] run minimap visibility @s on
