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
Fabric later: Loader 0.20.1, Fabric API 0.166.0+26.3, Loom 1.20.0-alpha.23. No Parchment (26.x is unobfuscated).

## Current state (as of commit 325b2e506)

| Module | State |
| --- | --- |
| `endercore` | Compiles; 32/32 unit tests pass. |
| `enderio` common code | **Compiles.** The 11 errors left in `common_errors_snapshot.txt` are all in client-only classes outside `client` packages (`ConduitModelModifier`, `ClientIntegration`, `EnderIOSelfClientIntegration`, `BlockRenderDispatcherMixin`) and belong to the client rewrite. |
| `enderio` client code | **~924 compile errors**, essentially untouched. |
| `enderio` datagen (`src/datagen`) | **Type-checks (0 errors)** against main; not run yet. See "Datagen". |
| `enderio-modded-conduits` | Commented out in `settings.gradle.kts` (`TODO(26.3)`). |
| Fabric | Not started. |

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
- **Block entities.** `EnderBlockEntity` bridges the new `ValueOutput/ValueInput` save API to the old
  `saveAdditional(CompoundTag, Provider)` / `loadAdditional(CompoundTag, Provider)` so ~30 classes did not need rewriting.
- **Recipes.** `RecipeSerializer` is a record; each recipe keeps a `Serializer` holder class with `CODEC`/`STREAM_CODEC`,
  registered in `EIORecipes`. Non-vanilla recipes implement `EnderRecipe` (endercore) or `MachineRecipe`.
  Clients no longer receive recipes: use `RecipeLookup.of(level)`; types needed client-side are registered with
  `RecipeLookup.syncToClients`. Recipe JSON for sized ingredients changed (`NESTED_CODEC`), so **recipes must be
  regenerated** by datagen.
- **Saved data** uses `NbtSavedDataType.create(...)` (endercore) to keep the NBT format. Files moved from
  `data/enderio_<name>.dat` to `data/enderio/<name>.dat`. **Existing worlds need a migration** (not written).
- **Config types.** FML 12 renamed `ModConfig.Type.COMMON` to `LOCAL` (and `SERVER` to `SYNCED`). Our common configs
  are registered as `LOCAL`; file names are unchanged.
- **Smelting -> alloy smelting conversion** moved from `RecipeManagerMixin` to `RecipeMapMixin` (recipes are a
  reloadable registry now; `RecipeMap.create` builds the lookup maps). Converted recipes are not registry entries.
- **Energy conduit** exposes `EnergyConduitStorage` through `TransferAdapters.exposeEnergy(..., StateSnapshotter.STATELESS)`:
  it holds no energy, and the handlers it forwards to are journaled through nested transactions.
- **Painted block entities** (`SinglePaintedBlockEntity`, `DoublePaintedBlockEntity`) use `ValueInput/ValueOutput` directly
  (same keys). Painted block items apply paint in NeoForge's `BlockItem#onBlockPlacedBy` hook (vanilla's
  `updateCustomBlockEntityTag` is static now).
- **Other helpers added:** `EntityNBT.saveWithoutId`, `EntityNBT.create` (entity from NBT with id, skips spawn checks),
  `EnderBlockEntity.readAsTag(ValueInput)`, `FuelHelper` (cooking fuel via loot context),
  `FusedQuartzBlockItem` (blocks no longer provide item tooltips), `StackNBT`, `INBTSerializable`, `SlotItemHandler`.
- Integrations stubbed/disabled: curios, almostunified, jade, laserio, ftb ultimine.
  `enderio/build.gradle.kts` excludes their source folders. JEI and CC: Tweaked are re-enabled; see "Integrations".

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
  Note: `MachinePayloadHandler.handleTransferItems` skips empty recipe slots before testing the ingredient, so the
  "fill empty slot" path never runs. This predates the port; worth checking when testing.
- **Stubbed:** Fire crafting category's 3D block+fire scene is replaced by an enlarged item icon (TODO(26.3): needs
  picture-in-picture block rendering).
- Only attribution-phase errors are checked while client code is broken (javac skips flow analysis when errors
  exist). Recheck once `enderio` compiles fully, then test in game: category layouts (text colours now need alpha),
  click areas, ghost slots, transfer handlers.

### CC: Tweaked (1.121.0, `cc-tweaked-26.3-*`) — re-enabled, compiles

API unchanged (`ComputerCraftAPI.registerBundledRedstoneProvider`). Hooked back into `EnderIO.MOD_INTEGRATIONS`.
Runtime jar `cc-tweaked-26.3-forge` (the NeoForge build keeps the `forge` name) is on maven.squiddev.cc.

### Availability of other stubbed integrations (checked 2026-11-11)

| Mod | 26.3 build? | Where |
| --- | --- | --- |
| Curios | Yes: `17.0.1+26.3` (`top.theillusivec4.curios:curios-neoforge`) | maven.theillusivec4.top |
| Jade | Yes: `26.3.5+neoforge` (`maven.modrinth:jade`) | Modrinth maven |
| Almost Unified | No (latest `1.21.1-1.4.2`) | maven.blamejared.com / modmaven |
| FTB Ultimine | No (latest `26.1.2.7`) | maven.ftb.dev |
| LaserIO | Not checked (CurseMaven file ids) | — |

Curios and Jade can be re-enabled next (bump versions in `libs.versions.toml`, drop the exclude, port the sources).

## Datagen

State: the `enderio` datagen source set **type-checks with 0 errors** (from 1166) when compiled together with main.
It has **not been run**: main (client code) does not compile yet, so nothing in `src/generated` was regenerated.
`src/generated/resources` is still the 1.21.1 output and is stale (recipes, loot tables and models changed format).

How to check: `bash porting/tools/compile_datagen.sh` compiles main + datagen in one javac run via the
`-PeioDatagenInMain` porting flag in `enderio/build.gradle.kts` (adds `src/datagen/java` to main; remove with the
`porting/` folder) and prints datagen vs main error counts. `python porting/tools/dg_errs.py [exclude]` lists datagen
errors. `dg_codemod.py` / `dg_codemod2.py` are the (idempotent) bulk rewrites that were applied.

### Structure (26.x)

- `EnderIODataGen` listens to three events:
  - `GatherDataRegistryEntriesEvent`: datapack registry entries. Recipes, advancements and loot tables are registry
    entries now: `.recipe(EnderIORecipeProvider::new)` (= `RecipeProvider.asBootstrap`), `.advancement(...)` with
    `AdvancementSubProvider`s, `.lootTable(...)` with `LootTableSubProvider`s, and the conduit registry bootstrap.
  - `GatherDataEvent.Server`: tags (`createBlockAndItemTags`), data maps, soul data, global loot modifiers.
  - `GatherDataEvent.Client` -> `client.EnderIOClientDataGen.gather` (separate class so the server run never links
    client classes): `EIOModelProvider`, language, sounds, Athena pack.
- Run configs: the old `data` run is replaced by `clientData` (`--client`) and `serverData` (`--server`), both with
  `--mod enderio --output src/generated/resources --existing src/main/resources`. Run both:
  `./gradlew :enderio:runClientData :enderio:runServerData`. Unverified whether both runs rewrite the registry
  entries; if they fight over `.cache`, drop registry gathering from one side.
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

### Needs the client port (coordination points)

- Custom model loader ids written by datagen: `enderio:painted_block` (`reference`, `item_texture_rotation`),
  `enderio:conduit`, `enderio:facades_item` (`model.parent`). If the client port turns these into custom
  `BlockStateModel`s / `ItemModel`s instead, change `PaintedBlockModelBuilder` / `ConduitModelBuilder` /
  `FacadeItemModelBuilder` and the matching calls in `EIOModelProvider`.
- Item properties became vanilla components where possible: soul vial = `has_component enderio:soul`, void vial =
  `has_component enderio:item_fluid_content` (assumes the component is removed when emptied), conduit probe =
  `select component enderio:probe_state`, Enderios = `select component minecraft:custom_name == "soiredne"`
  (now case-sensitive). The `ItemProperties.register` calls in `EnderIOClient` can then simply be deleted.
- BEWLR items: fluid tanks and the enderman head point at plain models (tank: hand-written `item/fluid_tank`,
  head: `minecraft:item/template_skull`) and need special item models from the client port.
- Conduit item still points at the hand-written `item/conduit.json` (`enderio:conduit_item` loader).
- Machine models still use `neoforge:composite` with the `enderio:block/io_overlay` child.

### Dropped / stubbed

- `AthenaCapacitorBankBlockStateProvider` (NeoForge model generators are gone and Athena has no 26.x build).
  `AthenaProvider` definitions are still generated.
- JEI/Jade lang keys are spelled out in `EIOLanguageProvider` (`jeiKey(...)`) because those integrations are
  excluded from compilation; switch back to `JEILang`/`EIOJadePlugin` once they compile.

### Main-code changes needed by datagen

None were made in `enderio/src/main`. Endercore datagen helpers (`SubRecipeProvider`) were extended.

## Next steps, in order

1. ~~Finish `enderio` common errors~~ (done). Behaviour changes to verify in game:
   - Legacy 7.0 `redstone_control` attachment (bare string) can no longer be read (`TODO(26.3)` in `EIOAttachments`);
     `action_range`/`io_config` legacy attachments still load.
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
6. Port `enderio-modded-conduits`.
7. **Multiloader restructure** and Fabric (`TransferAdapters` equivalent over Fabric Transfer API, registration,
   networking, menus, client hooks, config via Forge Config API Port).

## Commit history on the branch

- `96ef4f421` EnderCore ported to 26.3
- `56040930e` shared transfer/NBT infrastructure
- `c9f55d7bd` transfer journal sharing, recipe lookup, item capability providers
- `3059440aa` recipes, loot, saved data, block capabilities, block API
- `325b2e506` conduits, glass, item registration, misc API fixes
