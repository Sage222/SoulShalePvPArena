# ArenaPvP for Soulshale (v1.10.0)

**ArenaPvP** is a fast-paced, 100% server-side PvP arena minigame plugin built for [Soulshale](https://github.com/hthoene/soulshale) (via its Open Bukkit Layer). Players can join with a standard **Vanilla Java or Bedrock client**—no client mods or resource packs required.

Up to **10 players** (plus optional on-demand **AI Soldier Bots**) battle across **10 distinct, glass-walled `128×128` arenas** using a full 9-slot tactical loadout, Aim Down Sights (ADS) zoom, destructible cover, enhanced mobility, line-of-sight nametags, and a built-in 8-bit arcade soundtrack. First to **20 kills** wins the round, displays the final scoreboard, and automatically rotates to a brand-new map.

---

## Features

### 1. Ten Distinct `128×128` Glass-Walled Arenas
Every round pulls from a shuffled bag of **10 handcrafted-style map archetypes** (guaranteed to play all 10 before repeating). Each arena is enclosed by solid **glass perimeter walls** (with an invisible barrier ceiling) and packed with **3-storey buildings**, trees, and destructible cover:

1. **Canyon Gorge** — Twin terracotta cliffs, river, waterfall, cliff tunnels, 3 skybridges, and 4 three-storey mesa towers.
2. **Sky Islands** — 9 staggered floating islands over a sunlit lagoon with 3-storey island keeps and skybridges.
3. **Citadel Keep** — Massive 3-storey moated central fortress, 4 three-storey corner watchtowers, and forest cover.
4. **Hilltop Village** — Rolling terraced hills, central fountain plaza, 6 three-storey village houses, and dense forest groves.
5. **Container Yard** — Central 3-storey warehouse, 3-high stacked hollowed shipping containers, and 2 tall sniper cranes.
6. **Jungle Temple** — Hollow 3-storey stepped Mayan pyramid, 4 three-storey corner shrines, and heavy jungle canopy.
7. **Alpine Ski Lodge** — Snowy 3-storey timber lodge, 4 three-storey cabins, frozen lake, and dense pine forest.
8. **Desert Bazaar** — Central oasis pond surrounded by 6 three-storey sandstone adobe buildings linked by rooftop skybridges.
9. **Sunken Colosseum** — 3-storey circular tiered colosseum arena with arched walls and 4 three-storey outer ruin towers.
10. **Neon Rooftops** — 7 three-storey concrete rooftop blocks connected by elevated colored-glass skywalks.

### 2. Full 9-Slot Loadout & Weapons
Every player spawns in Survival Mode (block placing, block drops, and pickups disabled) with all 9 hotbar slots equipped. Rifles use **loaded Crossbows** for a two-handed rifle pose, muzzle-flash/bobbing animations are removed for clean sightlines, and **weapons automatically vanish from your hotbar** once their ammo or charges hit zero (resetting fresh on respawn).

| Slot | Item | Vanilla Model | Ammo / Uses | Mode & Mechanics | Damage | ADS Zoom |
| :---: | :--- | :--- | :---: | :--- | :--- | :---: |
| **1** | **Arena Pickaxe** | Iron Pickaxe | Unlimited | Normal-speed mining of interior cover (floor, ceiling & glass walls protected) | — | — |
| **2** | **Knife** | Iron Sword | Unlimited | Fast close-quarters melee | `6.0` (`10.0` backstab) | — |
| **3** | **Handgun** | Bow | `12 / 36` | Semi-auto, pale-yellow spark tracer, light recoil | `4.5` body / `7.5` head | **1.5×** |
| **4** | **Assault Rifle** | Loaded Crossbow (Arrow) | `30 / 60` | 3-round burst, orange tracer, progressive spray bloom | `3.2` body / `5.5` head | **2×** |
| **5** | **Rocket Launcher** | Loaded Crossbow (Orange Firework) | `1 / 0` | Fast rocket; `4.5`-block crater & `7`-block blast radius (can self-damage) | Up to `24.0` splash | **2×** |
| **6** | **Sniper Rifle** | Loaded Crossbow (Red Firework + Glint) | `4 / 8` | Bolt-action, crimson laser + vapor trail, heavy recoil | `13.0` body / `22.0` (1-shot HS) | **~4.5×** (+ Spyglass) |
| **7** | **Frag Grenades** | TNT | `4` | Thrown in a gravity arc; **detonates on impact** (`3.2`-block crater, can self-damage) | Up to `18.0` splash | — |
| **8** | **SpeedPack** | Sugar | `1` (single-use) | **2× movement speed** (`0.624`) for 5 seconds | — | — |
| **9** | **SuperJump** | Rabbit's Foot | `1` (single-use) | **~8.5-block vertical jump** (Jump Boost VIII) for 5 seconds | — | — |

* **Hitmarkers & Impacts:** Landing a hit flashes a center-screen `×` hitmarker (**white** for body shots, **bold red** for headshots and backstabs). Bullets hitting walls spawn matching block-crack debris.

### 3. Mobility, Health & Stealth
* **+20% Faster Always-Running Speed:** Base run speed is boosted to `0.312` permanently, with hunger locked full.
* **Always-On 3× Normal Jump Height:** Continuous Jump Boost IV (~3.9 blocks) on every normal jump.
* **Zero Fall Damage:** Drop off 3-storey buildings, sniper cranes, and skybridges freely.
* **Out-of-Combat Health Regen:** Staying out of combat for **5 seconds** starts smooth regeneration, healing from 1 HP back to full 20 HP over **~15 seconds** (cancels immediately on taking damage).
* **Line-of-Sight Nametags:** Player nametags are hidden when behind solid/opaque blocks or sneaking, and appear normally when in plain view (or behind glass/fences/water).

### 4. On-Demand AI Soldier Bots
* **Disabled by Default (`0` Bots):** Bots never spawn unless you summon them with `/arena bots <1-10>`.
* **Player-Matched Mobility & Abilities:** Bots spawn as color-coded armored soldiers (`[BOT] Viper`, `[BOT] Ghost`, `[BOT] Nova`, etc.) with the **exact same +20% base speed, 3× normal jump height, single-use SpeedPack, single-use SuperJump, zero fall damage, and 5s out-of-combat regen** as real players.
* **Full Combat & Scoreboard Integration:** Bots patrol, flank, strafe, swap between Knife, Handgun, Assault Rifle, Sniper, and Frag Grenades based on range/ammo, fight both players and each other, and count toward the 20-kill scoreboard.

### 5. Built-In 8-Bit Retro Arcade Music
* **Zero Resource Pack Required:** Synthesizes 150 BPM chiptune tracks using Minecraft's native Note Block instruments (`bit`, `pling`, `bass`, `basedrum`, `snare`, `hat`) on the `RECORDS` channel (adjustable via your **Jukebox / Note Blocks** volume slider).
* **Two Looping 8-Bar Tracks:** *Neon Blaster* (C Major) and *Turbo Rush* (A Minor) rotate automatically on map change, plus an **8-bit victory fanfare** when someone hits 20 kills.

---

## Controls

| Action | Control |
| :--- | :--- |
| **Shoot / Swing Knife / Mine with Pickaxe** | `Left-Click` |
| **Toggle Aim Down Sights (ADS)** | `Right-Click` (auto-exits on slot switch, reload, empty ammo, or death) |
| **Reload Weapon** | `F` (Swap Offhand) or `Q` (Drop) — also auto-reloads when magazine hits 0 |
| **Throw Frag Grenade** | `Right-Click` or `Left-Click` while holding Slot 7 |
| **Activate SpeedPack / SuperJump** | `Right-Click` while holding Slot 8 or Slot 9 |

---

## Commands

| Command | Description |
| :--- | :--- |
| `/arena newmap` | Immediately generates a new random 128×128 arena from the 10-map rotation |
| `/arena restart` | Resets all scores, loadouts, and starts a fresh round |
| `/arena status` | Shows match state, active map, music track, player count, and active bot count |
| `/arena bots <1-10>` | Spawns the specified number of AI Soldier Bots and starts a Live Match |
| `/arena bots 0` *(or `off` / `clear`)* | Removes all AI bots immediately |
| `/music` | Toggles the 8-bit arcade soundtrack on or off for yourself |
| `/music next` | Skips to the other arcade music track |

---

## Quick Start (Docker Setup)

To keep your Vanilla survival world completely safe and lightweight, **ArenaPvP** runs in its own cloned Docker container (`soulshale-pvp`) with its own data volume (`soulshale-pvp-data`).

### Prerequisites
* Docker & Docker Compose
* No local Java or Maven installation required (`build.sh` compiles inside a temporary Maven container)

### 1. Unzip and Build the Plugin
```bash
unzip -o soulshale-arena-pvp-v12.zip -d /opt/soulshale-pvp
cd /opt/soulshale-pvp
chmod +x build.sh swap-mode.sh
./build.sh
```
This compiles `target/ArenaPvP-1.10.0.jar`.

### 2. Configure & Start the Container
Check `docker-compose.yml` to verify the host port (default `51555:25565`) matches your Vanilla container's port. Offline mode (`SOULSHALE_ONLINE_MODE=false`) and `SOULSHALE_MAX_PLAYERS=10` are pre-configured.

```bash
# Stop your Vanilla container first to free up the port
docker stop soulshale

# Start the PvP container
docker compose up -d
sleep 5

# Install the plugin and restart
docker cp target/ArenaPvP-1.10.0.jar soulshale-pvp:/data/plugins/
docker restart soulshale-pvp
```

> **Note:** On first boot with a `.jar` in `/data/plugins/`, Soulshale automatically downloads the Open Bukkit Layer and a Java runtime (~15–30 seconds). Watch progress with `docker logs -f soulshale-pvp` and look for `ArenaPvP v1.10.0 enabled!`.

---

## Swapping Between Vanilla and Arena PvP

Use `swap-mode.sh` to switch containers on the same port in seconds:
```bash
./swap-mode.sh pvp      # Switch to Arena PvP
./swap-mode.sh vanilla  # Switch back to Vanilla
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
docker cp target/ArenaPvP-1.10.0.jar soulshale-pvp:/data/plugins/
docker restart soulshale-pvp
```

---

## Project Structure

```text
/opt/soulshale-pvp/
├── pom.xml                                        # Maven build config (Paper API)
├── build.sh                                       # Dockerized Maven build script
├── docker-compose.yml                             # Cloned soulshale-pvp container config
├── swap-mode.sh                                   # One-command Vanilla <-> PvP switcher
├── .gitignore                                     # Excludes target/ build output
└── src/main/
    ├── resources/
    │   └── plugin.yml                             # Plugin metadata, /arena & /music commands
    └── java/com/sage222/arenapvp/
        ├── ArenaPvPPlugin.java                    # Entrypoint & command handler
        ├── ArenaGenerator.java                    # 10 distinct 128x128 glass-walled arenas
        ├── ArenaTheme.java                        # Block palettes & scenic themes
        ├── GameManager.java                       # Match loop, scoreboard, LOS nametags, regen
        ├── WeaponType.java                        # Weapon stats, models, tracers, recoil, ADS
        ├── WeaponListener.java                    # Hitscan raycasting, rockets, grenades, mining
        ├── BotManager.java                        # On-demand AI Soldier Bots (mobility & combat)
        ├── ArcadeMusicEngine.java                 # 150 BPM 8-bit Note Block music synthesizer
        ├── PlayerState.java                       # Per-player ammo, combat timer, consumables
        └── FxUtil.java                            # Version-safe sound & particle helpers
```

---

## Troubleshooting

* **`exec: "rm": executable file not found in $PATH`:** Soulshale's container is distroless. Use `docker run --rm --volumes-from soulshale-pvp alpine ...` to inspect or delete files in `/data`.
* **Checking Plugin Logs:** Run `docker logs --tail 50 soulshale-pvp` to inspect any `[ArenaPvP]` messages or Open Bukkit Layer output.
* **Offline-Mode (`online-mode=false`) Security:** If your server port is open publicly, consider enabling a whitelist so unverified players can't impersonate usernames.