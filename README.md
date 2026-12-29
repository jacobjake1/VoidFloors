# VoidFloors (Horizontal Nether Portals)

A server-side Fabric mod for **Minecraft 26.3** that lets you ignite horizontal obsidian frames into walkable, decorative void floors and ceilings—no client mod required.

📥 **Download on Modrinth:** [modrinth.com/mod/voidfloors](https://modrinth.com/mod/voidfloors)

## Features
- **Horizontal Void Portals:** Light any enclosed horizontal frame of Obsidian or Crying Obsidian with Flint and Steel to create a flat end-portal void surface.
- **Safe & Walkable:** Intercepts End Portal teleportation and anchors a solid, invisible floor beneath your feet—works in the Overworld, Nether, and End.
- **Vanilla Client Compatible:** Runs purely server-side using invisible, silent, no-AI shulkers and server-side particles/sound effects.
- **Auto-Cleanup & Protection:** Breaking any frame block cleanly removes the portal floor, and hostile mobs are blocked from spawning or wandering near active portals.

## Commands
- `/portal roof <on|off>` — Toggle concrete backing underneath portals (use `on` for floating void ceilings).
- `/portal shulkerheight <offset>` — Adjust the collision floor height (`-2.0` to `2.0`).
- `/portal info` — View active portal settings and tracked shulker counts.
- `/portal cleanup` — Remove all active portal collision entities.
- `/portal removemobs` — Clear hostile mobs near tracked portals.
