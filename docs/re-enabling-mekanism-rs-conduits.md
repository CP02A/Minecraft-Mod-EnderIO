# Re-enabling the Mekanism and Refined Storage conduits

The `enderio-modded-conduits` addon has three integrations: AE2 (ME conduits, live on 26.3), Mekanism (chemical
conduits, heat conduit, basic chemical filter, LaserIO chemical filter compat) and Refined Storage (RS conduit). The last
two are **disabled on 26.3** because Mekanism and Refined Storage had no 26.3 builds when the port was done. This is
the step-by-step guide to bring them back. Read `docs/port-26.3-notes.md` ("Integrations", "World migration") first.

Players do not lose these conduits in the meantime: bundles keep them as **hidden conduits** (see
[How hidden-data restoration works](#how-hidden-data-restoration-works)). Re-enabling a module is all it takes to get
them back; no migration code is needed, as long as the conduit ids and data formats stay as they were on 1.21.1.

## 1. Check that the mods exist for 26.3

| Mod | Maven coordinates (`gradle/libs.versions.toml`) | Repository (`settings.gradle.kts`) | Last checked (2026-11-11) |
| --- | --- | --- | --- |
| Mekanism | `mekanism:Mekanism:<mc>-<version>` (alias `libs.mekanism`, API jar: classifier `api`); the version has the Minecraft version in front, so `versions.mekanism` and `versions.mekanismMod` (for the `neoforge.mods.toml` range) are separate | modmaven (`https://modmaven.dev`, group `mekanism`) | latest `1.21.1-10.7.19.85`, no 26.x |
| Refined Storage | `com.refinedmods.refinedstorage:refinedstorage-neoforge` (alias `libs.refinedStorage`; the module also uses `refinedstorage-neoforge`'s API classes `RefinedStorageNeoForgeApiImpl`, `NetworkNodeContainerProvider`) | `https://maven.creeperhost.net` (group `com.refinedmods.refinedstorage`) | latest `3.2.1`, for 26.1.2 |
| LaserIO (optional, only for the Mekanism module) | `curse.maven:laserio-626839:<file id>` (alias `libs.laserio`, a CurseForge file id) | CurseMaven | latest `1.10.2`, for 26.1.2, CurseForge only |

The versions in `libs.versions.toml` are still the 1.21.1 ones (`mekanism = 1.21.1-10.7.16.82`,
`refinedStorage = 2.0.0`, `laserio = 5648871`). Update them to the first 26.3 builds. RS 3.x is a different major
version than the 2.0 the module was written against; expect API changes there (see step 4).

**Fabric.** `enderio-modded-conduits` is NeoForge only (`docs/fabric-port-plan.md`: AE2 has no Fabric build).
Mekanism has never had a Fabric build. Refined Storage 2+ publishes `refinedstorage-fabric`, so an RS-only Fabric
addon would be possible, but it would need a Fabric build of the addon (none exists) and is out of scope here. On
Fabric every modded conduit (ME, Mekanism, RS) of a world moved from NeoForge stays a hidden conduit; that is
tested by the shared game tests (step 7), nothing else to do.

## 2. Where the disabled code is

Search for `TODO(26.3)` in `enderio-modded-conduits`; every place is listed here.

| What | File | State |
| --- | --- | --- |
| Source exclusions | `enderio-modded-conduits/build.gradle.kts`, `sourceSets.main.java` | excludes `common/modules/mekanism/**`, `client/modules/mekanism/**`, `common/modules/refinedstorage/**` |
| Datagen exclusion | same file, `sourceSets.datagen.java` | excludes `datagen/client/ModdedConduitsItemModelProvider.java` (only the chemical filter item model) |
| Dependencies | same file, `dependencies` | Mekanism (`compileOnly` api jar + `runtimeOnly`), Refined Storage and LaserIO are commented out |
| Common module registration | `src/main/java/com/enderio/modded_conduits/common/ModdedConduits.java` | `CONDUIT_MODULES` entries for `ModuleModIds.MEKANISM` and `ModuleModIds.REFINED_STORAGE` are commented out |
| Client module registration | `src/main/java/com/enderio/modded_conduits/client/ModdedConduitsClient.java` | `CLIENT_MODULES` entry for `MekanismClientModule` is commented out |
| Language keys | `src/datagen/java/com/enderio/modded_conduits/datagen/client/ModdedConduitsLanguageProvider.java` | `addMekanismTranslations`/`addRefinedStorageTranslations` are kept as a comment |
| Item model provider | `src/datagen/java/com/enderio/modded_conduits/datagen/ModdedConduitsDataGen.java` | not added; `ModdedConduitsItemModelProvider` is 1.21.1 code (excluded) |
| Mod metadata | `src/main/templates/META-INF/neoforge.mods.toml` | still lists `mekanism` and `refinedstorage` as optional dependencies (ranges from `mekanism_version_range`, `refinedstorage_version_range`); check the ranges |
| Module sources | `common/modules/mekanism/` (chemical, heat, chemical filter, LaserIO), `client/modules/mekanism/` (screens, tooltip), `common/modules/refinedstorage/` | excluded, partly adapted (see step 4) |
| Textures | `src/main/resources/assets/enderio/textures/block/conduit/{chemical,pressurized_chemical,ender_chemical,heat,rs}.png`, `textures/gui/sprites/conduit_icon/*.png`, `textures/gui/chemicalbackground.png` | still there, nothing to restore |
| Release workflow | `.github/workflows/release.yml` | Mekanism was removed from the optional dependency ids; add it back |

The conduit ids are `enderio:chemical`, `enderio:pressurized_chemical`, `enderio:ender_chemical`, `enderio:heat`
(`MekanismModule`) and `enderio:rs` (`RefinedStorageCommonModule.ConduitKeys`); connection config types
`enderio:chemical`, `enderio:heat`, `enderio:rs`; node data type `enderio:rs`. **Keep these ids**: hidden conduits in
players' worlds are stored under them.

## 3. Turn the module back on

1. Uncomment the dependencies in `enderio-modded-conduits/build.gradle.kts` (and update the versions, step 1).
2. Remove the `exclude(...)` lines for the module from `sourceSets.main` (and the item model provider from
   `sourceSets.datagen` for Mekanism).
3. Uncomment the module entries in `ModdedConduits.CONDUIT_MODULES` and `ModdedConduitsClient.CLIENT_MODULES`.
4. Compile: `./gradlew :enderio-modded-conduits:compileJava`. Fix what step 4 lists.

## 4. APIs the modules still need adapting to

The modules were written for 1.21.1 and only partly touched during the port (`refactor(port): Move the conduit
capability API to platform lookups`). `docs/addon-migration-26.3.md` describes each change with before/after code.

- **`ConduitCommonModule`**: `buildConduitConditions` is gone; pass the condition to
  `BootstrapContext#register(key, value, new ModLoadedCondition("mekanism"))` in `bootstrapConduits` (see
  `AE2ConduitsModule`). `buildRecipes(RecipeOutput)` has no `HolderLookup.Provider` parameter any more: get registries
  through `recipeOutput.lookup(...)`, and build results with `ConduitBlockItem.templateFor` (as AE2 does). Recipe
  outputs: `recipeOutput.withConditions(...)` still exists.
- **`BlockLookup` conduit API** (addon migration "Capability access from a conduit", "Exposing through the conduit
  bundle"): conduits query neighbours with `ConduitCapabilityAccessor#getSidedCapability(BlockLookup, Direction)`.
  `MekanismModule.Capabilities` already has `CHEMICAL_LOOKUP`/`HEAT_LOOKUP` (`Services.LOOKUPS.sidedBlock`) and the
  chemical/heat conduits and tickers use them; the raw `BlockCapability`s stay for registering capabilities. The RS
  conduit exposes RS's network node capability through `NeoForgeConduitCapabilities.lookup(...)`, and
  `Conduit#proxyCapability` takes a `BlockLookup` and a `ConnectionReader` (the node-only overload is gone). Check
  `RSConduit#proxyCapability` against the new signature.
- **`TransferAdapters` is removed.** Ender IO's own transfer code goes through `Services.TRANSFER` (endercore
  `IItemHandler`/`IFluidHandler`/`IEnergyStorage`). Mekanism's chemical and heat handlers are Mekanism API types and do
  not go through it, so only code that touches items/fluids/energy needs `Services.TRANSFER` (e.g. a filter
  inventory). Item capabilities of the chemical filter (`ItemCapability`s in `MekanismModule.Capabilities`,
  `registerCapabilities`) should move to item lookups (`Services.LOOKUPS`, like `EnderIOCapabilities.FILTER_MENU_PROVIDER`
  in enderio) so the filter registers the way Ender IO's own filters do.
- **Client listener-list events** (addon migration "API events: listeners instead of the mod bus"):
  `RegisterConduitScreenTypesEvent` is registered through `RegisterConduitScreenTypesEvent.LISTENERS.addListener(...)`
  (already done in `MekanismClientModule`); `RegisterMenuScreensEvent` and
  `RegisterClientTooltipComponentFactoriesEvent` are still NeoForge mod-bus events.
- **26.x GUI rendering** for the Mekanism screens: `ChemicalConduitScreenType`, `HeatConduitScreenType`
  (`renderLabels` takes `GuiGraphicsExtractor`; `drawString` is `text`, colours need an alpha byte: `0xFF404040`, not
  `0x404040`), `EnderChemicalFilterScreen` and `ClientEnderChemicalFilterTooltip`. Both of the latter call
  **`RenderSystem.setShaderColor`** to tint the chemical sprite, which no longer exists in 26.x: pass the colour to the
  blit instead (`GuiGraphicsExtractor#blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h, ARGB.opaque(color))`)
  and remove the reset call. Screens extend vanilla's `AbstractContainerScreen` with the 26.x signatures (see the
  ported filter screens in enderio, e.g. `FluidFilterScreen`). `:enderio:checkClientSources` (part of `check`) also
  checks the addon's client sources for colours without alpha and missing sprites.
- **Mekanism API** itself will have changed for 26.x (`ChemicalStack`, `IChemicalHandler`, `MekanismAPI`): follow
  the compile errors.
- **Refined Storage 3.x** API (`RefinedStorageApi`, `NetworkNodeContainerProvider`, `InWorldNetworkNodeContainer`,
  `GridNetworkNode`): `RSConduitNodeData` and `RSConduit` were written for RS 2.0.
- **LaserIO** (`MekanismLaserIOCompat`): optional; registers the chemical filter capability for LaserIO's filter. Keep
  it behind `ModList.get().isLoaded("laserio")`. Note the open bug in `docs/backport-1.21.1-security.md` (the
  compare-components flag looks inverted).

## 5. Restore the datagen output

When the modded-conduits datagen was regenerated on 26.3, the Mekanism/RS output was deleted (each run purges the
files its providers did not write). With the modules back:

1. Restore the language entries in `ModdedConduitsLanguageProvider` (uncomment, adapt to the current `add` helpers).
2. Port `ModdedConduitsItemModelProvider` (only the `basic_chemical_filter` item model) to the vanilla
   `ModelProvider` like enderio's `EIOModelProvider`, register it in `ModdedConduitsDataGen` on `GatherDataEvent.Client`,
   and remove its datagen exclusion. 26.x also needs an item definition (`assets/enderio/items/basic_chemical_filter.json`).
3. Run `./gradlew :enderio-modded-conduits:runClientData`.
4. Compare with 1.21.1: `git diff --stat 1.21.1 HEAD -- enderio-modded-conduits/src/generated` should only show format
   changes for these files. Expected back: `data/enderio/enderio/conduit/{chemical,pressurized_chemical,ender_chemical,heat,rs}.json`
   (each with a `neoforge:conditions` `mod_loaded` entry), the recipes and advancements `mek_basic_pressurized_tube`,
   `mek_advanced_pressurized_tube`, `mek_elite_pressurized_tube`, `mek_basic_pressurized_tube_upgrade`,
   `mek_advanced_pressurized_tube_upgrade`, `mek_advanced_thermodynamic_conductor`, `mek_chemical_filter`,
   `rs_conduit`, the `basic_chemical_filter` item model, and the lang keys (conduit names, chemical filter,
   `tooltip.enderio.conduit.chemical.*`).
5. Commit only the modded-conduits `src/generated` changes that belong to the modules.

## How hidden-data restoration works

`ConduitBundleBlockEntity#loadAdditional` parses each entry of the bundle's `Conduits` list with `Conduit.CODEC` (a
registry reference into the `enderio:conduit` datapack registry). An entry whose conduit is not registered (the module
is off, the mod is missing, or the datapack entry's `mod_loaded` condition failed) becomes a **hidden conduit**
(`content/conduits/bundle/HiddenConduits`):

- its `Conduits` entry, its `Connections` entry (all six sides, configs, filter inventories) and its `NodeData` entries
  are kept as raw NBT, with their positions in those lists;
- on save they are written back at the same positions, so with unchanged visible conduits the lists hold exactly
  what was loaded (compound key order aside, which depends on the NBT map implementation, e.g. with Lithium);
- they are server-only (the update tag only carries `HiddenConduitCount`), render nothing, add no shapes or collision,
  have no network node, never connect, tick or transfer, and drop nothing;
- they count towards `MAX_CONDUITS` (9), so the bundle is never overfull when they return;
- breaking or wrenching away the last visible conduit (or the facade of a bundle without visible conduits) removes
  the bundle; the hidden conduits are lost then, with a WARN log line (`ConduitBundleBlockEntity#clearContent`). Their
  items cannot be dropped (the item does not exist). A bundle with only hidden conduits has the outline of an empty
  bundle (so players can find and break it) and no collision.

Once the module registers the conduit again, the next load of the chunk parses the entry normally: the conduit is in
the bundle with its connection statuses, configs and inventories; its node is created from the bundle's `NodeData`
(the conduit network saved data dropped its network while the conduit was unknown: "Errors loading conduit network
data" in the log once per level), and `onLoad` reconnects it on every side, which re-forms the networks. A connection
config that cannot be read is logged and replaced by the default instead of failing the bundle.

Keep the **ids and codecs compatible with 1.21.1** (`ChemicalConduitConnectionConfig`, `HeatConduitConnectionConfig`,
`RSConduitConnectionConfig`, the chemical filter component `enderio:chemical_filter`): the hidden data is still in the
1.21.1 format. Item stacks inside it (filters) were upgraded by Ender IO's legacy item fixer when the bundle was first
loaded on 26.3 and are stamped; the chemical filter's data component is not touched by vanilla's fixer.

## 6. Verify the restoration

1. Unit check of the mechanism (already in the shared game tests, nothing to change):
   `enderio/src/gametest/java/com/enderio/enderio/gametests/conduits/HiddenConduitTests.java` loads a 1.21.1 bundle
   with Mekanism and RS conduits (`src/gametest/resources/enderio_tests/legacy_1_21_1/conduit_bundle_modded.snbt`),
   checks several save/load cycles, the visible conduits, the limit, wrench, probe and breaking, and restores a
   test-only conduit (`data/enderio_test/enderio/conduit/revived_conduit.json`) that is hidden first.
2. Add a game test to `enderio-modded-conduits/src/gametest` (with Mekanism/RS on the run's classpath) that loads
   `conduit_bundle_modded.snbt` (copy it, or read it from enderio's test resources) into a bundle and checks that
   `enderio:pressurized_chemical` and `enderio:rs` are real conduits again: `getHiddenConduitCount() == 0`,
   `ChemicalConduitConnectionConfig` on the south side with `extract_channel` blue and `active_with_signal`, the
   basic chemical filter in slot 0 of the south connection with hydrogen, and the RS conduit's west side disabled.
3. In game (NeoForge client): open a 1.21.1 world with these conduits on 26.3 **without** the module (they are
   hidden, the rest works), save, quit, then start with the module and the mods: the conduits are visible, connected,
   and move chemicals / join the RS network.

## 7. Tests and runs

- `./gradlew build` (includes `:enderio:checkClientSources` and `ClientResourceCoverageTests`, which checks every
  conduit's icon, textures and name, so the lang keys and sprites must exist).
- `./gradlew :enderio:runGameTestServer` (addon loaded without AE2/Mekanism/RS: the conduits must stay hidden and
  harmless), and with `-PgametestWithAe2`.
- `./gradlew :enderio-modded-conduits:runGameTestServer` with the new Mekanism/RS game tests (add the mods to the run
  like AE2: `runtimeOnly`, and check what Mekanism needs at runtime).
- `./gradlew :enderio-fabric:runGametest`: the shared `HiddenConduitTests` run there too; the addon does not exist on
  Fabric, so modded conduits stay hidden.
- `./gradlew :enderio-modded-conduits:runClientData` (step 5).
- A client run for the Mekanism screens (`ChemicalConduitScreenType`, `HeatConduitScreenType`, the chemical filter
  screen and tooltip) and the conduit textures.
- Update `docs/port-26.3-notes.md` ("Integrations", "World migration"), `docs/release-notes-26.3.md` (integrations
  table, "Updating a 1.21.1 world") and the release workflow's optional dependencies.
