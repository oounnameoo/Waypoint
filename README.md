# Waypoint

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A Paper plugin that lets players save personal waypoints, pick one from a GUI, and get a **boss-bar navigation HUD**, a **directional arrow**, and a **beacon column** guiding them to their destination.

---

## Features

| Feature | Description |
|---|---|
| **Waypoint GUI** | Open a paged inventory with all your saved waypoints. Left-click to navigate, right-click to delete. |
| **Quick save** | Click the "➕ Add Waypoint Here" button, type a name in chat, and your current location is saved. |
| **Boss-bar HUD** | Shows the active waypoint name, relative direction arrow, compass bearing, and distance while navigating. |
| **Beacon marker** | A vertical column of End Rod particles rises from the waypoint so you can spot it from afar (up to 150 m). |
| **Auto-arrival** | When you get within 5 m of the waypoint, navigation clears automatically and plays an arrival title + sound. |
| **Per-player persistence** | Waypoints are saved per-player in `waypoints.yml` and survive server restarts. |

---

## Commands

All commands work for players only.

| Command | Description |
|---|---|
| `/waypoint` or `/wp` | Open the waypoint GUI. |
| `/waypoint add <name>` | Save your current location as a new waypoint. |
| `/waypoint remove <name>` | Delete a waypoint by name. |
| `/waypoint list` | List all your saved waypoint names. |
| `/waypoint clear` | Stop navigating and hide the HUD. |

**Permission:** `waypoint.use` (default: all players)

---

## How It Works

1. Save a waypoint with `/waypoint add <name>` or through the GUI.
2. Open the GUI with `/waypoint` and left-click the waypoint you want to navigate to.
3. A boss bar appears at the top of your screen with the waypoint name, an arrow pointing relative to your facing direction, the compass direction, and the distance.
4. Follow the beacon column of particles leading to the target.
5. When you arrive, the HUD clears and an arrival title is shown.

---

## Requirements

| Requirement | Version |
|---|---|
| Server software | [Paper](https://papermc.io/downloads/paper) |
| Minecraft / Paper API | 26.1 (Minecraft 1.21.x) |
| Java | 25 |

---

## Installation

1. Download the latest `waypoint-*.jar` from the [Releases](../../releases) page.
2. Place the JAR in your server's `plugins/` directory.
3. Restart your server.
4. Run `/waypoint` in-game to open the GUI.

---

## Building from Source

```bash
git clone <repo-url>
cd waypoint
mvn package
```

The compiled JAR will be at `target/waypoint-1.0.0.jar`.

---

## License

This project is released under the [MIT License](LICENSE).
