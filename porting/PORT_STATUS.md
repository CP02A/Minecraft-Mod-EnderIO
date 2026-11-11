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
| `endercore` | Compiles; 32/32 unit tests passed earlier (re-run after the latest helpers were added). |
| `enderio` common code | **~103 compile errors** left (from ~720). See `common_errors_snapshot.txt`. |
| `enderio` client code | **~924 compile errors**, essentially untouched. |
| `enderio` datagen (`src/datagen`) | Not ported. |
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
- **Other helpers added:** `EntityNBT.saveWithoutId`, `FuelHelper` (cooking fuel via loot context),
  `FusedQuartzBlockItem` (blocks no longer provide item tooltips), `StackNBT`, `INBTSerializable`, `SlotItemHandler`.
- Integrations stubbed/disabled: curios, almostunified, jade, laserio, ftb ultimine, cctweaked, jei (+ `jei_machines_to_merge`).
  `enderio/build.gradle.kts` excludes their source folders. Note: a CC: Tweaked 26.3 build exists in the Gradle cache.

## Next steps, in order

1. **Finish `enderio` common errors** (`common_errors_snapshot.txt`). Known remaining items:
   conduit bundle block entity update-tag / `onDataPacket`, `ConduitNetworkSavedData` (Optional NBT getters, chunk
   events), energy conduit capability (expose `EnergyConduitStorage` through `TransferAdapters`), soul vial and
   powered spawner entity creation (`EntityType.create(ValueInput, …)`), weather obelisk (`WeatherData`),
   bonemeal (`BonemealSource`), `EntityTeleportEvent` constructors, crafter (`assemble(input)`), recipe builder
   (`ShapedEntityStorageRecipeBuilder`), `RecipeManagerMixin`, `EIOAttachments` serializer, `EIOEntities`
   (`ResourceKey` for builder), config registration, datapack registry event, painted block entities, travel anchors,
   `SizedFluidIngredientHelper`, `EntityType` tag checks (`builtInRegistryHolder().is(tag)`), solar day time
   (`getDefaultClockTime()`), Slicer axe check (no `AxeItem`; use `ItemTags.AXES`).
2. **Client rewrite** (~924 errors): block/conduit/painted models (26.x `BlockStateModel`, `BakedQuad` record),
   block-entity renderers (render-state/submit system), GUI leftovers, particles, hang glider renderer.
3. **Datagen**: vanilla `ModelProvider`, recipe bootstrap (`RecipeProvider.asBootstrap`), loot providers; regenerate.
4. Re-enable and port **JEI**; reconsider CC: Tweaked.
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
