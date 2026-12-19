# ArenaPvP for Soulshale (v1.3.0)

**ArenaPvP** is a fast-paced, 100% server-side PvP arena minigame plugin designed for [Soulshale](https://github.com/hthoene/soulshale) (via its Open Bukkit Layer). Players can join with a standard **Vanilla Java or Bedrock client**—no client mods or resource packs required.

Up to **10 players** battle across a procedurally generated, multi-level `128×128` arena using 5 custom hitscan weapons, Aim Down Sights (ADS) zoom, enhanced mobility, and tactical single-use consumables. First player to **20 kills** wins the round, displays the final scoreboard, and automatically generates a brand-new map and theme.

---

## Features

### 1. Procedural Multi-Level Arena (`128×128`)
* **Modular Layout:** Built at `Y=100` from a `16×16` grid of `8×8` tactical tiles across **3 vertical levels**—including courtyards with cover, bunkers with firing slits, 14+ multi-floor stairwells, corner and center sniper towers, double-deck platforms, pillar halls, and elevated skybridges.
* **5 Rotating Themes:** Every round rolls a fresh layout and block palette:
  1. *Industrial Concrete*
  2. *Sandstone Ruins*
  3. *Deepslate Bunker*
  4. *Timber & Brick Town*
  5. *Quartz Sci-Fi*
* **Smart Respawns:** Respawns players at the spawn point furthest from active enemies with brief spawn protection.

### 2. Five Weapons (Server-Side Visuals & Mechanics)
Every player spawns with all 5 weapons in hotbar slots `1–5`. Rifles use **loaded Crossbows** for a two-handed rifle pose, and each gun's **item durability bar** acts as a live magazine gauge (draining green → yellow → red as you fire and snapping back to full on reload).

| Slot | Weapon | Vanilla Model | Ammo (Mag / Reserve) | Firing Mode | Damage (Body / Head) | ADS Zoom | Visuals & Feel |
| :---: | :--- | :--- | :---: | :--- | :---: | :---: | :--- |
| **1** | **Knife** | Iron Sword | — | Melee | `6.0` (`10.0` backstab) | — | Fast close-quarters finisher |
| **2** | **Handgun** | Bow | `12 / 36` | Semi-auto | `4.5` / `7.5` | **1.5×** | Pale-yellow spark tracer, light recoil |
| **3** | **Assault Rifle** | Loaded Crossbow (Arrow) | `30 / 60` | 3-round burst | `3.2` / `5.5` per round | **2×** | Orange tracer + muzzle smoke, progressive spray bloom |
| **4** | **DMR** | Loaded Crossbow (Spectral Arrow) | `8 / 16` | Precision semi-auto | `7.5` / `12.5` | **6×** (+ Spyglass) | Gold/amber beam, tight accuracy |
| **5** | **Sniper Rifle** | Loaded Crossbow (Red Firework + Glint) | `4 / 8` | Bolt-action | `13.0` / `22.0` (1-shot HS) | **10×** (+ Spyglass) | Thick crimson laser + lingering vapor trail, heavy recoil |

* **Hitmarkers & Impacts:** Landing a shot flashes a center-screen `×` hitmarker (**white** for body shots, **bold red** for headshots/backstabs). Bullets hitting walls spawn matching block-crack debris.
* **Limited Ammo:** Generous per-life ammo pools encourage weapon switching during long streaks. Full ammo resets on respawn.

### 3. Mobility, Health & Tactical Consumables
* **Always Running:** Base movement speed is boosted to sprint pace permanently, with hunger locked full.
* **3× Normal Jump Height:** Continuous Jump Boost IV (~3.9 blocks) on every normal jump.
* **Zero Fall Damage:** Drop off sniper towers and skybridges freely.
* **Out-of-Combat Health Regen:** Staying out of combat for **5 seconds** triggers smooth regeneration, healing from 1 HP back to full 20 HP over **~15 seconds** (cancels immediately if you take damage).
* **Single-Use Consumables (1 of each per life):**
  * **Slot 6 — SpeedPack (Sugar):** Right-click for **2× movement speed** for 5 seconds.
  * **Slot 7 — SuperJump (Rabbit's Foot):** Right-click for **~8.5-block vertical jump height** (Jump Boost VIII) for 5 seconds, then seamlessly returns to 3× height.

### 4. Match Flow & Practice Mode
* **Practice Mode (1 Player):** Freely explore the arena, test weapons/ADS/abilities, and use `/arena newmap` to preview layouts.
* **Live Match (2–10 Players):** Starts automatically when a second player joins. A live sidebar scoreboard tracks top kills, your K/D, and the 20-kill target.
* **Match End:** At **20 kills**, combat freezes for 10 seconds, a winner banner appears, the full final scoreboard is posted in chat, and a new random map + theme is generated for the next round.

---

## Controls

| Action | Control |
| :--- | :--- |
| **Shoot / Swing Knife** | `Left-Click` |
| **Toggle Aim Down Sights (ADS)** | `Right-Click` (auto-exits on slot switch, reload, or death) |
| **Reload Weapon** | `F` (Swap Offhand) or `Q` (Drop) — also auto-reloads when empty |
| **Use SpeedPack / SuperJump** | `Right-Click` while holding Slot 6 or Slot 7 |

---

## Quick Start (Docker Setup)

To keep your Vanilla survival world completely safe and lightweight, **ArenaPvP** runs in its own cloned Docker container (`soulshale-pvp`) with its own data volume (`soulshale-pvp-data`).

### Prerequisites
* Docker & Docker Compose
* No local Java or Maven installation required (`build.sh` compiles inside a temporary Maven container)

### 1. Unzip and Build the Plugin
```bash
unzip -o soulshale-arena-pvp-v4.zip -d /opt/soulshale-pvp
cd /opt/soulshale-pvp
chmod +x build.sh swap-mode.sh
./build.sh
```
This compiles `target/ArenaPvP-1.3.0.jar`.

### 2. Configure & Start the Container
Check `docker-compose.yml` to verify the host port (default `51555:25565`) matches your Vanilla container's port. Offline mode (`SOULSHALE_ONLINE_MODE=false`) and `SOULSHALE_MAX_PLAYERS=10` are pre-configured.

```bash
# Stop your Vanilla container first to free up the port
docker stop soulshale

# Start the PvP container
docker compose up -d
sleep 5

# Install the plugin and restart
docker cp target/ArenaPvP-1.3.0.jar soulshale-pvp:/data/plugins/
docker restart soulshale-pvp
```

> **Note:** On first boot with a `.jar` in `/data/plugins/`, Soulshale automatically downloads the Open Bukkit Layer and a Java runtime (~15–30 seconds). Watch progress with:
> ```bash
> docker logs -f soulshale-pvp
> ```
> Look for `ArenaPvP v1.3.0 enabled!` to confirm startup.

---

## Swapping Between Vanilla and Arena PvP

Use the included `swap-mode.sh` script to switch containers on the same port in seconds:

```bash
# Switch to Arena PvP
./swap-mode.sh pvp

# Switch back to Vanilla
./swap-mode.sh vanilla
```

---

## Updating the Plugin

Because the Soulshale Docker image is minimal/distroless, utilities like `rm` are not present inside the container. Use a temporary Alpine container mounted to the same volume when removing old `.jar` files:

```bash
cd /opt/soulshale-pvp
./build.sh

# Remove old plugin jar(s)
docker run --rm --volumes-from soulshale-pvp alpine sh -c 'rm -f /data/plugins/ArenaPvP-1.*.jar'

# Copy in the new jar and restart
docker cp target/ArenaPvP-1.3.0.jar soulshale-pvp:/data/plugins/
docker restart soulshale-pvp
```

---

## Admin Commands (Requires OP)

| Command | Description |
| :--- | :--- |
| `/arena newmap` | Immediately generates a new random 128×128 arena and theme |
| `/arena restart` | Resets all scores, loadouts, and starts a fresh round |
| `/arena status` | Displays current match state, active theme, and player count |

---

## Project Structure

```text
/opt/soulshale-pvp/
├── pom.xml                                        # Maven build config (Paper API)
├── build.sh                                       # Dockerized Maven build script
├── docker-compose.yml                             # Cloned soulshale-pvp container config
├── swap-mode.sh                                   # One-command Vanilla <-> PvP switcher
└── src/main/
    ├── resources/
    │   └── plugin.yml                             # Plugin metadata & /arena command
    └── java/com/sage222/arenapvp/
        ├── ArenaPvPPlugin.java                    # Plugin entrypoint & command handler
        ├── ArenaGenerator.java                    # Procedural 16x16 tile arena builder
        ├── ArenaTheme.java                        # 5 rotating block palettes
        ├── GameManager.java                       # Match loop, scoreboard, regen, respawns
        ├── WeaponType.java                        # Weapon stats, models, tracers, recoil
        ├── WeaponListener.java                    # Hitscan raycasting, ADS, reloads, items
        ├── PlayerState.java                       # Per-player ammo, combat timer, consumables
        └── FxUtil.java                            # Version-safe sound & particle helpers
```

---

## Troubleshooting

* **`exec: "rm": executable file not found in $PATH`:** Soulshale's container is distroless. Use `docker run --rm --volumes-from soulshale-pvp alpine ...` to inspect or delete files in `/data`.
* **Offline-Mode (`online-mode=false`) Security:** When unverified players are allowed, anyone joining with an OP's username can run `/arena` commands. If the server port is exposed publicly, enable a whitelist or only grant OP when needed.
* **Checking Plugin Logs:** Run `docker logs --tail 50 soulshale-pvp` to inspect any `[ArenaPvP]` messages or Open Bukkit Layer warnings.