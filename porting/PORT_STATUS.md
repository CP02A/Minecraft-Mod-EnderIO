# Ender IO → Minecraft 26.3 + Fabric multiloader: port status

Handoff notes for continuing the port in a fresh session. Branch: `port/26.3` (from `1.21.1`).
Delete the `porting/` folder before merging.

## Goal and agreed decisions

1. Port to NeoForge **26.3** first, module by module: `endercore` → `enderio` → `enderio-modded-conduits`.
2. Then restructure into a **MultiLoader-Template layout** (`common` + `neoforge` + `fabric` subprojects, MDG + Loom).
   Not Architectury.
3. Third-party integrations without 26.3 builds are **disabled as stubs**. Re-enable JEI once the core compiles.
4. Commit at milestones. Commit messages end with the `Co-Authored-By` / `Claude-Session` lines.

Versions: Minecraft 26.3, NeoForge 26.3.0.102, Java 25, MDG 2.0.148, Gradle 9.8.2, JEI 31.17.0.109.
Fabric: Loader 0.20.1, Fabric API 0.166.2+26.3, Loom 1.19.4 (Java 25 Gradle daemon). No Parchment (26.x is unobfuscated).

## Current state (as of the decoupling pass 3 merge and shimReport 0, 2026-11-12)

**Glider merge verified, JEI transfer errors fixed, client-run leftovers fixed (2026-11-12, NeoForge client).** On the
merged tip 9ebd2e8a5 (glider branch + NeoForge client-run fixes) before any change: `./gradlew build` green. Then:
- **JEI "Recipe Transfer helper ... does not work for container AlloySmelterMenu ... not able to move items out of
  Crafting Slot number 1" (123 ERRORs)**: root cause in JEI 31's `BasicRecipeTransferHandler#getInventoryState`, which
  requires `Slot#allowModification` (`mayPickup && mayPlace(getItem())`) for every *filled* recipe slot. `mayPickup` was
  fine; `mayPlace` was false on the client because the client's alloy smelter was in FURNACE mode: the mode was never
  synced (not in the update tag; `loadAdditional` read the missing key as ordinal 0 = FURNACE; the client menu's mode
  sync slot was standalone and never reached the block entity), and in FURNACE mode `acceptSlotInput` refuses mixed
  alloy inputs. Same in 1.21.1. Fix: the mode is in `saveAdditionalSynced`, only read when present, and the client menu's
  mode slot reads/writes the client block entity. Also the crafter's JEI handler no longer logs a WARN for every
  non-shaped/shapeless crafting recipe (it uses JEI's 3x3 slot views for them). The `jei` scenario now asks every Ender
  IO transfer handler (alloy smelter, VAT, weather obelisk, fluid tank, SAG mill, slice'n'splice, soul binder, enchanter,
  crafter) about every recipe of its category with filled input slots (`jei-transfer-all-*`, 0 internal errors, 2240
  crafting recipes included), and `LogScanner` fails the run on JEI transfer ERRORs for `com.enderio` menus. The log is
  clean (0 such errors).
- **Leftovers that were also in 1.21.1, now fixed**: redstone filter screens have a title (the filter's name), the back
  button (closes, like hand-opened filters) and the "Inventory" label (`RedstoneFilterScreen` base); the levitation
  staff tooltip has its fluid line ("500/1000 mb of Vapor of Levity"); the conduit probe's copy message is one line
  ("Copied data: Energy Conduit, Item Conduit") with each conduit's settings as hover text (it was 20+ lines, more than
  the chat shows). References updated after checking by eye: `gui_filter_redstone_count`, `gui_filter_redstone_or`,
  `gui_filter_redstone_timer`, `item_tooltip_levitation_staff`, `conduit_probe_copied`. All 1.21.1-relevant fixes are
  in `docs/backport-1.21.1-security.md`.
After the fixes: `./gradlew build` green, `:enderio:runGameTestServer` **94/94**, `:enderio:runClientScreenshotTests`
**all shots pass** (incl. both glider shots and the JEI checks; 0 JEI transfer errors in the log). One full run had
`jei_transfer_vat` 3.4 % off with a different camera pitch (no code change between it and the passing runs before and
after; the camera after JEI's click-area screen seems to pick up stray mouse movement while another client runs on the
machine). If it recurs, check the camera state after `clickArea`.

**NeoForge client verified again (2026-11-12, first client run since ea048c300).** On the merged tip 368748818 (all
changes listed under "Still needs a client run" below, plus `ClientServices`, `EnderModelData`, level-aware model
wrapping, listener-list client events, the 9 `PlatformClient` methods, the endercore slot overlay mixin, the decorator
change, the GUI audit fixes, the JEI listener priority, the conduit landing effects fix and the block item feature
flags): `./gradlew build` green; `:enderio:runClientData` wrote **0 of 5981 files**; `:enderio:runClientScreenshotTests`
**all 41 existing shots match their references** (no regression, no reference changed) incl. the JEI checks. The six new
scenarios (48 shots, not 40) were checked image by image and now have references: **89/89 pass**, also when the
references come from a filtered run. Fixed on the way (commits `fix(port)`/`test(port)` after 368748818):
- glass items: the "blocking" lighting icon covered the stack count (1.21.1 drew icons at z 199 under the count; 26.x
  lifts later elements above overlapping text) -> `GlassIconDecorator` redraws the count;
- drain screen: range value drawn outside the screen (leftPos/topPos added inside `extractLabels`; also in 1.21.1);
- conduit probe tooltip: the three probe lang values were shuffled in `EIOLanguageProvider` (also in 1.21.1), so it
  read "Mode Probe" in copy/paste mode; `runClientData` then wrote exactly `en_us.json`;
- **dev client crashed with Jade** ("Data providers cannot implement IComponentProvider"): the soul bound Jade
  provider is split into `SoulBoundDataProvider` + `SoulBoundComponentProvider`. `runClient` (JEI, Jade, CC: Tweaked,
  Curios) now reaches the title screen; its log has only the known cosmetic sprite warnings and a CC: Tweaked model;
- harness: the missing-texture detector flagged the big item filters' own magenta (`#FF26FF`), green bound tightened;
  the drain's tank is set directly (it only accepts the fluid it drains); all_machine_guis/item_bars/conduit_probe
  were order-dependent (decoration glass row at |x| 17-18 outside `Scene.reset`, a hovering creative camera).
Then `:enderio:check` green and `:enderio:runGameTestServer` **94/94**. Checked and fine: conduit screens (labels,
filter slot, tooltip), all machine screens (slot overlays, capacitor hint animation, tanks), filter screens and slot
list tooltips, yeta wrench IO cycling (world overlay and screen), probe models/chat/tooltip, energy and fluid item bars
(HUD and inventory). Known, not port regressions (same in 1.21.1): redstone filter screens have no title/back button;
the levitation staff tooltip has no fluid line; `conduit_probe_copied` shows only the end of the long chat message.
Open: the `jei` scenario logs 123 JEI ERRORs "BasicRecipeTransferInfo does not work for AlloySmelterMenu ... not able
to move items out of Crafting Slot number 1" when the alloy smelting recipe screen opens over the machine (since the
11-11 21:11 run, before ea048c300; transfers themselves pass). Likely endercore `SlotItemHandler#mayPickup` returning
false for an empty slot (JEI checks `allowModification`); not investigated further. (All of these are fixed now, see
the entry above; the JEI cause was the client's alloy smelter mode, not `mayPickup`.)

**First Fabric client runs** (plan section 12.5, branch `worktree-agent-a4055135f30d7c08d`, on `port/26.3`
368748818): `:endercore-fabric:runClientGametest` passes (gold model-data block, HUD layer, tinted fluid);
`:enderio-fabric:runClientGametest -PscreenshotTests=all` passes with 79 screenshots, each within 2 % of NeoForge's
reference where one exists; `-PwithIntegrations -PscreenshotTests=jei,integrations` passes (JEI: 10 categories with
the server's counts, transfers, click areas, ghost handlers; JEI shots within 0.6 % of NeoForge's; Jade on a facade
shows the facade block; Trinkets shows both charm slots); `-PwithSodium` passes (Sodium only shades next to
light-blocking glass differently); `runClient -PendercoreStopAfterStart` clean. Fixed: range particle render type name
(client crash), NeoForge composite block models and fluid container item models on Fabric (endercore-fabric
`FabricCompositeModel`/`FabricFluidContainerItemModel` + `ModelDiscoveryMixin`; buildSrc `NeoForgeAssetTranslator`),
filter menus opened through `Services.MENUS` (no filter screen opened on Fabric), water tint, the Jade soul-bound
provider split (client crash with Jade; **also on NeoForge**), the Trinkets charm slot name, and the client test
harness (NeoForge's test world and player name, JEI scenario on Fabric, Fabric-only `fabric_models` and
`integrations` scenarios, a magenta false positive of the missing-texture check). Fabric has its own screenshot
references (`enderio-fabric/src/clientGametest/references`, 95 images). Checkpoints: `./gradlew build` and buildSrc
tests green, `:enderio-fabric:runGametest` 117/117 (with and without `-PwithIntegrations`), `:enderio:runGameTestServer`
94/94.

**Merged tip verified and compat launch tests** (plan section 12.4, server side, no client launched): after merging
the review follow-ups and the Fabric client pass (`7ad01ca1b`): `./gradlew build` green, `:enderio:runGameTestServer`
92/92, `:endercore-fabric:runGametest` 27/27, `:enderio-fabric:runGametest` 17/17 (incl. the lookup invalidation
conduit test), `:enderio-fabric:test` 14/14; no fixes needed. Rule 8 launch tests: `:enderio-fabric:runCompatServer`
(FCAP, Create Fly, Lithium, FerriteCore, Alternate Current, Architectury, Balm, Puzzles Lib, Collective, GeckoLib,
TerraBlender: 0 problems, 0 findings), `:enderio-fabric:runCompatGametest` (the Fabric game tests with those mods:
17/17), `:enderio:runCompatServer` (NeoForge: AE2, Powah, SecurityCraft, Lithium, ... : 0 problems). Log check:
`CheckLaunchLogTask`. The Fabric compat launch runs on CI (`fabric-gametests`). Puzzles Lib is left out on NeoForge
(crashes NeoForge 26.3.0.102 by itself, see the plan). **After also merging the server-gaps, server-leftovers
and integrations branches**: build and buildSrc tests green, `:enderio:runGameTestServer` 93/93,
`:endercore-fabric:runGametest` 27/27, `:enderio-fabric:runGametest` 116/116 with and without `-PwithIntegrations`,
both dedicated-server smoke runs and all three compat runs clean (compat game tests 116/116).

**Hidden conduits and the farming station flag** (branch `worktree-agent-a2dfcf4501a17f361`, on top of `2079ce6cd`):
bundles keep conduits that are not registered (Mekanism/RS while their modules are off, ME without AE2, every modded
conduit on Fabric) as hidden conduits instead of dropping them, and restore them once the conduit is registered again
(details and decisions: "World migration"; guide for the modules: `docs/re-enabling-mekanism-rs-conduits.md`). Also
fixed: breaking an empty bundle (no conduits, no facade) threw in `ConduitBundleBlock#onDestroyedByPlayer`. The
`enderio:farming_station` flag and pack are removed on both loaders (`RetiredFeatureFlags` + shared
`LevelStorageSourceMixin` keep old worlds' other experiments). The Fabric bridge generator skipped shared tests whose
`@TestHolder` description contained a `;` (fixed). Tests: shared `conduits/HiddenConduitTests` (6) and two new
`FeatureFlagItemTests`, Fabric `FeatureFlagGameTests` updated. Checkpoints: `:enderio:runGameTestServer` **101/101**,
`:enderio-fabric:runGametest` **125/125**, `./gradlew build` green, `:enderio-modded-conduits:runGameTestServer` passes
(ME conduit), `:enderio:runClientData` only drops the farming station experiment's lang key. No client launched.

**Block items follow their block's feature flag** (branch `worktree-agent-a83bbf49262af627f`, on top of 12.3): not a
port regression (1.21.1 also used `registerSimpleBlockItem`, which copies no flags; 1.21.1 vanilla set item flags by
hand, 26.3 vanilla's `Items.registerBlock` copies `block.requiredFeatures()`). `EIOBlocks.registerWithItem` (both
overloads) now builds the item properties with endercore's `ItemDeferredRegister.blockItemProperties` (description
prefix + block features, like vanilla), and `ItemDeferredRegister` overrides `registerSimpleBlockItem` the same way.
The Fabric shim's `registerSimpleBlockItem` now applies `useBlockDescriptionPrefix` like NeoForge's. With the flag off,
enderface/niard items are disabled: hidden from the creative tab, recipe displays filtered, `CraftingMenu` gives no
result, loot drops filtered (all vanilla runtime gates on the item's flags). Data unchanged (no datagen re-run
needed): vanilla 26.3 relies on those gates for main-pack data; moving the niard recipes into the feature pack would
be optional polish. The farming station's block has no flag (as in 1.21.1), so its item has none either (its leftover
flag and pack were removed later, see "World migration"). Test:
shared `content/FeatureFlagItemTests` (both loaders).

**enderio on Fabric, teleport parity, feature flags, landing effects** (plan section 12.3, branch
`worktree-agent-ae9068a3bc1be8be2`, on top of the 12.2 branch; server side only, no client launched):
endercore-fabric fires `ENTITY_TELEPORT` for exactly NeoForge 26.3's `EntityTeleportEvent` set, one `TeleportCause`
per NeoForge subclass (`ENDER_PEARL`, `ITEM_CONSUMPTION`, `ENDER_ENTITY` incl. shulkers, `COMMAND`,
`SPREAD_PLAYERS_COMMAND`, `MOD`; `RANDOM` removed: cats/other mods' `randomTeleport` fire nothing, as on NeoForge); a
cancelled pearl now skips the endermite roll, damage and sound like NeoForge. **Feature flags: real custom flags on
Fabric** (endercore-fabric `FeatureFlagsMixin` + `FabricFeatureFlags`, declared via
`custom."endercore:feature_flags"` in `fabric.mod.json`, same `META-INF/feature_flags.json` as NeoForge): enderface/
niard (and the since removed farming station flag) are off by default, the feature packs are registered again (Data Packs list,
`initial-enabled-packs` on servers), and worlds keep their experiments when moved between loaders (same flag ids in
`level.dat`). `addLandingEffects` is server-side and wired (`LivingEntityLandingEffectsMixin`). Shared fix:
`ConduitBundleBlock` landing/running effects no longer call client particle code from the server (dedicated-server
`NoClassDefFoundError`). Block items of flagged blocks carried no flag on either loader (fixed in the next entry above). Checkpoints: `./gradlew build --max-workers=2` green, `:enderio-fabric:runGametest`
**112/112**, `:enderio:runGameTestServer` **93/93**.

**enderio on Fabric, server-side gaps and shared game tests** (plan section 12.2, branch
`worktree-agent-a9524423f4da53de2`; server side only, no client launched): `sharedSourcePatches` **26 files → 0**
(and the client patch → 0): shared code calls NeoForge's extension methods through the new enderio service
`EnderIOServices.EXTENSIONS` (`platform.PlatformExtensions`; NeoForge: the same call) or the vanilla body of the
NeoForge default. On Fabric, `FabricExtensions` calls Ender IO's own overrides through `ExtensionOverride`, wired to
pick block (`PlayerPickItemEvents`), breaking one conduit/the facade (`ServerPlayerGameModeMixin`), position-dependent
light (`BlockLightEngineMixin`, `ChunkAccessLightMixin`), `onNeighborChange` (`LevelNeighborChangeMixin`) and the
painted place sound. endercore-fabric: vanilla teleports (ender pearls, chorus fruit/endermen, `/tp`) fire
`ENTITY_TELEPORT` with a cause, so they reach the inhibitor obelisk; **fix: `EnderBlockEntity#onLoad` ran inside the
chunk load and could hang the server** (now next level tick, as NeoForge). Feature packs are not registered on Fabric
(flag-only packs; Fabric API refuses packs without data, from the jar too). **The shared game tests run on Fabric from
the same sources** (copy + testframework rewrite + generated Fabric test classes): `:enderio-fabric:runGametest`
**101/101** (86 shared + 15 Fabric-only; left out: `TransferBridgeTests`, NeoForge transfer API). Verified after
merging `port/26.3` (7ad01ca1b): `:endercore:check :enderio:check :endercore-fabric:check :enderio-fabric:check` green
(unit tests endercore 74, enderio 783, endercore-fabric 77, enderio-fabric 14; isolation checks 0 problems),
`:enderio:runGameTestServer` **93/93**. Not run: the dedicated-server smoke tests (`runServer
-PendercoreStopAfterStart` for endercore-fabric and enderio-fabric) — the worktree's `runs/server/eula.txt` needs
`eula=true` from the user first.

**enderio on Fabric, client side** (plan section 12.1, branch `fabric-client-port`; **headless only, no client
launched**): enderio's whole client code compiles in `enderio-fabric` (client packages, shared client mixins,
`EnderIOSelfClientIntegration`; the four client stand-ins are deleted). NeoForge client extension calls go through 9
new `PlatformClient` methods (NeoForge: the old calls), so Fabric needs only 1 client source patch, 1 dropped
`@Override` (`getRenderBoundingBox`) and 1 access widener entry; the two `Slot#setBackground` server patches are gone
(vanilla `getNoItemIcon` overrides). Fabric client glue: `EnderIOFabricClient` entry point,
`FabricEnderIOClientEvents`, client mixins for model data (`getRenderData`), conduit hit/destroy particles and break
sound, empty-hand right click (`enderio.fabric.client.mixins.json`). `:enderio-fabric:test` **14/14** (every client
mixin applied, model data providers, painted retexturing, conduit transforms, model data path). Written, not run:
`:enderio-fabric:runClientGametest` (the shared screenshot scenarios through Fabric's client game test API; output
`enderio-fabric/runs/clientGametest/screenshots/enderio`). Checkpoints: `./gradlew build` green (unit tests enderio
782, endercore 73, endercore-fabric 77, enderio-fabric 14; isolation checks and `checkClientSources` pass),
`:enderio-fabric:runGametest` 16/16, `:enderio:runGameTestServer` 86/86.

**enderio on Fabric, server side** (plan section 12, branch `worktree-agent-ab0918567fec430ac`): `enderio-fabric`
builds from the unmoved shared sources and runs on a Fabric game test server: `:enderio-fabric:runGametest` 16/16,
`:enderio-fabric:check` green. After merging pass 3 and the client pass: `./gradlew build` green (enderio 778 and
endercore-fabric 75 unit tests), `:enderio:runGameTestServer` **83/83**. `:enderio:check` now also compiles the game
test and screenshot test sources. Six tiny shared fixes (vanilla APIs, same behaviour) are listed in section 12.

**shimReport is 0** (plan section 10.4): `:enderio:shimReport` 0 (client and non-client, 931 files),
`:endercore:shimReport` 0. The last six enderio references (`IClientFluidTypeExtensions`) were unused imports; the
bar decorators only implement endercore's `ItemDecorator`; `FluidModelRegistration`'s `RegisterFluidModelsEvent`
overload and the last two Fabric compile stubs are deleted (`ShimAllowList.FABRIC_COMPILE_STUBS` empty). Both
`shared-sources-baseline.txt` files are empty and both `checkSharedSources` tasks run in `check`. Verified (server
side only): `./gradlew build` (unit tests endercore 73, enderio 778, endercore-fabric 52),
`:enderio:runGameTestServer` **83/83**, `:endercore-fabric:runGametest` **23/23** (22 endercore + vanilla's).

**Still needs a client run**: done for NeoForge on 2026-11-12 (screenshot tests and `runClientData`, see the first
entry of this section). Fabric client runs (`:endercore-fabric:runClient -PendercoreStopAfterStart`,
`:endercore-fabric:runClientGametest`, `:enderio-fabric:runClientGametest`) are tracked by the Fabric client work.

**Static client audit (2026-11-12, no client launched).** Prompted by the invisible Insert/Extract labels of the
conduit screen (colour `4210752` = `0x404040`, alpha 0, which 26.x does not draw). Fixed:
- colours without alpha: `IOConduitScreenType` Insert/Extract labels (2), `EnchanterScreen` level cost colours
  (green/red, 2), `FluidBarDecorator.BAR_COLOR` (`0xB168E4`, the levitation staff's bar for untinted fluids) and
  `ItemBarRenderer` now draws its colour opaque (1.21.1 drew it with blending off, so plain RGB tints showed);
- missing vanilla sprites: endercore `AbstractClientSlotListTooltip` (filter tooltips listing their contents) used
  `minecraft:container/bundle/background` and `container/bundle/slot`, removed with the bundle tooltip redesign; now
  no background (like 26.x bundles) and the nine-sliced `container/bundle/slot_background`;
- lang: `ConduitProbeItem` named conduits through `item.<ns>.conduit.<path>`, which never existed (also wrong in
  1.21.1); now `conduit.<ns>.<path>`, the conduit name;
- `RenderSystem` leftovers: 14 unused `RenderSystem` imports removed (no `RenderSystem` calls remain in endercore or
  enderio; the excluded Mekanism module of enderio-modded-conduits still has `setShaderColor` calls, to port when it
  is re-enabled).
Checked and fine: all other text/fill colours (incl. JEI categories and multi-line calls), every texture/sprite/model
identifier literal against the assets (enderio, endercore, modded conduits, vanilla jar), no sprite/texture mix-ups,
40/40 menus have a registered screen, key mappings and category translated, every `*Lang`/`EnumLangMap` key and every
enum icon and conduit icon/texture/name exists. Dead keys left alone (also unused in 1.21.1, Crowdin has them):
`ConduitLang.FLUID_CONDUIT_CHANGE_FLUID1..3`, `ToolsLang.SOUL_VIAL_ERROR_BOSS`, `AdvancementsLang.MULTIBLOCK_CONNECTED_TEXTURES`
(`hint.enderio.connected_textures.text`). New regression checks in `check`: `:enderio:checkClientSources`
(`buildSrc/.../ClientSourceChecker.kt`) and `ClientResourceCoverageTests`; see `docs/testing.md` "Client checks
without a client". New screenshot scenarios (run and referenced since, see the first entry): `conduit_guis`,
`all_machine_guis`, `filter_guis`, `wrench_io_config`, `conduit_probe`, `item_bars` (40 screenshots; the run
timeout default went from 15 to 25 minutes).

Decoupling pass 3 (`docs/fabric-port-plan.md` section 10.3): custom ingredients via `Services.INGREDIENTS` (Fabric
reads Ender IO's types in NeoForge's `"neoforge:ingredient_type"` JSON), fire water as a `FluidBehaviour`, the
deprecated endercore fluid bridges and three Fabric compile stubs removed, `MutableComponentAccess` in the soul API,
painted sand paint as synched entity data, `PlatformGameplay#onFluidPlaceBlock/isIgnitedByLava/withQueriedStack`,
recipe builder moved to datagen, and `:enderio:checkSharedSources` (in `check`). On its own branch: enderio
non-client shimReport 39 -> 19 (the 19 were model data / client API events, done by the client pass), endercore
6 -> 3. Merged without code conflicts (docs only: the plan's pass-3 section became 10.3).

### Before pass 3 (decoupling pass 2 + Fabric fluids + real-world migration test + client pass merges)

Merged into `port/26.3`: enderio decoupling pass 1 (`docs/fabric-port-plan.md` section 10: events, capabilities,
networking, attachments, menus behind `Services.*`; `@Mod` class is `platform.neoforge.NeoForgeEnderIO`),
`endercore-fabric` (section 11), enderio decoupling pass 2 (section 10.1: conduit capability API over `BlockLookup`,
`TransferAdapters` removed, `Services.DATA_MAPS`/`GAMEPLAY`/`REGISTRIES`, loot modifiers, farm task event,
NeoForge-only `PaintedBlockExtensionMixin`) and the Fabric fluids branch (endercore `common.fluid` +
`Services.FLUIDS`, `Tags` and `fluids.crafting` shims, menu feature flags, network version check, a client game test
not run yet). The Fabric implementations of every service method both passes added are done
(`FabricPlatformDataMaps`, `FabricPlatformGameplay`, `FabricPlatformRegistries`; plan section 11).

Verified after the merges (server side only; the machine was needed elsewhere, so **no client was launched**):
`./gradlew build` (incl. `check`, isolation checks, `endercore-fabric`) passes. Game tests
(`:enderio:runGameTestServer`): 81/81 (incl. `RealWorldMigrationTests`; also 81/81 with `-PgametestWithAe2`).
`:enderio-modded-conduits:runGameTestServer` (AE2 loaded): passes (ME conduit joins two AE2 grids). Fabric
(`:endercore-fabric:runGametest`): 21/21 endercore tests. The real-world migration test merge only needed its
`TransferAdapters` calls moved to `NeoForgeTransferAdapters` (removed by pass 2). Unit tests: endercore 72/72, enderio
776/776, endercore-fabric 52/52 (`-p buildSrc test` 14/14, not re-run).

**Needs a client run once the machine is free** (last verified at ea048c300, before these merges): screenshot tests
(41 incl. JEI; pass 1 touched `TooltipHandler`, `ConduitScreen`, the client payload/menu registration, client event
subscribers moved to `platform.neoforge.NeoForgeEnderIOClientEvents`, and the conduit config packet now also has a
client handler; pass 2 changed the data map lookups in `TooltipHandler` and the JEI sag mill/VAT categories),
`runClientData` (should still write 0 files; pass 2 moved chest loot injections to `init.EIOChestLoot`),
`:endercore-fabric:runClient -PendercoreStopAfterStart` and `:endercore-fabric:runClientGametest` (never run).

**enderio client decoupling pass** (branch `worktree-agent-a573d34d44ad7ed73`, plan section 10.2, merged in df17bb47a):
client registrations and client event subscribers go through `ClientServices.CLIENT` (`EnderIOClient.init()`, called
by `platform.neoforge.client.NeoForgeEnderIOClient`), model data through `EnderModelData` (+ NeoForge
`ModelDataBlockEntityMixin`), level-aware models implement `LevelAwareBlockStateModel`, quads are built through
`ClientServices`, and the three client API events use `LISTENERS`. shimReport 123/52 -> 25/19 (client 85 -> 6, all
fluids). `build`, 778 enderio + 73 endercore unit tests and 81/81 game tests pass. **Rendering is unverified**: run
`./gradlew :enderio:runClientScreenshotTests` (41 scenarios) and `runClientData` (0 files) before relying on it;
the risk list is in plan section 10.2.

| Module | State |
| --- | --- |
| `endercore` | Builds; unit tests pass. |
| `enderio` common code | **Runs** (dev server, game tests). |
| `enderio` client code | **Runs** (dev client, screenshot tests); see "Client port" for what is not visually covered yet. |
| `enderio` datagen (`src/datagen`) | **Runs** (`runClientData` only); output committed. See "Datagen". |
| `enderio-modded-conduits` | **Runs** (server game test with AE2). AE2 module live; Mekanism and Refined Storage modules excluded (no 26.3 builds). Bundled into `enderio` (Jar-in-Jar) again. Datagen run (`runClientData`), output committed. See "Integrations". |
| Fabric | `endercore-fabric` builds, launches (server + client smoke test), passes 22 server game tests (transfer bridges, fluids, menus/network versions, data maps/registries/gameplay, custom ingredients) and 52 unit tests (`Tags` and `fluids.crafting` shims, codecs against NeoForge's JSON); built from the unmoved shared sources incl. the fluid API (`FluidProperties`/`Services.FLUIDS`). Every `PlatformClient` method is implemented on Fabric and no shared endercore file is excluded any more (section 11.1; 75 unit tests incl. all client mixins applied headlessly). Client game test with screenshot checks (incl. a level-aware model-data block and a HUD layer) written, not run yet. See `docs/fabric-port-plan.md` sections 11 and 11.1. **`enderio-fabric`** (plan section 12): the shared enderio sources compile on Fabric (client packages and integrations still excluded; 26 files with listed source patches), the isolation checks pass (941 classes in `com.enderio.enderio`, GraphLib relocated, 0 injected member problems, no NeoForge data) and **16/16 server game tests** pass: machines, capacitor banks, item/energy conduits, Transfer API and TR Energy both ways on real machines, registry namespaces, painted friction/sound, loot. |

javac only reports later-phase errors once earlier ones are fixed, so counts can rise as files start resolving.

## Tooling (`porting/tools`)

- `compile.sh` – compile enderio, write `porting/eio_err.txt`, print errors per package.
- `errstats.py <errfile> [top]` – per-package error summary.
- `linefix.py <errfile> <needle> <regex> <replacement>` – regex replace **only on lines javac flagged** where the
  error message or source line contains `needle`. Most useful bulk tool. Check results: it once rewrote
  `a.b().getCenter()` wrongly.
- `overrides.py <errfile> [client]` – which overridden method names no longer exist.
- `jp.sh <class> [regex]` – javap lookup against the real 26.3 jar. **Use this, not memory**: many classes moved
  or vanished (e.g. `Tuple`, `AxeItem`, `NumberProvider`, block `codec()`, `FuelValues`).
- **Full 26.3 sources are available**: `enderio/build/moddev/artifacts/minecraft-patched-26.3.0.102-sources.jar`
  (Minecraft with NeoForge patches) and `~/.gradle/caches/modules-2/files-2.1/net.neoforged/neoforge/26.3.0.102/*/neoforge-26.3.0.102-sources.jar`.
  Unzip both somewhere outside the repo and grep them; much faster than javap.
- Decompiled sources are not in the repo. To look at method bodies, decompile the jar above (earlier sessions used
  a partial decompile; it missed many classes) or unzip `*.java` entries where the merged jar includes them.

Write Python codemods with a file-writing tool, not bash heredocs (heredocs mangled backslashes before).

## Architecture decisions made in the port

- **Transfer API.** NeoForge 26 replaced `IItemHandler`/`IFluidHandler`/`IEnergyStorage` with transactional
  `ResourceHandler<ItemResource|FluidResource>` / `EnergyHandler`. Ender IO keeps its own simulate/execute
  interfaces in `com.enderio.core.common.transfer` (`IItemHandler`, `IFluidHandler`, `IEnergyStorage`, …).
  `TransferAdapters` converts both ways and will be the single hook point for a Fabric adapter.
  - Exposing: `TransferAdapters.exposeItems/exposeFluids/exposeEnergy(view, stateOwner)`. The state owner implements
    `StateSnapshotter<S>` and must be a **stable object** (journals are cached per owner so rollbacks stay ordered).
    Done for `PoweredMachineEnergyStorage`, `MachineEnergyStorage`, `MachineFluidHandler`, `CapacitorBankNetwork`,
    `SolarPanelNetwork`; inventories use the `IItemHandlerModifiable` overload.
  - Consuming: `TransferAdapters.wrapItems/wrapFluids/wrapEnergy(handler)`; `unwrapEnergy` recovers our own view.
  - `TransferHelpers` replaces `ItemHandlerHelper.insertItem` and `FluidUtil.tryFluidTransfer`.
  - `ItemTransfer.fluid(stack)` / `energy(stack)` replace `FluidUtil.getFluidHandler` etc.
  - Known behaviour change: change callbacks fire for transfers another mod later rolls back.
  - Since the endercore decoupling pass (`docs/fabric-port-plan.md` section 9) the implementation lives in
    `com.enderio.core.platform.neoforge.transfer.NeoForgeTransferAdapters`; `common.transfer.TransferAdapters` was
    removed in the second enderio pass (plan section 10.1; conduits use `BlockLookup`s and typed accessors). New code uses `Services.TRANSFER` (`find*`, `cache*`, `expose*`), `Services.LOOKUPS` for
    Ender IO's own capabilities and `EnderBlockEntity#getSelfItems`/`getNeighbouringItems` etc.
- **Block entities.** `EnderBlockEntity` bridges the new `ValueOutput/ValueInput` save API to the old
  `saveAdditional(CompoundTag, Provider)` / `loadAdditional(CompoundTag, Provider)` so ~30 classes did not need rewriting.
- **Recipes.** `RecipeSerializer` is a record; each recipe keeps a `Serializer` holder class with `CODEC`/`STREAM_CODEC`,
  registered in `EIORecipes`. Non-vanilla recipes implement `EnderRecipe` (endercore) or `MachineRecipe`.
  Clients no longer receive recipes: use `RecipeLookup.of(level)`; types needed client-side are registered with
  `RecipeLookup.syncToClients`. Recipe JSON for sized ingredients changed (`NESTED_CODEC`), so **recipes must be
  regenerated** by datagen.
- **Saved data** uses `NbtSavedDataType.create(...)` (endercore) to keep the NBT format. Files moved from
  `data/enderio_<name>.dat` to `data/enderio/<name>.dat`; `LegacySavedDataMigration` moves old files (see "World migration").
- **Config types.** FML 12 renamed `ModConfig.Type.COMMON` to `LOCAL` (and `SERVER` to `SYNCED`). Our common configs
  are registered as `LOCAL`; file names are unchanged.
- **Smelting -> alloy smelting conversion** moved from `RecipeManagerMixin` to `RecipeMapMixin` (recipes are a
  reloadable registry now; `RecipeMap.create` builds the lookup maps). Converted recipes are not registry entries.
- **Energy conduit** exposes `EnergyConduitStorage` through `Conduit#proxyEnergy` (`Exposed.of(..., StateSnapshotter.STATELESS)`):
  it holds no energy, and the handlers it forwards to are journaled through nested transactions.
- **Painted block entities** (`SinglePaintedBlockEntity`, `DoublePaintedBlockEntity`) use `ValueInput/ValueOutput` directly
  (same keys). Painted block items apply paint in NeoForge's `BlockItem#onBlockPlacedBy` hook (vanilla's
  `updateCustomBlockEntityTag` is static now).
- **Other helpers added:** `EntityNBT.saveWithoutId`, `EntityNBT.create` (entity from NBT with id, skips spawn checks),
  `EnderBlockEntity.readAsTag(ValueInput)`, `FuelHelper` (cooking fuel via loot context),
  `FusedQuartzBlockItem` (blocks no longer provide item tooltips), `StackNBT`, `INBTSerializable`, `SlotItemHandler`.
- Integrations stubbed/disabled: almostunified, laserio, ftb ultimine (`enderio/build.gradle.kts` excludes the
  laserio and ftb_ultimine source folders; almostunified is a no-op stub). JEI, CC: Tweaked, Curios and Jade are
  re-enabled; see "Integrations".

## Integrations

### JEI (31.17.0.109) — re-enabled, compiles

- `jei_machines_to_merge` (left over from when machines were a separate mod) is **merged into `compat.jei`**: one
  plugin `EnderIOJEI` (uid `enderio:base`; the old `enderio:machines` plugin is gone), categories in `jei/category`,
  transfer handlers in `jei/transfer`, helpers in `jei/util`. Recipe type UIDs are unchanged.
- **Recipes on the client.** JEI 26.x does not hand plugins a recipe map. JEI itself only syncs vanilla types
  (`OnDatapackSyncEvent.sendRecipes`); each mod must sync its own. `EIORecipes.register` now calls
  `RecipeLookup.syncToClients(...)` for every Ender IO recipe type on common setup, and the plugin reads them with
  `JEIUtils.recipes()` (= `RecipeLookup.of(clientLevel)`, filled by endercore's `RecipesReceivedEvent` handler).
  This also makes the client-side machine recipe caches (`MachineRecipeCaches`, slicer, etc.) work again.
- API changes handled: `RecipeType` → `IRecipeType`/`IRecipeHolderType`; `getBackground()` and
  `getTooltipStrings()` removed (our `util/BackgroundRecipeCategory` re-adds them: size from the background, background
  drawn before `drawExtras`); `CATALYST` → `CRAFTING_STATION`; `addTooltipCallback` → `addRichTooltipCallback`;
  `ISubtypeInterpreter#getLegacyStringSubtypeInfo` removed; `ICraftingCategoryExtension#getIngredients` (SlotDisplays)
  added; `Ingredient#getItems`/`Ingredient.of(tag)`/`Ingredient.EMPTY` gone (`JEIUtils.stacks/tag/fluids`).
  Fluids use `NeoForgeTypes.FLUID_STACK` (NeoForge `FluidStack` still exists).
- `WrappedEnchanterRecipe` is now a plain display object (no longer pretends to be a `Recipe`).
- `ServerboundTransferItemsPacket` now carries `List<Optional<Ingredient>>` (empty ingredients no longer exist).
  `MachinePayloadHandler.handleTransferItems` used to skip empty recipe slots before testing the ingredient, so the
  VAT, weather obelisk and fluid tank transfer buttons never filled empty slots (pre-existing bug). **Fixed:** empty
  slots take items matching the slot's ingredient (and `Slot#mayPlace`), filled slots are topped up with the same item
  up to `Slot#getMaxStackSize(stack)`, one inventory stack may feed several recipe slots, and the source slot is
  marked changed. **Verified at runtime** by the `jei` screenshot scenario (VAT incl. "max" top-up, weather obelisk,
  fluid tank empty/fill recipes).
- Fire crafting category: the 3D base block + fire scene is drawn through the `BlockSceneRenderState`
  picture-in-picture (corners mapped through the JEI pose to screen positions), checked in `jei_fire_crafting.png`.
- **Runtime check (screenshot scenario `jei`, see docs/testing.md):** JEI starts on world join; all ten Ender IO
  categories are registered and their recipe counts equal the server's: alloy smelting 120 (43 recipes + 77 converted
  smelting recipes), enchanter 108 (36 recipes, one entry per level), fire crafting 2, SAG milling 71 (86 in datagen,
  15 need optional ore tags), slicing 5, soul binding 22, soul engine 6, tank 21, VAT 10, weather 3. Each category's
  recipe page was checked by eye (`jei_<category>.png` references): layouts, text (alpha), fluid gauges (tank, VAT,
  soul engine, weather obelisk), no missing textures. Recipe transfer works for the alloy smelter (JEI basic handler),
  VAT, weather obelisk and fluid tank (server-side inventories checked). Recipe click areas on these four screens open
  JEI; both ghost ingredient handlers are registered for machine screens.
- Not checked yet: an actual ghost ingredient drag into filters/machine ghost slots,
  the crafting-table extension for `ShapedEntityStorageRecipe`, subtype interpreters (soul vials/conduits listed
  separately in the ingredient list).

### CC: Tweaked (1.121.0, `cc-tweaked-26.3-*`) — re-enabled, compiles

API unchanged (`ComputerCraftAPI.registerBundledRedstoneProvider`). Hooked back into `EnderIO.MOD_INTEGRATIONS`.
Runtime jar `cc-tweaked-26.3-forge` (the NeoForge build keeps the `forge` name) is on maven.squiddev.cc.

### Curios (17.0.1+26.3, maven.theillusivec4.top) — re-enabled, compiles

`CuriosCompat.getActiveCurios` is restored (wireless charger, travel items, electromagnet in curio slots). Curios
classes live in a nested `Impl` class so nothing Curios loads without the mod. `ICurioStacksHandler#getStacks` is now
an `IDynamicStackHandler` (a `ResourceHandler<ItemResource>` that still has `getSlots`/`getStackInSlot` returning the
live stacks), so the loop is unchanged.

### Jade (26.3.5+neoforge, Modrinth maven) — re-enabled, compiles

- `IWailaClientRegistration#usePickedResult` is gone: Jade 26.x always takes the block name/icon from the pick-block
  result, so the conduit bundle needs nothing.
- `BlockAccessor.Builder#fakeBlock` is gone. Facade-covered conduit bundles are now replaced by an accessor with the
  facade's default block state and no block entity (hides energy/fluid widgets as before). Check in game that the
  name/icon are right and no conduit widgets leak through.
- `CompoundTag#getString` returns `Optional<String>` (soul-bound provider).
- The datagen `EIOLanguageProvider` still spells out Jade lang keys (Jade was excluded); it could switch back to the
  plugin's constants now.

### enderio-modded-conduits — re-enabled in `settings.gradle.kts`, compiles

| Module | Mod | 26.3 build? | State |
| --- | --- | --- | --- |
| AE2 (ME conduit, dense ME conduit, AE2 facades) | Applied Energistics 2 | Yes: `26.3.1-alpha`, **only on Modrinth** (`maven.modrinth:ae2`; modmaven stops at 1.21.1 `19.2.0-beta`, no API jar) | **Live**, compiles |
| Mekanism (chemical/heat conduits, chemical filter) | Mekanism | No (latest `1.21.1-10.7.19.85`) | Excluded from compilation |
| Refined Storage (RS conduit) | Refined Storage | No (latest `3.2.1`, for 26.1.2) | Excluded from compilation |
| LaserIO chemical filter (part of Mekanism module) | LaserIO | No (latest `1.10.2`, for 26.1.2, CurseForge only) | Excluded with Mekanism |

- Stubbing approach as in `enderio`: `enderio-modded-conduits/build.gradle.kts` excludes `common/modules/mekanism`,
  `client/modules/mekanism` and `common/modules/refinedstorage`, their dependencies are commented out, and the entries
  in `ModdedConduits.CONDUIT_MODULES` / `ModdedConduitsClient.CLIENT_MODULES` are commented out (`TODO(26.3)`).
  The excluded modules still use the old `ConduitCommonModule` signatures and the old transfer/Mekanism APIs; port them
  to the new interface (below) and `TransferAdapters` when they come back. **Step-by-step guide:
  `docs/re-enabling-mekanism-rs-conduits.md`.** Players keep these conduits meanwhile as hidden conduits (see
  "World migration").
- `ConduitCommonModule` changed: `buildConduitConditions` is gone (conditions are passed to
  `BootstrapContext#register(key, value, conditions...)`), and `buildRecipes(RecipeOutput)` gets registries via
  `recipeOutput.lookup(...)`.
- Datagen: `ModdedConduits.onGatherRegistryEntries` (`GatherDataRegistryEntriesEvent`, `gatherFor("enderio")`) adds the
  conduit bootstrap and `RecipeProvider.asBootstrap(ModConduitRecipeProvider::new)`. `ModdedConduitsDataGen` only adds
  the language provider on `GatherDataEvent.Client` (AE2 keys; Mekanism/RS keys are commented out).
  `ModdedConduitsItemModelProvider` (only the Mekanism chemical filter) is excluded from the datagen source set.
  **Run** with `./gradlew :enderio-modded-conduits:runClientData` (the 1.21 `data` run became `clientData`, like
  enderio): `src/generated` now has only the AE2 conduits, recipes, advancements and lang keys; the Mekanism/RS
  entries and the chemical filter model are gone until those modules return. Recipe results use
  `ConduitBlockItem.templateFor` (item components are not bound while registry entries are gathered).
  AE2 needs GuideME at runtime (`runtimeOnly(libs.guideme)`, Modrinth maven has no transitive dependencies).
- AE2 API changes: `IManagedGridNode` serializes through `ValueInput/ValueOutput`; `ManagedNodeTags` converts to and
  from the `CompoundTag` our conduit codecs store (same layout). Loading now needs registries
  (`loadMainNode(HolderLookup.Provider)`). `registryOrThrow` -> `lookupOrThrow`, `BuiltInRegistries.ITEM.get` ->
  `getValue`. AE2 has no transfer code in the addon, so `TransferAdapters` is not involved.
- Bundled into `enderio` again (`jarJar`). AE2 stays optional at runtime: `ModdedConduits` only initializes the AE2
  module (registries, facade provider) when `ModList.isLoaded("ae2")`, the conduit datapack entries and recipes carry
  `ModLoadedCondition("ae2")`, and nothing else references AE2 classes. Ender IO's own runs load the addon
  non-transitively (`localRuntime`/`gametestRuntimeOnly` with `isTransitive = false`), i.e. **without AE2**, so the
  normal `:enderio:runGameTestServer` checks that the addon does not break Ender IO when AE2 is missing;
  `-PgametestWithAe2` adds AE2 + GuideME to that run (81/81 too). Dev `runClient`/`runServer` of `enderio` therefore
  have no AE2 any more.
- Game tests: `enderio-modded-conduits/src/gametest` (test mod `enderio_modded_conduits_tests`), run
  `./gradlew :enderio-modded-conduits:runGameTestServer` (AE2 + GuideME on the classpath).
  `AE2ConduitTests.meConduitJoinsGrids`: two ME interfaces are separate grids; an ME conduit placed between them (as a
  player places it) joins them into one grid of 3 nodes. Passes. Not covered: dense ME conduit channels, AE2 facades,
  client rendering of the ME conduit (needs a client run).
- The addon has no client code left to adapt to the client API changes (only the excluded Mekanism screens).

### Availability of stubbed integrations (checked 2026-11-11)

| Mod | 26.3 build? | Where |
| --- | --- | --- |
| Almost Unified | No (latest `1.21.1-1.4.2`) | maven.blamejared.com / modmaven |
| FTB Ultimine | No (latest `26.1.2.7`) | maven.ftb.dev |
| LaserIO | No (latest `1.10.2` for 26.1.2) | CurseForge (CurseMaven) |
| Mekanism | No (latest `1.21.1-10.7.19.85`) | modmaven |
| Refined Storage | No (latest `3.2.1` for 26.1.2) | maven.creeperhost.net |

### Fabric (`enderio-fabric`, 2026-11-12)

Details in `docs/fabric-port-plan.md` section 12, "Integrations". All optional and `compileOnly` (never nested);
Ender IO loads without them, and a game test checks that no integration class is loaded when its mod is absent.

| Integration | Fabric state | Verified |
| --- | --- | --- |
| CC: Tweaked (`cc-tweaked-26.3-fabric` 1.121.0) | shared `compat.cctweaked`, unchanged | game test with CC loaded (`runGametest -PwithIntegrations`): provider registered, redstone conduit gives the red channel bit |
| Jade (`26.3.5+fabric`) | shared `compat.jade`, `jade` entrypoint | compiles; plugin loaded on the server. Client run pending |
| JEI (`jei-26.3-fabric` 31.17.0.109) | shared `compat.jei`, `jei_mod_plugin` entrypoint; Fabric fluid type through `jeiSourcePatches` + `FabricJeiFluids`. Compiled once the Fabric client packages are (until then left out, entrypoint dropped) | compiles on a local merge with `fabric-client-port`. Client run pending |
| Curios → Trinkets Updated (`4.2.1+26.3`) | Fabric `CuriosCompat` → `FabricAccessorySlots` → `TrinketsAccessorySlots`; `legs/charm` slot (2, travel staff + electromagnet) mirrors the Curios `charm` slot | game test with Trinkets loaded |
| Almost Unified, FTB Ultimine, LaserIO | no Fabric 26.3 build (checked 2026-11-12: AU `1.21.1-1.4.2`, Ultimine Fabric `26.1.2.7`, LaserIO NeoForge only) | excluded |

No shared code changed (NeoForge unaffected). The JEI fire crafting scene's NeoForge GUI calls are patched to
`ClientServices` on Fabric only.

## Datagen

State: **runs and output is committed** (`src/generated/resources`, 5981 files). Recipe (1237), advancement (984),
loot table (813), tag, soul data and data map counts are the same as the 1.21.1 output; models shrank because item
definitions point at block models directly and the dynamic models are block state / item model types now. The 3
Athena capacitor bank files are gone (provider dropped, see below).

Run: **only** `./gradlew :enderio:runClientData`. The `serverData` run was removed: two runs into one output folder
delete each other's files (each run's `HashCache` purges everything its own providers did not write). The client
run adds the server providers too (`EnderIODataGen` registers `gatherServerData` for `GatherDataEvent.Client`).

### Structure (26.x)

- `EnderIODataGen` listens to three events:
  - `GatherDataRegistryEntriesEvent`: datapack registry entries. Recipes, advancements and loot tables are registry
    entries now: `.recipe(EnderIORecipeProvider::new)` (= `RecipeProvider.asBootstrap`), `.advancement(...)` with
    `AdvancementSubProvider`s, `.lootTable(...)` with `LootTableSubProvider`s, and the conduit registry bootstrap.
  - `GatherDataEvent.Server`: tags (`createBlockAndItemTags`), data maps, soul data, global loot modifiers.
  - `GatherDataEvent.Client` -> `client.EnderIOClientDataGen.gather` (separate class so the server run never links
    client classes): `EIOModelProvider`, language, sounds, Athena pack.
- Run config: `clientData` (`--client --mod enderio --output src/generated/resources --existing src/main/resources`).
- **Recipe bootstrap runs before item components are bound**: no `ItemStack`/`FluidStack` may be created in recipe
  providers (or in recipe/ingredient constructors and codecs, which run at datapack load in game too). Recipe outputs
  are `ItemStackTemplate`/`FluidStackTemplate`; `SubRecipeProvider.shaped/shapeless` take templates;
  `ConduitBlockItem.templateFor(conduit, count)` builds conduit results.
- Recipes: `EnderRecipeProvider` (endercore) is a `RecipeProvider`; `SubRecipeProvider` gained helpers because tag
  ingredients and vanilla builders now need an item lookup: `tag(TagKey)`, `sized(...)`, `sizedFluid(...)`,
  `fluidTag(...)`, `shaped(...)`, `shapeless(...)`, `lookup(registry)`, `recipeKey(Identifier)`.
  Custom recipes go through `recipeOutput.accept(recipeKey(id), recipe, null)`. Sized ingredients serialize with
  `NESTED_CODEC`, so **all recipe JSON changes on the next run**.
- Tags: `TagAppender` only takes `ResourceKey`s; providers use `DeferredHolder.getKey()` / a local `key(...)` helper.
  Item tags extend `BlockTagCopyingItemTagProvider` for `copy(...)`.
- Loot: `ContextIntProviders.exactly/between` replace `ConstantValue`/`UniformGenerator` for counts and rolls,
  `MatchBlock.blockMatches` replaces `LootItemBlockStatePropertyCondition`, loot modifiers take
  `Optional<Holder<LootItemCondition>>` + priority.
- Models: `EIOModelProvider` (vanilla `ModelProvider` + `BlockModelGenerators`/`ItemModelGenerators`, NeoForge
  `ExtendedModelTemplateBuilder`/`CompositeModelBuilder`) replaces `EIOBlockStateProvider` + `EIOItemModelProvider`.
  It also writes the 26.x client item definitions (`assets/enderio/items/*.json`). Render types are gone from model
  JSON (derived from textures in 26.x). `getKnownBlocks` skips the hand-written `cold_fire` and `block_detector`
  blockstates; every other enderio block/item must get a definition or the provider throws (that list is the first
  thing to read after the first run).

### Model formats (aligned with the client port)

`EIOModelProvider` writes the client's own unbaked records (`PaintedBlockModel.Unbaked`, `ConduitBundleModel.Unbaked`,
`IOOverlayBlockStateModel.Unbaked` via `IOOverlayModelBuilder`, `PaintedItemModel.Unbaked`, `ConduitItemModel.Unbaked`,
`FacadeItemModel.Unbaked`, `FluidTankContentsRenderer.Unbaked`), so the JSON always matches their codecs.
- `IOOverlayModelBuilder` passes block state rotations to the wrapped variant only.
- Painted block items use the reference block's vanilla item geometry (`REFERENCE_ITEM_MODEL_SUFFIX`: fence and wall
  `_inventory`, trapdoor `_bottom`).
- Fluid tank items: composite of the hand-written `item/fluid_tank` (parent now the tank body, keeps the display
  transforms) and the `enderio:fluid_tank_contents` special model.
- Enderman head: vanilla `createHead` with skull kind `enderio_enderman` (`EnderSkullBlock.EIOSkulls` registers itself in
  `SkullBlock.Type.TYPES`).
- Dyed glass items: `minecraft:constant` tint with the dye's map colour.
- Item properties became vanilla components: soul vial = `has_component enderio:soul`, void vial =
  `has_component enderio:item_fluid_content` (assumes the component is removed when emptied), conduit probe =
  `select component enderio:probe_state`, Enderios = `select component minecraft:custom_name == "soiredne"`
  (now case-sensitive).

### Dropped / stubbed

- `AthenaCapacitorBankBlockStateProvider` (NeoForge model generators are gone and Athena has no 26.x build).
  `AthenaProvider` definitions are still generated.
- JEI/Jade lang keys are spelled out in `EIOLanguageProvider` (`jeiKey(...)`) because those integrations are
  excluded from compilation; switch back to `JEILang`/`EIOJadePlugin` once they compile.

### Main-code changes needed by datagen

Recipes hold `ItemStackTemplate`/`FluidStackTemplate` (see above); soul/conduit ingredients build their example stacks
lazily; resetting levers and silent pressure plates now use the id-bearing block properties.

## Client port

State: **runs; all 89 client screenshot tests pass** (77 world/item/GUI shots + 12 JEI; 48 added on 2026-11-12) and the references are committed
(`enderio/src/screenshotTest/resources/references`). Machines (facing, IO overlay, active state, enchanter), conduit
bundles (connections, branch, tiers), glass (plain + dyed), painted blocks, decoration blocks, capacitor banks, solar
panels, held/hotbar/inventory items and the six machine GUIs were checked by eye. Added and checked by eye since: Ender IO
fluids in the world (translucent), fluid tank contents (block and item), facades (all four types, grass tint, glass,
breaking overlay, hidden while holding a yeta wrench), travel anchor outlines (incl. through a wall, named anchor with
icon), range boxes (also from inside), enderman head (floor, wall, item), painted items with tinted paints, IO config
overlay (PiP scene, ghost neighbours, hovered face), enderface screen, a gliding player with the 3D glider (third
person, from behind and from the front).
Search for `TODO(26.3-client)` for known gaps.

Fixed while adding those scenarios:
- **Hang glider was invisible** (also in 1.21.1, whose glider model datagen was commented out): the
  `models/enderio_glider/<item>.json` models never existed. Now generated (`datagen/.../item/GliderModels3D`: two
  drooping delta wings from `item/glider_wing`, keel, A-frame with control bar); `GliderModels` registers a model for
  every `HangGliderItem`, so a missing one is reported in the log. Guarded by `StandaloneModelCoverageTests` (unit
  test) and the `glider` scenario's pixel check (NeoForge and Fabric checked by eye).
- **Enderface screen crashed the client** on the first frame ("Can only blur once per frame"): it extracted the blurred
  background itself, which `Screen` already does in 26.x.
- Enderface screen now draws **fluids** (`RecordedFluidGeometry`: vanilla `FluidRenderer` tessellation replayed into the
  PiP scene; used by `BlockSceneRenderState.extractBlock`, so ghost-free IO config scenes get them too) and extracts
  **block entities every frame** (animations run; models/fluids stay cached until `setWorldNeedsRebuild`).
- **Range boxes** are no longer culled by their centre: `RangeParticle` uses its own particle group
  (`RangeParticleGroup`, registered in `RegisterParticleGroupsEvent`) that culls by the box (`world_range_inside`).
- **Conduit model modifier quads** are collected per cull face again (`createConnectionQuads` is called with each
  `facing` and with `null`, as in 1.21). No modifier in this repo returns quads at the moment.
- Screenshot harness: `Scene.origin()` is fixed for the run (it rose by one block whenever a scenario left a block at
  (0, 0, 0), so scenes depended on the scenario order and filter).

Fixed while running it:
- `ClientSprites.blockAtlas()` looked the atlas up by texture location; `AtlasManager` is keyed by atlas id
  (`AtlasIds.BLOCKS`). Crashed section compilation of conduit bundles.
- Block tint colours are ARGB: the dyed-glass tint had no alpha byte, so dyed glass was invisible.
- Fluid models were never registered (`FluidModelRegistration` now called from `EnderIOClient#registerFluidModels`).
- Slot background icons are GUI sprites: capacitor slot icon moved to `textures/gui/sprites/container/slot/empty_capacitor.png`.
- Model resources: element faces past 0..16 need explicit UVs (facade overlay); a block model may not mix block and item
  atlas sprites (enchanter book now uses `minecraft:entity/enchantment/enchanting_table_book`, which is in the block
  atlas; the item atlas wins when a sprite is in both); template models got placeholder/particle textures.
- `SetConduitConnectionConfigPacket` (bidirectional) needs an explicit client handler in 26.x (client failed to start).
- `enderio.mixins.json` now has `"injectors": {"defaultRequire": 1}`; this exposed that `PlayerMixin` targeted the removed
  `Player#canInteractWithBlock` (now `isWithinBlockInteractionRange`), so the enderface remote interaction was silently dead.

### Model formats (datagen must emit these; they differ from the 1.21 loaders)

All dynamic block models moved from block-*model* loaders to **block-state model types** (NeoForge
`CustomUnbakedBlockStateModel`, registered in `RegisterBlockStateModels`), because 26.x block models bake to static
quads. Item models are 26.x `ItemModel` types (registered in `RegisterItemModelsEvent`). The old model JSON loaders
(`enderio:painted_block`, `enderio:conduit`, `enderio:facades_item`, `enderio:conduit_item`, `enderio:io_overlay`)
are **no longer registered**.

| What | Format |
| --- | --- |
| Painted block (blockstate) | `{"variants": {"": {"type": "enderio:painted_block", "reference": "minecraft:oak_fence"}}}` |
| Painted block (item, `items/*.json`) | `{"model": {"type": "enderio:painted_block", "model": "<reference item geometry, e.g. minecraft:block/oak_fence_inventory>", "item_texture_rotation": "west"}}` (rotation optional) |
| Conduit bundle (blockstate) | `{"variants": {"": {"type": "enderio:conduit"}}}` (facades are part of this model now) |
| Machine IO overlay (blockstate) | per variant: `{"type": "enderio:io_overlay", "model": {"model": "enderio:block/alloy_smelter", "y": 90}}` (wraps any block state model; replaces the `neoforge:composite` + `io_overlay` child models) |
| Conduit item | `{"model": {"type": "enderio:conduit", "model": "enderio:item/conduit"}}`; the geometry is now a plain block model (drop the `enderio:conduit_item` loader from `item/conduit.json`) |
| Facade items | `{"model": {"type": "enderio:facade", "model": "enderio:block/conduit_facade", "overlay": "enderio:block/conduit_facade_overlay"}}` |
| Fluid tank items | composite of the tank block model and special model `enderio:fluid_tank_contents`: `{"model": {"type": "minecraft:composite", "models": [{"type": "minecraft:model", "model": "enderio:block/fluid_tank"}, {"type": "minecraft:special", "base": "enderio:block/fluid_tank", "model": {"type": "enderio:fluid_tank_contents"}}]}}` |
| Enderman head | skull model registered for `EnderSkullBlock.EIOSkulls.ENDERMAN` in `CreateSkullModels`; the item can use a `minecraft:head` special model once the skull type serialises (not verified). |
| Glass item tints | data driven: `minecraft:constant` tint with the dye's map colour (block tints are registered in code). |
| Item properties | none registered in code; datagen uses vanilla component conditions. |
| Standalone models | loaded by id: conduit parts (`ConduitAdditionalModels`, + `ConduitModelModifier#getModelDependencies`, now `List<Identifier>`), `block/travel_anchor_backdrop`, hang gliders (`models/enderio_glider/<item>.json`, generated by `GliderModels3D`; registered for every `HangGliderItem`, so a missing file logs "Missing block model"). `StandaloneModelCoverageTests` checks every id the registration code produces. |

### Architecture decisions

- **Quads.** `foundation/model/Quads` replaces `IQuadTransformer`/`QuadTransformers` for the immutable `BakedQuad`
  record (transform incl. direction, retexture, tint index, colour, emission, layer). `ItemGeometry` bakes block-model
  geometry for custom item models like vanilla `CuboidItemModelWrapper`.
- **Tints.** Block tints are `BlockTintSource` lists indexed by tint index (no negatives). Painted blocks: 0-7 paint,
  8-15 bottom slab paint (`PaintedBlockColor.TINT_OFFSET`). Conduit bundle: 0-15 dye colours, 16+ facade tints
  (`ConduitFacadeColor.FACADE_TINT_OFFSET`).
- **Block entity renderers** use extract/submit; level access only in `extractRenderState`. Hand-written geometry goes
  through `submitCustomGeometry` with `EIORenderTypes` (entity cutout/translucent on the block atlas).
  Sprites: `ClientSprites.block(id)`.
- **Glowing outlines** (travel anchors, enderface targets): `OutlineRendering` submits custom geometry with
  `RenderTypes.outline(...)`, which lands in the outline phase (replaces `OutlineBuffer`/`OutlineRenderType`).
- **APIs changed (client-facing):** `TravelRenderer` is now extract -> `Submitter`; `ClientIntegration` hang glider hook
  is `extractHangGlider(player, partialTick)` -> `HangGliderSubmitter`; `ConduitModelModifier#createConnectionQuads`
  lost the `RenderType` parameter (it is called per cull face and with `facing == null` for unculled quads).
- **World-in-GUI** (IO config overlay, enderface screen): `BlockSceneRenderState` + `BlockSceneRenderer` picture-in-
  picture (registered in `RegisterPictureInPictureRenderersEvent`); ghost neighbours are translucent quads.
- **GUI**: no global shader colour. Fluids in GUIs via `FluidGuiRendering` (tint passed per blit); faded items are
  covered with a translucent fill; literal text colours got an alpha byte (alpha 0 is not drawn in 26.x).
- **Mixins**: `GliderRotationMixin` now injects into `LivingEntityRenderer#setupRotations(LivingEntityRenderState, ...)`;
  glider data is put on the `AvatarRenderState` by a render state modifier. `BlockRenderDispatcherMixin` replaced by
  `BlockBreakingFacadeMixin` (`@ModifyExpressionValue` on `LevelExtractor#extractBlockDestroyAnimation`).
- Facades are no longer drawn by `AddSectionGeometryEvent`; they are parts of the conduit bundle model (hidden facades =
  translucent layer, alpha 0x55).

### Dev client / server launch (2026-11-11)

- `runServer`: loads, creates `config/enderio/{base,conduits,machines}-common.toml`, generates a world, no Ender IO
  warnings. All mixins apply (`RecipeMapMixin`, `SingleItemRecipeAccessor`, `PlayerMixin` on the server; with
  `defaultRequire: 1` a non-matching injector now crashes at load, so a clean start proves they match).
- `runClient` (with JEI + CC: Tweaked): reaches the title screen; only cosmetic sprite warnings (mip levels, unused
  animation frames, a CC: Tweaked turtle model). `GliderRotationMixin`/`BlockBreakingFacadeMixin` apply (screenshot
  runs render players and worlds). The NeoForge load warnings (`@OnlyIn`, `logoFile`) were removed.
- **JEI runtime** is covered by the `jei` screenshot scenario (the harness joins a world, so JEI starts); see "JEI".

### Known gaps / TODO(26.3-client)

- Not covered by the screenshot scenarios yet: JEI screens (separate work), enderface travel target outline (the
  enderface block is behind the `enderface` feature flag and its in-world opening of the screen is commented out, as in
  1.21.1), conduit facades on modded conduits.
- Screens without labels (painting machine, stirling generator, capacitor bank, travel anchor) are like that in 1.21.1
  too (`shouldRenderLabels` is off), not a port bug.
- Enderface screen default view: without a stored angle it looks at the scene from below (pitch -45, same numbers as
  1.21.1); a drag turns it. Not changed.
- IO config overlay ghost neighbours: blocks without a block model (chests, other block-entity-only renderers) are not
  drawn as ghosts, and ghosts show no block entity (e.g. no fluid in a neighbouring tank). 1.21.1 also drew ghosts from
  block models only.
- Travel anchor icons render as the item plus a glowing outline in front of the diamond-shaped glowing backdrop
  (1.21.1: outline only); looks fine in `world_travel_anchors`. Enderface line box glow not checked (see above).
- Breaking overlay on a facade that is hidden (yeta wrench) shows on the faded facade (whitish); visible facades look
  right.
- Painted item tint uses the paint block's tint source without level: checked with grass and leaves paints
  (`special_items_*`), the default colours look right.
- Geometry keys are not implemented for the dynamic models (no section mesh caching across identical states).

## World migration (1.21.1 worlds -> 26.3)

Goal: worlds from Ender IO on 1.21.1 keep their Ender IO data. Verified: endercore unit tests (`LegacyDataFixerTests`),
the handcrafted-SNBT game tests in `gametests/migration/WorldMigrationTests`, and **a real 1.21.1 world**
(`gametests/migration/RealWorldMigrationTests`, both pass in the full `runGameTestServer` suite).

**Real-world fixture.** Produced on the `1.21.1` branch (temporary worktree, nothing committed there) by a throwaway game
test run with that branch's `runGameTestServer` (no EULA): it built a scene at (1000, 100, 1000), let it tick, and the
server saved the world. Kept in `src/gametest/resources/enderio_tests/legacy_1_21_1/world/`: the saved data files at
their 1.21.1 paths (`data/`, `DIM-1/data/`, `DIM1/data/enderio_*.dat`) and the scene's two chunks cut unchanged out of
`region/r.1.1.mca` (`region/chunk_62_62.nbt`, `chunk_63_62.nbt`, DataVersion 3955). The same scene saved as a
structure template: `data/enderio_test/structure/legacy_1_21_1_scene.nbt`. Scene: alloy smelter (named iron, named
enchanted book, `chain`, named/enchanted/damaged sword, capacitor, 12 345 FE, IO config, redstone `never_active`), SAG
mill, creative power (legacy bare-string redstone attachment), 3 conduit bundles (item+fluid+energy, oak facade,
redstone-gated extract connections, extract/insert item filters, one with a named enchanted book), chests and fluid
tanks at the ends, a 2x2 basic capacitor bank multiblock (1.5 M FE, `active_without_signal`, IO push north) and a
single advanced bank (300 k FE), travel anchors "Home" (icon `chain`), "Base" (hidden), painted anchor, painted
fence/stairs (paint `chain`)/double slab, chest with a filled soul vial (wolf "Rex", 5 HP), empty vials, a deny-list
filter with component compare and a sword.

`legacyWorldLoads` replays opening the old world: copies the saved data files to a temp world dir, runs
`LegacySavedDataMigration.migrate`, reads the moved files with vanilla's `SavedDataStorage`, hands the scene's travel
targets and capacitor bank networks to the running level, writes the 1.21.1 chunk NBT into the level's `ChunkMap`
storage and force-loads the chunks (vanilla chunk DataFixer + block entity loading). Checked and **migrated correctly**:
inventories (names were JSON strings, enchantments had `levels`, `chain` -> `iron_chain`, damage), machine energy, IO
config, redstone control (machine field, legacy attachment, capacitor bank network), capacitor bank multiblock and
energy, travel targets (names, icon rename, visibility) in saved data and through the anchor block entities, paint
(incl. renamed block), conduit bundles/facade/connection configs/filters, conduit networks re-formed and moving items
(filtered: diamonds only), water and energy end to end, soul vial entity data (re-created as a wolf named "Rex"),
chest filter entries, version stamp on re-save. `legacyStructureLoads` places the structure template through vanilla's
structure loader (structure DataFixer) and checks the same block entity data.

Bugs found with the real world:
- `CapacitorBankNetwork.init` added each node position a second time for networks loaded from saved data (the
  constructor already lists them): a 4-block bank reported 8 positions after every world load (also on 1.21.1). Fixed.

- Conduit bundles placed from a structure template (also schematics, mods placing block entities with NBT) got no
  network nodes: `ConduitBundleBlockEntity` built them in `setLevel`, before the data was loaded into the block entity
  (also on 1.21.1). Fixed: `loadAdditional` creates the nodes when the bundle is already in a server level; they are
  recovered nodes (`lazyNodes`), which `onLoad` (NeoForge runs it on the next tick, after the template data) connects.
  `legacyStructureLoads` now checks the networks and item/fluid/energy transfer through the placed template.
- Loading the legacy bare-string `enderio:redstone_control` attachment made NeoForge log "Failed to deserialize data
  attachment" (ERROR with stack trace) before our raw-tag migration read it. Fixed: `EnderBlockEntity.loadAdditional`
  hands NeoForge a copy without non-compound attachment values (NeoForge 26.x can only read compounds there);
  subclasses still get the raw tag.

Found, not migration bugs, left as is:
- Capacitor banks never push upwards and energy conduits do not pull, so a bank directly below a conduit cannot feed
  it (same on 1.21.1).

| Format change in the port | Handling |
| --- | --- |
| Saved data path: `<dim>/data/enderio_<name>.dat` -> `dimensions/<ns>/<path>/data/enderio/<name>.dat` (conduit networks, travel targets, capacitor bank networks). Overworld/nether/end also moved from the world root, `DIM-1`, `DIM1`; vanilla's `DimensionStorageFileFix` only moves vanilla files and leaves ours behind. | `foundation/migration/LegacySavedDataMigration` moves the files on `ServerAboutToStartEvent` (after vanilla's file fixer, before any level loads). Never overwrites an existing new file. Contents unchanged (same NBT, the file keeps its `DataVersion`; our `SavedDataType`s have no `DataFixTypes`, so no DFU runs, and none is needed: no stacks inside). |
| NeoForge attachments are read as a child compound per key; the 7.0 `enderio:redstone_control` attachment was a bare string. | `EIOAttachments.migrateLegacyRedstoneControl` reads the string from the raw block entity tag (`MachineBlockEntity`, `CapacitorBankBlockEntity`, `LegacyMachineBlockEntity`). `io_config`/`action_range` were compounds and still load. |
| Vanilla formats changed since 1.21.1 (item components, e.g. `stored_enchantments`/`enchantments` lost `levels`; text components are NBT instead of JSON strings; `chain` -> `iron_chain`). Vanilla's DataFixer does not look inside modded block entities, our data components or stored souls; a stack that fails to parse is silently dropped by our inventories. | endercore `LegacyDataFixer`: (1) `EnderBlockEntity` stamps `enderio:data_version` on save/update tags; unstamped data = 1.21.1, and every nested `{id, count[, components][, Slot]}` stack (inventories, conduit inventories, facades, stacks inside `enderio:*` components) goes through `References.ITEM_STACK`. (2) `Soul` codec writes `data_version`; unversioned entity tags go through `References.ENTITY_TREE`. (3) Item filter components use `withLegacyFallback(ItemStack.OPTIONAL_CODEC)` (upgrade + retry when a stack fails to parse). (4) Paint (`PaintUtils.getBlockFromRL`, `BlockPaintData`) and travel anchor icons fall back to vanilla's block/item rename fixes for unknown ids. |
| `enderio-modded-conduits`: only AE2 (ME conduits) is ported; Mekanism/RS conduits are not. A bundle with an unknown conduit used to fail to load entirely (also on 1.21.1). | **Hidden conduits** (`content/conduits/bundle/HiddenConduits`): a conduit that is not in the conduit registry keeps its `Conduits`, `Connections` and `NodeData` entries as raw NBT at their list positions and is written back unchanged (byte-for-byte when the visible conduits did not change). Hidden conduits are server-only (the client gets `HiddenConduitCount`), do not render, connect, tick, transfer or drop, add no shapes, and count towards `MAX_CONDUITS`. Removing the bundle (breaking or wrenching its last visible conduit or facade, `/setblock`) loses them with a WARN line: their items do not exist. A bundle with only hidden conduits has the empty-bundle outline (to find and break it) and no collision. When the conduit is registered again, the next load restores it (node data from `NodeData`, connections re-form in `onLoad`); an unreadable connection config of a restored conduit falls back to the default (logged) instead of failing the bundle. The conduit network saved data drops networks of unknown conduit types (one ERROR line per level load; no context data is lost, the Mekanism/RS conduits have no network contexts). Guide: `docs/re-enabling-mekanism-rs-conduits.md`. ME conduits are hidden the same way without AE2, and every modded conduit on Fabric (the addon is NeoForge only). |
| `enderio:farming_station` feature flag and pack (an experiment the block was never tied to, also on 1.21.1). | Removed on both loaders; the farming station is always available. Vanilla reads `level.dat`'s `enabled_features` leniently: one unknown id resets it to the default flags, which would also drop a world's niard/enderface experiments and disable their packs. `foundation/migration/RetiredFeatureFlags` (applied by the shared `LevelStorageSourceMixin` to `LevelStorageSource#readDataConfig`) drops the retired id first; the missing pack is only vanilla's "Missing data pack" line. |
| Painted block entities moved to `ValueInput/ValueOutput` "with the same keys"; `ItemStackHandler`/energy/UUID/owner NBT rewritten. | Checked: same keys and layouts (`Items:{Items:[{Slot,..stack}],Size}`, UUID int arrays, `Paint`/`Paint2`). No migration needed. |
| Registry ids. | Compared all literal registration names 1.21.1 vs port: identical. The JEI plugin uid (`enderio:machines` -> `enderio:base`) is not world data. No aliases needed (NeoForge has `DeferredRegister#addAlias` if one is ever needed). |

Accepted as lost or not handled:
- Ender IO data components inside vanilla containers are not version-stamped: only failures are repaired (filter stacks,
  paint/icon ids, souls). A legacy stack that still parses keeps old-style data (e.g. a JSON-string custom name in a
  filter ghost stack shows as raw JSON).
- Unstamped block entity NBT written by hand in 26.x (`/setblock ... {...}`) is treated as 1.21.1 data; vanilla fixes are
  mostly idempotent on current data.
- Mekanism/RS conduits work again only once their modules return (until then they are hidden, see above); loose items
  of those modules (chemical filters in chests) are vanilla's unknown-item problem. The legacy (pre-7.1) conduit bundle
  format still fails as a whole if it contains an unknown conduit.
- Hidden conduits are lost when their bundle is removed (logged).
- Modded dimensions with nested paths (`dimensions/<ns>/<a>/<b>`) are not scanned for legacy files.
- A filter ghost stack that still parses as 26.x data keeps 1.21.1-style values (see first item); stacks that fail to
  parse (e.g. any enchanted item) are upgraded whole, names included (checked in the real-world test).

Not covered by the real-world test: the nether/end (only empty saved data files there), entities in the entities
folder, Mekanism/RS conduits (the shared `conduits/HiddenConduitTests` cover them with a bundle written from the 1.21.1
codecs, `legacy_1_21_1/conduit_bundle_modded.snbt`), the full-world path through `level.dat`/`DimensionStorageFileFix`
(the game test server always starts a fresh world, so the chunks and data files are injected into the running level
instead).

## Next steps, in order

1. ~~Finish `enderio` common errors~~ (done). Behaviour changes to verify in game:
   - Legacy 7.0 `redstone_control` attachment (bare string) is read from the raw tag (see "World migration");
     `action_range`/`io_config` legacy attachments still load through NeoForge.
   - Travel/teleport: `EntityTeleportEvent` needs a `ServerLevel`, so the client no longer posts it before sending a
     travel request; the server still posts it.
   - Powered toggled items (electromagnet, levitation staff) tick server-side only (`Item#inventoryTick` is server-only).
   - Weather obelisk sets server-wide weather (`MinecraftServer#setWeatherParameters`, vanilla moved weather there).
   - Soul vial: on a successful capture the `EntityInteract` event is now cancelled, so the target's own interaction
     (trading, horse inventory) no longer runs on the discarded entity.
   - Powered spawner: entities are created with `EntitySpawnReason.SPAWNER` and normal spawn checks (e.g. no hostile
     mobs in peaceful), like the vanilla spawner.
   - Slicer accepts items tagged `#minecraft:axes` whose `Tool` mining speed on logs beats `ToolMaterial.WOOD`.
   - Solar panels use `level.getDefaultClockTime()` (the dimension's default world clock).
   - Untested at runtime: `RecipeMapMixin` (MixinExtras `@Local` on `RecipeMap.create`), `SingleItemRecipeAccessor`.
2. **Client rewrite** (~924 errors): block/conduit/painted models (26.x `BlockStateModel`, `BakedQuad` record),
   block-entity renderers (render-state/submit system), GUI leftovers, particles, hang glider renderer.
3. **Datagen**: ported (see "Datagen"). Once main compiles: run `runClientData` + `runServerData`, fix runtime
   validation failures (missing blockstates/item definitions), review and commit the regenerated output.
4. ~~Re-enable and port JEI; reconsider CC: Tweaked.~~ Done (compiles); needs in-game testing, see "Integrations".
5. Run unit tests and gametests, then launch the client.
6. ~~Port `enderio-modded-conduits`~~ (AE2 done; Mekanism/RS/LaserIO wait for 26.3 builds). Datagen done, bundled
   into `enderio`, ME conduit server game test passes. Still to check in a client: ME conduit rendering, AE2 facades.
7. **Multiloader restructure** and Fabric (`TransferAdapters` equivalent over Fabric Transfer API, registration,
   networking, menus, client hooks, config via Forge Config API Port).

## Commit history on the branch

- `96ef4f421` EnderCore ported to 26.3
- `56040930e` shared transfer/NBT infrastructure
- `c9f55d7bd` transfer journal sharing, recipe lookup, item capability providers
- `3059440aa` recipes, loot, saved data, block capabilities, block API
- `325b2e506` conduits, glass, item registration, misc API fixes
