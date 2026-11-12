<!--
Draft for the GitHub release of the first Ender IO build for Minecraft 26.3. The repository keeps no changelog file:
the release workflow takes the release body as the changelog for Maven, CurseForge, Modrinth and Discord (Discord
shows only the first 1000 characters, so the summary comes first). Copy everything below the line into the release.

Before publishing:
- Version number: gradle.properties still says versionSeries=8.2; new API is marked @ApiStatus.AvailableSince("8.3.0").
- Run the client checks (no client has been launched since the decoupling passes): ./gradlew :enderio:runClientScreenshotTests,
  :enderio:runClientData (must write 0 files), :enderio-modded-conduits:runClientData.
- Release from a branch named 26.3 (the target_commitish is shown as the Minecraft version in the Discord message).
- Check the optional dependency ids in .github/workflows/release.yml (Curios, Jade were added; Athena, Mekanism removed).
-->

---

**Ender IO for Minecraft 26.3 (NeoForge).** Requires Minecraft 26.3, NeoForge 26.3 and Java 25. Worlds from Ender IO
on 1.21.1 are upgraded automatically, **except Mekanism and Refined Storage conduits, which are removed** until those
mods release 26.3 builds. Back up your world before updating. Fabric support is in progress and not part of this
release.

## Requirements

- Minecraft **26.3**, NeoForge **26.3** (built against 26.3.0.102), **Java 25**.
- Optional: JEI 31.17+, Jade 26.3.5+, CC: Tweaked 1.121.0+, Curios 17.0.1+26.3, Applied Energistics 2 26.3.1-alpha+
  (ME conduits; AE2 needs GuideME).

## Updating a 1.21.1 world

Kept and upgraded:

- Machines: inventories (item names, enchantments and renamed items such as `chain` → `iron_chain` are upgraded),
  energy, IO configuration, redstone control (also the old 7.0 attachment format).
- Capacitor banks (multiblocks and their energy), travel anchors (names, icons, visibility), painted blocks (paint,
  also renamed blocks), soul vials and other stored souls (the entity data is upgraded), filters.
- Conduit bundles with item, fluid, energy, redstone and ME conduits, facades, connection settings and filters; the
  conduit networks re-form on load.
- Ender IO's saved data (conduit networks, travel targets, capacitor bank networks) is moved to the new location
  (`dimensions/<namespace>/<dimension>/data/enderio/`) on the first start; existing new files are never overwritten.

Lost or not handled:

- **Mekanism (chemical, heat) and Refined Storage conduits, and the Mekanism chemical filter, are dropped** from conduit
  bundles when the world loads (the rest of the bundle is kept and logged). They do not come back when those modules
  return. If you rely on them, keep playing on 1.21.1 for now.
- ME conduits need AE2 installed; without AE2 they are dropped like the above.
- Bundles in the old pre-7.1 conduit format that contain an unknown conduit fail to load as a whole.
- Legacy data files of modded dimensions with nested paths (`dimensions/<ns>/<a>/<b>`) are not moved.
- Ghost items in filters that still parse may keep 1.21.1-style values (e.g. a custom name shown as raw JSON).

Data packs and resource packs:

- Ender IO recipe JSON changed (sized ingredients, 26.x recipe format). Data packs that add or replace Ender IO recipes
  must be updated; regenerate them from the files in the jar.
- Ender IO's dynamic models are block state model types now (`enderio:painted_block`, `enderio:conduit`,
  `enderio:io_overlay`, `enderio:facade`, `enderio:fluid_tank_contents`); the 1.21.1 model loaders are gone. Resource
  packs overriding these models must use the new formats. The Enderios item model checks the name `soiredne`
  case-sensitively.

## Integrations

| Mod | State |
| --- | --- |
| JEI | Supported. All ten categories; recipe transfer for the alloy smelter, VAT, weather obelisk and fluid tank. One JEI plugin (`enderio:base`, previously also `enderio:machines`). |
| Jade | Supported. |
| CC: Tweaked | Supported (bundled redstone). |
| Curios | Supported (wireless charger, travel items and electromagnet in curio slots). |
| Applied Energistics 2 | Supported: ME conduits, dense ME conduits, AE2 facades. |
| Mekanism | **Not available** (no 26.3 build): chemical and heat conduits, chemical filter. |
| Refined Storage | **Not available** (no 26.3 build): RS conduit. |
| LaserIO, Almost Unified, FTB Ultimine, Athena (CTM) | **Not available** (no 26.3 builds). |

## Behaviour changes

Forced by Minecraft 26.3 / NeoForge 26.3:

- Weather obelisk: weather is server-wide now (vanilla moved weather to the server).
- Electromagnet and levitation staff tick on the server only.
- Powered spawner spawns with the `SPAWNER` spawn reason and normal spawn checks, like the vanilla spawner (e.g. no
  hostile mobs on peaceful).
- Slicer accepts any item tagged `#minecraft:axes` whose mining speed on logs beats a wooden tool.
- Solar panels follow the dimension's default world clock.
- Travel: the teleport event is posted on the server only.
- Item, fluid and energy transfer goes through NeoForge's new transactional transfer API; Ender IO machines may see
  change notifications for transfers another mod rolls back.
- Clients receive Ender IO's recipes through Ender IO's own sync (vanilla no longer sends recipes to clients).
- Config: the "common" configs are NeoForge `LOCAL` configs now; file names are unchanged.

Other changes:

- Soul vial: capturing a mob no longer also triggers the mob's own interaction (trading, horse inventory).
- JEI recipe transfer fills empty machine slots and tops up partly filled ones (it skipped empty slots before).
- Fixed: capacitor bank networks listed every block twice after a world load.
- Fixed: conduit bundles placed from structures or schematics had no networks.
- The hang glider is visible again: a gliding player shows a 3D glider (it was invisible in 1.21.1).

## Known issues

- IO configuration overlay: blocks without a block model (e.g. chests) are not shown as ghost neighbours. Same in 1.21.1.
- Capacitor banks never push energy upwards and energy conduits do not pull, so a bank directly below a conduit
  cannot feed it. Same in 1.21.1.
- Painting machine, stirling generator, capacitor bank and travel anchor screens have no title labels. Same in 1.21.1.
- Not tested yet: dragging JEI ghost ingredients into filters, AE2 facades and dense ME conduits in game.

## For addon developers

The API changed for 26.3 and for the upcoming Fabric version: capabilities are `BlockLookup`/`ItemLookup`, the
transfer interfaces come from endercore, and Ender IO's registration events use listener lists instead of the mod bus.
See [docs/addon-migration-26.3.md](https://github.com/Team-EnderIO/EnderIO/blob/26.3/docs/addon-migration-26.3.md).
