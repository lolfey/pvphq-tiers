# PVPHQ Tiers

A client-side Fabric mod that looks up a player's [pvphq.com](https://pvphq.com) tiers from in-game.

```
/hqtiers <username>
```

opens a panel showing that player's **username**, the **regions they queue in**, and every
**ranked kit with its tier** — icon, kit name, and the tier in PVPHQ's own tier colour.

Running `/hqtiers` with no argument looks up your own account.

## Install

Requires **Minecraft 1.21.11**, **Fabric Loader**, and **Fabric API**.

Drop `pvphq-tiers-1.0.0.jar` into your `mods` folder. Client-side only — it does nothing on a
server, and servers cannot see it.

## How it works

Data comes from PVPHQ's public REST API — the same endpoints pvphq.com's own frontend calls,
no key or login involved:

| Endpoint | Purpose |
| --- | --- |
| `GET /api/v1/players/by-name/{name}` | profile, regions, ranked kits, tier colours |

Responses are cached for two minutes per player so repeated lookups don't hammer the site.
Lookups run off the render thread; the panel opens immediately and fills in when the reply lands.

Kits with no placement yet (`unranked`) are left out — only actual tiers are shown.

## Kit icons

Each kit is drawn with a vanilla item stand-in. Ids are resolved by name with fallbacks, so a
kit whose ideal item is missing in your Minecraft version drops to the next best one instead of
breaking.

| Kit | Item |
| --- | --- |
| Sword | Netherite Sword |
| Axe | Netherite Axe |
| Mace | Mace |
| Spear | Spear → Trident |
| UHC | Golden Apple |
| NethPot | Netherite Chestplate |
| Pot | Splash Potion |
| SMP | End Crystal → Totem of Undying |
| DiaSMP | Diamond Chestplate |
| Cart | TNT Minecart → Minecart |
| Vanilla | Iron Sword |

## Building

Needs a **JDK 21** on `JAVA_HOME`. The Gradle wrapper handles the rest:

```bash
./gradlew build
```

The finished jar lands in `build/libs/`.

CI builds every push and attaches the jar to the run. Pushing a `v*` tag also cuts a GitHub
release with the jar attached.
