# Dark Wastes

A dark fantasy world type for **Minecraft 1.21.1, NeoForge**.

You spawn in the middle of a haven of normal (or Terralith) land, roughly 1000 blocks across.
Bare rock mountains ring it. Climb them and the ground does not come back down: it runs on
forever as a high plain of rock around Y=136.

> **Status: 0.1.0, untested in game.** The terrain code has been run in a standalone simulation.
> The mod has never been compiled against real Minecraft or launched. Expect that the first
> build or the first launch may report errors.

## What is out there

| Feature | How often |
|---|---|
| Rocky mountain rim and plateau, with mesa regions | everywhere outside the haven |
| Dried-up riverbeds (gravel, clay, coarse dirt) | common winding channels |
| Stone spikes, small / medium / large | common |
| Moss patches with a few mushrooms | uncommon, more often in riverbeds |
| Massive caverns with a walkable entrance, a Cyclops and a chest | rare |

* The Nether and the End cannot be entered. Portals do not light and eyes of ender cannot be
  placed in End portal frames.
* Ores generate as in vanilla.
* No snow or rain in the wastes.
* Cavern chests always hold blaze rods, nether wart and soul sand, so brewing still works.

## Requirements

| Mod | Needed? |
|---|---|
| NeoForge 21.1.248 or newer | yes |
| Ice and Fire: Community Edition 2.2.2 for 1.21.1, plus its own dependencies (Uranus, Jupiter) | yes |
| Terralith (the datapack, or the mod with Lithostitched) | optional |
| Iron's Spells 'n Spellbooks, plus GeckoLib, playerAnimator, Curios, Iron's Lib | optional |
| Better Combat, plus playerAnimator, Cloth Config | optional |
| Simply Swords, plus Architectury API, Fzzy Config | optional |

## Building the jar

You need to build the mod yourself. Use either option.

**On your computer** (needs Java 21 and an internet connection):

```
./gradlew build          (Windows: gradlew.bat build)
```

**On GitHub** (nothing to install): put the contents of this folder at the top level of a new
repository, open the *Actions* tab, wait for the *Build* run to finish, and download the
`darkwastes-jar` artifact.

Either way the jar is named `darkwastes-1.21.1-neoforge-0.1.0.jar` (on your computer it is in
`build/libs/`). Put it in your `mods` folder with the mods above.

If the build fails, the first error lines in the output are what is needed to fix it.

## Creating a world

The haven only exists in worlds made with the **Dark Wastes** world type.

* **Single player:** Create New World → *World* tab → *World Type* → **Dark Wastes**.
* **Server:** in `server.properties`, before the world is first generated:
  `level-type=darkwastes\:dark_wastes`

Use a new world. Minecraft may show an "experimental settings" warning, most likely because the
world type adds a small marker dimension that is how the mod recognises its own worlds.

A successful start writes two lines to the log:

```
Dark Wastes haven centered at x=..., z=...
Dark Wastes terrain applied to the Overworld
```

The haven is centered on the most land-heavy spot near 0,0 for your seed, so it may not be at
0,0 exactly. World spawn is set there. The center is saved in `darkwastes_haven.properties` in
the world folder; do not change it after chunks have generated.

## Compatibility notes

* **Terralith:** Terralith's terrain and biomes appear inside the haven. Outside it, the Dark
  Wastes replaces them.
* **Iron's Spells 'n Spellbooks:** cinder essence normally comes from the Nether, so cavern
  chests can hold it, along with some materials and inks. Iron's necromancers and mithril ore
  target all Overworld biomes, so they also appear in the wastes.
* **Better Combat:** needs nothing special.
* **Simply Swords:** cavern chests can hold its weapons and runes. Simply Swords also adds its
  own loot to chests.
* Netherite and End-only items are not obtainable.
* Other mods that replace the Overworld chunk generator will not work with this world type.

## Tuning

| Setting | File | Default |
|---|---|---|
| `HAVEN_RADIUS` haven size | `terrain/Layout.java` | 500 |
| `EDGE_WOBBLE` how irregular the edge is | `terrain/Layout.java` | 45 |
| `RIM_WIDTH` depth of the mountain band | `terrain/Layout.java` | 200 |
| `PLATEAU_Y` height of the rock plain | `terrain/Layout.java` | 136 |
| `CAVERN_CELL`, `CAVERN_CHANCE` cavern rarity | `terrain/Layout.java` | 1100, 0.6 |
| `SMALL`, `MEDIUM`, `LARGE` spike spacing, chance, size | `terrain/Decorator.java` | |
| `MOSS_CELL`, `MOSS_CHANCE` moss rarity | `terrain/Decorator.java` | 64, 0.12 |

Cavern loot is in `src/main/resources/data/darkwastes/loot_table/chests/cyclops_cavern.json`.

## First test checklist

1. The game starts and the world is created.
2. Both log lines above appear.
3. You spawn on land, with mountains around you at a distance.
4. `/locate biome darkwastes:wastes` finds the wasteland, and F3 shows a `darkwastes` biome there.
5. Spikes, riverbeds and moss are visible on the plain.
6. In creative or spectator, find a cavern (typically 1000 blocks or more away) and check for
   the Cyclops and chest.
7. Quit and reload the world; the terrain at new chunks still matches.
