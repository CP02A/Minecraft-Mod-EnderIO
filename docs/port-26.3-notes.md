# Ender IO on Minecraft 26.3: port notes

Developer notes kept from the port of Ender IO 8.2 (Minecraft 1.21.1) to Minecraft 26.3 (Ender IO 8.3, NeoForge and
Fabric). They record the decisions that are not obvious from the code, the formats that changed, and the known gaps.

Related documents:

- `docs/fabric-port-plan.md`: the multiloader layout (`endercore`/`enderio` shared sources, `*-fabric` projects),
  the platform services, the isolation rules and the progress log of every pass (sections 7 to 12).
- `docs/Isolation-rules.md`: the rules the build enforces between the loaders.
- `docs/testing.md`: every test suite, how to run it and what it needs.
- `docs/release-notes-26.3.md`: the player-facing changes (world upgrade, behaviour changes, integrations, known issues).
- `docs/addon-migration-26.3.md`: API changes for addons.
- `docs/re-enabling-mekanism-rs-conduits.md`: bringing back the Mekanism and Refined Storage conduits.
- `docs/backport-1.21.1-security.md`: fixes found during the port that also apply to 1.21.1.

Versions at the time of the port: Minecraft 26.3, NeoForge 26.3.0.102, Java 25, MDG 2.0.148, Gradle 9.8.2, JEI
31.17.0.109; Fabric Loader 0.20.1, Fabric API 0.166.2+26.3, Loom 1.19.4. No Parchment (26.x is unobfuscated).

Looking things up: the full 26.3 sources are available after a build:
`enderio/build/moddev/artifacts/minecraft-patched-26.3.0.102-sources.jar` (Minecraft with NeoForge patches) and
NeoForge's `neoforge-26.3.0.102-sources.jar` in the Gradle cache. Unzip them outside the repository and grep them;
many classes moved or vanished since 1.21.1 (e.g. `Tuple`, `AxeItem`, `NumberProvider`, block `codec()`,
`FuelValues`), so check rather than rely on memory.

## Architecture decisions (server side)

- **Transfer API.** NeoForge 26 replaced `IItemHandler`/`IFluidHandler`/`IEnergyStorage` with transactional
  `ResourceHandler<ItemResource|FluidResource>` / `EnergyHandler`. Ender IO keeps its own simulate/execute interfaces in
  `com.enderio.core.common.transfer` (`IItemHandler`, `IFluidHandler`, `IEnergyStorage`, ...). The loader bridge is
  `Services.TRANSFER` (`find*`, `cache*`, `expose*`; NeoForge: `platform.neoforge.transfer.NeoForgeTransferAdapters`,
  Fabric: Transfer API and Team Reborn Energy), Ender IO's own capabilities go through `Services.LOOKUPS`, and block
  entities use `EnderBlockEntity#getSelfItems`/`getNeighbouringItems` etc. Exposed handlers have a state owner
  (`StateSnapshotter<S>`) that must be a **stable object** (journals are cached per owner so rollbacks stay ordered).
  `TransferHelpers` replaces `ItemHandlerHelper.insertItem` and `FluidUtil.tryFluidTransfer`; `ItemTransfer.fluid(stack)`
  / `energy(stack)` replace `FluidUtil.getFluidHandler` etc. Known behaviour change: change callbacks fire for
  transfers that another mod later rolls back.
- **Block entities.** `EnderBlockEntity` bridges the `ValueOutput/ValueInput` save API to the old
  `saveAdditional(CompoundTag, Provider)` / `loadAdditional(CompoundTag, Provider)`, so most block entities did not need
  rewriting. Painted block entities use `ValueInput/ValueOutput` directly (same keys).
- **Recipes.** `RecipeSerializer` is a record; each recipe keeps a `Serializer` holder class with `CODEC`/`STREAM_CODEC`,
  registered in `EIORecipes`. Non-vanilla recipes implement `EnderRecipe` (endercore) or `MachineRecipe`. Clients no
  longer receive recipes from vanilla: use `RecipeLookup.of(level)`; Ender IO's recipe types are synced with
  `RecipeLookup.syncToClients` (JEI and the client-side machine recipe caches read them from there).
- **Smelting -> alloy smelting conversion** moved from `RecipeManagerMixin` to `RecipeMapMixin` (recipes are a
  reloadable registry; `RecipeMap.create` builds the lookup maps). Converted recipes are not registry entries.
- **Saved data** uses `NbtSavedDataType.create(...)` (endercore) to keep the NBT format. Files moved to
  `dimensions/<ns>/<path>/data/enderio/<name>.dat` (see "World migration").
- **Config types.** FML renamed `ModConfig.Type.COMMON` to `LOCAL` (and `SERVER` to `SYNCED`). The common configs are
  registered as `LOCAL`; file names are unchanged.
- **Energy conduit** exposes `EnergyConduitStorage` through `Conduit#proxyEnergy`: it holds no energy, and the handlers
  it forwards to are journaled through nested transactions.
- **Painted block items** apply paint in NeoForge's `BlockItem#onBlockPlacedBy` hook (vanilla's
  `updateCustomBlockEntityTag` is static now).
- **Block items follow their block's feature flag** (`ItemDeferredRegister.blockItemProperties`, like vanilla 26.3's
  `Items.registerBlock`); with a flag off, the item is hidden from creative tabs, recipes and loot.
- **Mixins** are strict: `enderio.mixins.json` has `"injectors": {"defaultRequire": 1}`, so a non-matching injector
  crashes at load (a clean start proves they all match).
- Helpers added on the way: `EntityNBT.saveWithoutId`/`create`, `EnderBlockEntity.readAsTag(ValueInput)`, `FuelHelper`
  (cooking fuel via loot context), `FusedQuartzBlockItem` (blocks no longer provide item tooltips), `StackNBT`,
  `INBTSerializable`, `SlotItemHandler`.

## Architecture decisions (client side)

- **Dynamic models are block state model types** (`CustomUnbakedBlockStateModel`), because 26.x block models bake to
  static quads; item models are 26.x `ItemModel` types. The 1.21 model JSON loaders (`enderio:painted_block`,
  `enderio:conduit`, `enderio:facades_item`, `enderio:conduit_item`, `enderio:io_overlay`) are gone. Formats below.
- **Quads.** `foundation/model/Quads` replaces `IQuadTransformer`/`QuadTransformers` for the immutable `BakedQuad`
  record. `ItemGeometry` bakes block-model geometry for custom item models like vanilla `CuboidItemModelWrapper`.
- **Tints** are `BlockTintSource` lists indexed by tint index (no negatives). Painted blocks: 0-7 paint, 8-15 bottom slab
  paint (`PaintedBlockColor.TINT_OFFSET`). Conduit bundle: 0-15 dye colours, 16+ facade tints
  (`ConduitFacadeColor.FACADE_TINT_OFFSET`). Tint colours are ARGB (a missing alpha byte makes the block invisible).
- **Block entity renderers** use extract/submit; level access only in `extractRenderState`. Hand-written geometry goes
  through `submitCustomGeometry` with `EIORenderTypes`; sprites through `ClientSprites.block(id)`.
- **Glowing outlines** (travel anchors, enderface targets): `OutlineRendering` submits geometry with
  `RenderTypes.outline(...)`.
- **World in GUI** (IO config overlay, enderface screen): `BlockSceneRenderState` + `BlockSceneRenderer`
  picture-in-picture; fluids through `RecordedFluidGeometry`; ghost neighbours are translucent quads.
- **GUI**: no global shader colour. Fluids via `FluidGuiRendering` (tint per blit); faded items are covered with a
  translucent fill; every literal text colour needs an alpha byte (alpha 0 is not drawn in 26.x;
  `:enderio:checkClientSources` guards this).
- **Facades** are part of the conduit bundle model (hidden facades = translucent layer, alpha 0x55), no longer drawn by
  `AddSectionGeometryEvent`.
- **Range boxes** use their own particle group (`RangeParticleGroup`, render type `enderio:range`; the name must be an
  identifier for Fabric's `ParticleGroupRegistry`) that culls by the box.
- **Client-facing API changes:** `TravelRenderer` is extract -> `Submitter`; the hang glider hook is
  `extractHangGlider(player, partialTick)` -> `HangGliderSubmitter`; `ConduitModelModifier#createConnectionQuads` lost
  the `RenderType` parameter (called per cull face and with `facing == null`).
- **Mixins**: `GliderRotationMixin` injects into `LivingEntityRenderer#setupRotations(LivingEntityRenderState, ...)`;
  glider data travels on the `AvatarRenderState`. `BlockBreakingFacadeMixin` (`LevelExtractor#extractBlockDestroyAnimation`)
  replaces `BlockRenderDispatcherMixin`.
- **Jade 26.x** refuses data providers that are also component providers: the soul-bound tooltip is
  `SoulBoundDataProvider` (server) + `SoulBoundComponentProvider` (client) with the same uid.

### Model formats (datagen emits these)

| What | Format |
| --- | --- |
| Painted block (blockstate) | `{"variants": {"": {"type": "enderio:painted_block", "reference": "minecraft:oak_fence"}}}` |
| Painted block (item, `items/*.json`) | `{"model": {"type": "enderio:painted_block", "model": "<reference item geometry, e.g. minecraft:block/oak_fence_inventory>", "item_texture_rotation": "west"}}` (rotation optional) |
| Conduit bundle (blockstate) | `{"variants": {"": {"type": "enderio:conduit"}}}` (facades are part of this model) |
| Machine IO overlay (blockstate) | per variant: `{"type": "enderio:io_overlay", "model": {"model": "enderio:block/alloy_smelter", "y": 90}}` (wraps any block state model) |
| Conduit item | `{"model": {"type": "enderio:conduit", "model": "enderio:item/conduit"}}` (plain block model geometry) |
| Facade items | `{"model": {"type": "enderio:facade", "model": "enderio:block/conduit_facade", "overlay": "enderio:block/conduit_facade_overlay"}}` |
| Fluid tank items | composite of the tank block model and the special model `enderio:fluid_tank_contents` |
| Enderman head | vanilla skull model for `EnderSkullBlock.EIOSkulls.ENDERMAN` (`CreateSkullModels`), skull kind `enderio_enderman` |
| Glass item tints | `minecraft:constant` tint with the dye's map colour (block tints are registered in code) |
| Item properties | none registered in code; vanilla component conditions (soul vial `has_component enderio:soul`, void vial `has_component enderio:item_fluid_content`, conduit probe `select component enderio:probe_state`, Enderios `custom_name == "soiredne"`, case-sensitive) |
| Standalone models | loaded by id: conduit parts (`ConduitAdditionalModels` + `ConduitModelModifier#getModelDependencies`), `block/travel_anchor_backdrop`, hang gliders (`models/enderio_glider/<item>.json`, generated by `GliderModels3D`). `StandaloneModelCoverageTests` checks every id. |

On Fabric, NeoForge's `neoforge:composite` and `neoforge:fluid_container` model loaders are provided by
endercore-fabric (`endercore:composite`, `endercore:fluid_container`), and buildSrc's `NeoForgeAssetTranslator`
rewrites the asset keys in the Fabric jar (see plan section 12.5).

## Datagen

- Run **only** `./gradlew :enderio:runClientData` (and `:enderio-modded-conduits:runClientData`); the output in
  `src/generated/resources` is committed and a run must write no changed file. There is no `serverData` run: two runs
  into one output folder delete each other's files (each run's `HashCache` purges what its own providers did not write);
  the client run registers the server providers too.
- `EnderIODataGen` listens to `GatherDataRegistryEntriesEvent` (recipes, advancements, loot tables and the conduit
  registry are datapack registry entries), `GatherDataEvent.Server` (tags, data maps, soul data, loot modifiers) and
  `GatherDataEvent.Client` (`client.EnderIOClientDataGen`: models, language, sounds, Athena pack).
- **Recipe bootstrap runs before item components are bound**: no `ItemStack`/`FluidStack` may be created in recipe
  providers, recipe/ingredient constructors or codecs (they run at datapack load in game too). Outputs are
  `ItemStackTemplate`/`FluidStackTemplate`; `ConduitBlockItem.templateFor(conduit, count)` builds conduit results.
- `SubRecipeProvider` helpers (`tag`, `sized`, `sizedFluid`, `fluidTag`, `shaped`, `shapeless`, `lookup`, `recipeKey`)
  exist because tag ingredients and vanilla builders need an item lookup. Sized ingredients serialize with
  `NESTED_CODEC`.
- `EIOModelProvider` (vanilla `ModelProvider` + NeoForge builders) writes the client's own unbaked records, so the JSON
  always matches their codecs, and throws for any block/item without a definition (`getKnownBlocks` skips the
  hand-written `cold_fire` and `block_detector` blockstates).
- Dropped: `AthenaCapacitorBankBlockStateProvider` (no Athena 26.x build; `AthenaProvider` definitions are still
  generated). JEI/Jade lang keys are spelled out in `EIOLanguageProvider` (from when those integrations were excluded);
  they could use `JEILang`/`EIOJadePlugin` constants again.

## World migration (1.21.1 worlds)

What players see is in the release notes. Internals:

| Format change | Handling |
| --- | --- |
| Saved data path: `<dim>/data/enderio_<name>.dat` -> `dimensions/<ns>/<path>/data/enderio/<name>.dat` (conduit networks, travel targets, capacitor bank networks); vanilla's `DimensionStorageFileFix` only moves vanilla files. | `foundation/migration/LegacySavedDataMigration` moves the files on `ServerAboutToStartEvent` (after vanilla's file fixer, before any level loads); never overwrites a new file. Contents unchanged. |
| The 7.0 `enderio:redstone_control` attachment was a bare string; NeoForge 26.x reads attachments as compounds. | `EIOAttachments.migrateLegacyRedstoneControl` reads it from the raw tag; `EnderBlockEntity.loadAdditional` hands NeoForge a copy without non-compound attachment values (no ERROR line). |
| Vanilla formats changed (item components, text components as NBT, `chain` -> `iron_chain`); vanilla's DataFixer does not look inside modded block entities, Ender IO's components or stored souls. | endercore `LegacyDataFixer`: `EnderBlockEntity` stamps `enderio:data_version`; unstamped data is 1.21.1 and every nested stack goes through `References.ITEM_STACK`. `Soul` writes `data_version`; unversioned entity tags go through `References.ENTITY_TREE`. Item filter components retry with an upgrade when a stack fails to parse. Paint and travel anchor icons fall back to vanilla's rename fixes. |
| Conduits whose type is not registered (Mekanism/RS while their modules are off, ME without AE2, every modded conduit on Fabric). | **Hidden conduits** (`content/conduits/bundle/HiddenConduits`): their `Conduits`/`Connections`/`NodeData` entries are kept as raw NBT and written back unchanged; server-only, no rendering, ticking, shapes or drops; count towards `MAX_CONDUITS`; restored on load once the conduit is registered again. The conduit network saved data drops networks of unknown types. |
| `enderio:farming_station` feature flag and pack removed. | `foundation/migration/RetiredFeatureFlags` (shared `LevelStorageSourceMixin`) drops the retired id before vanilla reads `enabled_features`, which would otherwise reset all of a world's experiments. |
| Registry ids. | Unchanged (compared all registration names). The JEI plugin uid (`enderio:machines` -> `enderio:base`) is not world data. |

Tests: endercore `LegacyDataFixerTests`, `gametests/migration/WorldMigrationTests` (handcrafted SNBT) and
`RealWorldMigrationTests`, which loads a real 1.21.1 world (`src/gametest/resources/enderio_tests/legacy_1_21_1/`:
saved data files at their old paths, the scene's two chunks cut out of `region/r.1.1.mca` as
`region/chunk_62_62.nbt`/`chunk_63_62.nbt`, DataVersion 3955, and the same scene as the structure template
`data/enderio_test/structure/legacy_1_21_1_scene.nbt`). The fixture was made on the `1.21.1` branch (temporary
worktree, nothing committed there) by a throwaway game test that built the scene at (1000, 100, 1000), let it tick and
let the server save the world. The scene has machines with named/enchanted items and IO config, conduit bundles with
facades, filters and redstone-gated connections, capacitor banks, travel anchors, painted blocks and soul vials. Not covered: nether/end contents, entities in the entities folder, the full
`level.dat` path (the game test server always starts a fresh world, so data is injected into the running level).

Accepted as lost or not handled: Ender IO components inside vanilla containers are not version-stamped (only parse
failures are repaired); hand-written unstamped block entity NBT in 26.x is treated as 1.21.1 data (vanilla fixes are
mostly idempotent); hidden conduits are lost when their bundle is removed (logged); the pre-7.1 conduit bundle format
still fails as a whole with an unknown conduit; modded dimensions with nested paths are not scanned for legacy files.

## Integrations

| Mod | NeoForge 26.3 | Fabric 26.3 |
| --- | --- | --- |
| JEI | live (31.17.0.109); one plugin `enderio:base` (the old `enderio:machines` plugin was merged in) | live (`jei-26.3-fabric`) |
| Jade | live (26.3.5) | live (26.3.5+fabric) |
| CC: Tweaked | live (1.121.0) | live |
| Curios / Trinkets | Curios 17.0.1+26.3 | Trinkets Updated 4.2.1+26.3 (`legs/charm` slot mirrors the Curios `charm` slot) |
| Applied Energistics 2 | live (26.3.1-alpha, only on Modrinth; needs GuideME) through `enderio-modded-conduits` | no (the addon is NeoForge only; ME conduits are hidden) |
| Mekanism | no 26.3 build (latest `1.21.1-10.7.19.85`): module excluded | no |
| Refined Storage | no 26.3 build (latest `3.2.1` for 26.1.2): module excluded | no |
| LaserIO | no 26.3 build (latest `1.10.2` for 26.1.2) | no |
| Almost Unified | no 26.3 build (latest `1.21.1-1.4.2`): no-op stub | no |
| FTB Ultimine | no 26.3 build (latest `26.1.2.7`): sources excluded | no |
| Athena (CTM) | no 26.x build: blockstate provider dropped | no |

Availability checked 2026-11-11/12. Integrations are optional (`compileOnly` on Fabric, never nested); a game test
checks that no integration class loads without its mod. How to re-enable a stubbed one: the excluded source folders
are listed in `enderio/build.gradle.kts` and `enderio-modded-conduits/build.gradle.kts`; the modded conduit modules
have their own guide (`docs/re-enabling-mekanism-rs-conduits.md`).

Integration notes:

- JEI 26.x hands plugins no recipe map (see `RecipeLookup` above). `util/BackgroundRecipeCategory` re-adds the removed
  `getBackground()`/`getTooltipStrings()`. JEI's transfer check needs `Slot#allowModification` on every filled recipe
  slot on the client, so machine state the slots depend on (the alloy smelter's mode) must be synced.
- Jade 26.x takes the block name/icon from the pick-block result; facade-covered bundles are shown as the facade block
  (`BlockAccessor.Builder#fakeBlock` is gone).
- Curios classes live in a nested `Impl` class so nothing Curios loads without the mod.
- `enderio-modded-conduits` is bundled into `enderio` (Jar-in-Jar); AE2 stays optional (`ModLoadedCondition("ae2")`,
  module initialized only when AE2 is loaded). Ender IO's own runs load the addon without AE2;
  `-PgametestWithAe2` adds it.

## Known gaps

- Not covered by tests: dragging JEI ghost ingredients into filters, the crafting-table extension for
  `ShapedEntityStorageRecipe`, subtype interpreters, dense ME conduit channels, AE2 facades and ME conduit rendering,
  the enderface travel target outline (the enderface is behind its feature flag), facades on modded conduits.
- IO config overlay ghost neighbours: blocks without a block model (chests) are not drawn and ghosts show no block
  entity (same in 1.21.1).
- Enderface screen: without a stored angle it looks at the scene from below (same numbers as 1.21.1).
- Travel anchor icons render as the item plus a glowing outline in front of the glowing backdrop (1.21.1: outline only).
- Breaking overlay on a hidden (yeta wrench) facade shows on the faded facade.
- Geometry keys are not implemented for the dynamic models (no section mesh caching across identical states).
- The excluded Mekanism module of `enderio-modded-conduits` still uses `RenderSystem#setShaderColor` and the old
  transfer/module APIs; port them when it is re-enabled.
- Dead lang keys kept for Crowdin (also unused in 1.21.1): `ConduitLang.FLUID_CONDUIT_CHANGE_FLUID1..3`,
  `ToolsLang.SOUL_VIAL_ERROR_BOSS`, `AdvancementsLang.MULTIBLOCK_CONNECTED_TEXTURES`.
- Fabric specifics (behaviour differences, what differs from NeoForge on the client, Sodium shading) are listed in
  `docs/fabric-port-plan.md` sections 11 and 12.5.

## Final verification before 8.3 (2026-11-12)

On the `26.3` branch after merging the first Fabric client runs and retiring `porting/`:

| Check | Result |
| --- | --- |
| `./gradlew build` (unit tests, isolation checks, `checkClientSources`, `checkSharedSources`), `-p buildSrc test` | green; buildSrc 32/32 |
| `:enderio:runClientData` | 0 files written |
| `:enderio:runGameTestServer`, with `-PgametestWithAe2` | 102/102, 102/102 |
| `:enderio-modded-conduits:runGameTestServer` | 2/2 |
| `:endercore-fabric:runGametest` | 27/27 |
| `:enderio-fabric:runGametest`, with `-PwithIntegrations` | 125/125, 125/125 |
| `:enderio:runClientScreenshotTests` | 90/90 shots match (incl. JEI; `jei_transfer_vat` 0.000 %) |
| `:endercore-fabric:runClientGametest` | passes |
| `:enderio-fabric:runClientGametest -PscreenshotTests=all`; `-PwithIntegrations -PscreenshotTests=jei,integrations` | 80/80; 16/16 (JEI counts equal the server's) |
| `:enderio-fabric:runCompatServer`, `:enderio-fabric:runCompatGametest`, `:enderio:runCompatServer` | 0 problems; 125/125, 0 problems; 0 problems |
| `runServer -PendercoreStopAfterStart` (endercore-fabric, enderio-fabric) | start and stop cleanly |

Fixed during this verification: `HiddenConduitTests` compared raw NBT bytes, which differ in compound key order with
Lithium (`runCompatGametest`); 15 Fabric screenshot references updated for fixes merged from the NeoForge side.
