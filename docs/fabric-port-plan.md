# Fabric port plan (Ender IO 26.3)

Status: phases 0, 0b and 1 done (groundwork, dependency check, platform-service scaffolding). Phase 3 is done for
endercore (shared code on platform services; 18 references left, all listed and justified, see section 9).
**endercore builds and launches on Fabric** (`endercore-fabric`, section 11): phase 5 for endercore, plus the
endercore parts of phases 6 and 7 (all platform services implemented, transfer bridge game tests pass).
**enderio runs on a Fabric server** (`enderio-fabric`, section 12): 16 server game tests incl. Transfer API/TR Energy
interop on real machines; client and integrations still excluded. Revised estimate: about 8–10 agent-sessions left
(section 12). Nothing is moved. Read together with
`docs/port-26.3-notes.md` (NeoForge 26.3 port), `docs/Isolation-rules.md` (the eight isolation rules) and
`docs/testing.md`.

Versions: Minecraft 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.166.2+26.3, Loom **1.19.4** (1.20.0-alpha.28
needs Gradle 9.9; see section 11), MDG 2.0.148 (latest as of 2026-11-11, see section 6). 26.x is unobfuscated, so
there is no Parchment, no intermediary remapping and no refmaps.

## 1. Decision: MultiLoader layout + a narrow import-rewrite shim

Two plans pulled in different directions:

- The NeoForge port's status notes (now `docs/port-26.3-notes.md`) agreed on a **MultiLoader-Template layout**: `common` (vanilla) + `neoforge` + `fabric`, with all
  loader calls behind platform services.
- `Isolation-rules.md` rule 1 describes a **shim**: shared source keeps its `net.neoforged.*` imports, and the Fabric
  build copies it and rewrites them to a mod-specific shim package.

**Recommendation: a hybrid.** Use the MultiLoader layout, with platform services and loader modules for everything
that has behaviour. Use import rewriting only for a short allow-list of NeoForge *value types and thin facades*. On
Fabric these are cheap to write, they hold no hooks, and they are used everywhere. The numbers below explain why.

### Survey: NeoForge API use (`26.3` at 5c32585e9)

Files in `src/main/java` that import `net.neoforged.*`: **endercore 41 of 150**, **enderio 274 of 926** (57 of the
185 files in `client` packages). Other source sets: datagen 32/54, gametest 33/41 (NeoForge test framework), unit tests
17/34, screenshot tests 2/18. A file counts once per area; imports are import lines.

| API area | endercore files / imports | enderio files / imports | Most used types |
| --- | --- | --- | --- |
| Events (`@SubscribeEvent`, `IEventBus`, event classes) | 6 / 11 | 79 / 175 | 76 `@SubscribeEvent` + 12 `addListener` in enderio, about 45 event types |
| Transfer / fluids / energy | 17 / 38 | 65 / 109 | `FluidStack` (65 imports), `ResourceHandler`, `EnergyHandler`, `FluidType`, `TransactionContext` |
| FML (side, dist, ModList, lifecycle) | 4 / 4 | 59 / 71 | `LogicalSide` (41), `Dist` (14), `ModList`, `FMLEnvironment`, `ModLoader` |
| Client (events, extensions, models) | 6 / 7 | 55 / 91 | `ClientPacketDistributor` (19), `IQuadTransformer`, `IGeometryLoader`, `IClientFluidTypeExtensions` |
| Capabilities | 5 / 10 | 51 / 72 | `Capabilities` (31), `ICapabilityProvider` (27); 38 registration calls, 46 `Capabilities.*.*` uses |
| Other common (model data, util) | 3 / 3 | 34 / 41 | `ModelData`/`ModelProperty` (24), `FakePlayer`, `Lazy` |
| Registries | 9 / 16 | 20 / 34 | `DeferredRegister` (19), `DeferredHolder` (16); about 384 `Deferred*<` type uses |
| Config | 0 | 17 / 17 | `ModConfigSpec` (16) |
| Networking | 6 / 6 | 14 / 14 | `PacketDistributor`, `IPayloadContext`; 33 payload records |
| Crafting / ingredients | 1 / 1 | 13 / 17 | `SizedIngredient` (9), `ICustomIngredient`/`IngredientType` |
| Tags | 0 | 12 / 12 | `Tags` (`c:` tags) |
| Data maps | 0 | 4 / 6 | `DataMapType`, `AdvancedDataMapType` |
| Loot modifiers / conditions | 0 | 4 / 5 | `IGlobalLootModifier`, `ICondition` |
| Menus | 1 / 1 | (in networking/common) | `IContainerFactory`; 58 menu classes |
| Attachments | 0 | 2 / 2 | `AttachmentType`, plus 26 `getData/setData/hasData` calls (NeoForge-injected methods) |

Methods NeoForge adds to vanilla classes, which need no import (found by name, approximate): about 85 overrides of
extension methods (`onLoad` 20, `getModelData` 8, `getAppearance` 8, `shouldCauseReequipAnimation` 5,
`onItemUseFirst` 4, `onDataPacket` 4, ...), 90 `getCapability`/`invalidateCapabilities` calls and 26 attachment
calls.

Resources: `src/generated/resources` contains `data/neoforge/loot_modifiers`, 33 `neoforge:composite` models,
`neoforge:conditions` (`tag_empty`, `not`, `mod_loaded`) in recipes, `neoforge:loot_table_id` loot conditions and
`neoforge:fluid_container` bucket models.

### What a trial rewrite shows

`RewriteShimImportsTask` was run on the current sources with the allow-list from section 2 (16 entries; config passes
through):

| | Files rewritten | References rewritten | Files still using other NeoForge APIs |
| --- | --- | --- | --- |
| endercore | 31 | 43 | 21 (capabilities 10, transfer 17 refs, bus 6, ...) |
| enderio | 153 | 201 | 185 (41 of them client): bus 73, capabilities 72, `@EventBusSubscriber` 45, model data 24, client events 22, client models 32, player events 12, ... |

### Why this hybrid and not one of the two pure options

- **Pure shim (rule 1 for everything)** would mean implementing NeoForge's event bus and about 45 event types with
  mixins at every hook site. It would also mean the capability system, `ModelData`, the geometry loaders and injected
  interfaces for about 85 extension overrides. In short, writing a small Connector. Rule 4 is hard to meet there:
  `IItemExtension#onItemUseFirst` and similar methods would have to be added to `Item` under NeoForge's exact
  signatures, and other Fabric-side NeoForge shims (Porting Lib and others) add the same ones. And the client code
  being rewritten now would be shimmed against APIs that are already in flux.
- **Pure MultiLoader (common on vanilla only)** would mean changing about 315 files, including more than 380
  `DeferredHolder`/`DeferredItem` type references, about 65 `FluidStack` imports and 41 `LogicalSide` imports, only to
  swap one value type for an identical copy. That is a lot of churn in files other agents are editing during the
  NeoForge stabilisation, for no change in behaviour.
- **The hybrid** shims only types whose Fabric version is obvious and has no hooks. That covers 244 references in 184
  files without touching them. The real porting work (events, capabilities, client, menus) goes through platform
  services, which can be tested on their own. The allow-list keeps the shim narrow: the build fails as soon as shared
  code uses anything else.

### Layout (target, after the NeoForge port is stable)

```
endercore/common    shared code; compiles against NeoForge, may only import the allow-list (checked)
endercore/neoforge  NeoForge entry point, event subscribers, capability registration, platform service impls
endercore/fabric    Fabric entry point, platform impls, and the shim: com.enderio.core.shim.neoforged.**
enderio/common      same split; enderio/fabric depends on endercore/fabric for the shim
enderio/neoforge
enderio/fabric
enderio-modded-conduits   NeoForge only (AE2, Mekanism and RS integrations; revisit per mod)
```

- `common` compiles against NeoForge (MDG) so the IDE and the NeoForge build see the real classes. A
  `checkCommonImports` task (`RewriteShimImportsTask` with the shared allow-list, output thrown away) runs in `check`
  and fails on any other `net.neoforged` import. That is the fast check. The real check is compiling the rewritten
  copy in the Fabric project, which also catches NeoForge-injected methods such as `getData` and `getCapability`
  that need no import.
- The NeoForge projects compile `common` sources directly (as in MultiLoader-Template). The Fabric projects compile
  the rewritten copy: `sourceSets.main.java.srcDir(rewriteCommonSources)`.
- **Shim package: `com.enderio.core.shim.neoforged`**, shipped only in the endercore Fabric jar. It is mod-specific
  (rule 1). It sits inside endercore's allowed package, so `checkJarPackages` needs no exception, and `docs/testing.md`
  already expects `com.enderio.<mod>.shim`. Everything below `net.neoforged` maps 1:1, so
  `net.neoforged.neoforge.fluids.FluidStack` becomes `com.enderio.core.shim.neoforged.neoforge.fluids.FluidStack`.
- Platform services: `com.enderio.core.platform.*` interfaces loaded with `ServiceLoader`
  (`META-INF/services`), one implementation per loader module. They are Ender IO's own API, not NeoForge's, so
  rule 4 is not involved.
- License note: NeoForge is LGPL-2.1. Write shim classes from scratch against the public API shape instead of copying
  NeoForge source, or keep the shim in its own LGPL-licensed source folder.

## 2. Mapping per API area

`shim` = covered by the import rewrite. `platform` = Ender IO interface with a NeoForge and a Fabric implementation.
`fabric module` = Fabric-only code calling shared hooks.

| Area | Decision | Fabric side |
| --- | --- | --- |
| `DeferredRegister`, `DeferredHolder`, `DeferredItem`, `DeferredBlock` | shim | Shim keeps entries in order and registers them with `Registry.register` when the Fabric entry point calls `registerAll()`. `register(IEventBus)` is only called from the neoforge module, so the shim does not need it. Holders resolve with `BuiltInRegistries`. Ids stay `enderio:`. |
| Custom/datapack registries (`RegistryBuilder`, `NewRegistryEvent`, `DataPackRegistryEvent`) | platform | `FabricRegistryBuilder`, `DynamicRegistries.registerSynced`. |
| Events (79 + 6 files) | platform/fabric module | Handler bodies move to shared static hook methods, for example `ConduitHooks.onBlockBreak(...)`. NeoForge subscribers delegate to them. Fabric uses Fabric API events (`ServerTickEvents`, `UseBlockCallback`, `PlayerBlockBreakEvents`, `ItemTooltipCallback`, `ServerLifecycleEvents`, `ResourceLoader`/reload listeners, `CommonLifecycleEvents.TAGS_LOADED`, `DynamicRegistrySetupCallback`). Where Fabric has no event (`FinalizeSpawnEvent`, `EntityTeleportEvent`, `PlayerXpEvent`, `AdvancementEvent`, input updates), Ender IO's own mixins use `@Inject` and call the hook. **No event bus shim.** |
| Capabilities / transfer | platform (`TransferAdapters`) | Items and fluids use the **Fabric Transfer API**. Block lookups are `ItemStorage.SIDED` and `FluidStorage.SIDED` with `registerForBlockEntity`; items use `ContainerItemContext` + `FluidStorage.ITEM`. Energy uses **Team Reborn Energy** (`EnergyStorage.SIDED`/`.ITEM`). NeoForge 26 transfer is transactional like Fabric's: `StateSnapshotter` maps to `SnapshotParticipant`, and Ender IO's simulate/execute interfaces become nested transactions. Fluids: 1 mB = 81 droplets; amounts below 81 droplets are rounded down when we extract. The 38 capability registrations become one `BlockCapabilityRegistrar` platform call per block entity type. The 46 `Capabilities.*` lookups go through `TransferAdapters.find...(level, pos, side)`. |
| `FluidStack`, `SimpleFluidContent` | shim | Value type (fluid holder, amount, components). Codecs and stream codecs keep NeoForge's format so packets and saves look the same. Converts to `FluidVariant` + droplets in the Fabric `TransferAdapters`. |
| `FluidType`, `BaseFlowingFluid`, `IClientFluidTypeExtensions` | platform | Ender IO `FluidProperties` record. Fabric: vanilla `FlowingFluid` subclass, `FluidVariantAttributes`, `FluidRenderHandlerRegistry`. |
| Networking (33 payloads) | shim (`IPayloadContext`, `PacketDistributor`, `ClientPacketDistributor`) + platform (registration) | Payloads are vanilla `CustomPacketPayload` + `StreamCodec` and are shared unchanged. Registration uses `PayloadTypeRegistry.playC2S/playS2C` + `ServerPlayNetworking`/`ClientPlayNetworking` receivers. The shim `PacketDistributor` covers `sendToPlayer`, `sendToServer`, `sendToPlayersTrackingChunk` (`PlayerLookup.tracking`) and `sendToAllPlayers`. Payload ids stay `enderio:`. |
| Menus (58 menu classes) | platform | `IMenuTypeExtension.create(IContainerFactory)` maps to Fabric `ExtendedScreenHandlerType` (menu type + `StreamCodec` of opening data). `player.openMenu(provider, buf -> ...)` maps to `ExtendedScreenHandlerFactory`. Only the registration helper and the open calls change; menu classes stay shared. Screens are registered with vanilla `MenuScreens.register`. |
| Config (17 files) | passthrough | **Forge Config API Port** provides `net.neoforged.neoforge.common.ModConfigSpec` and `net.neoforged.fml.config.*` on Fabric, so they are **not rewritten**. Registration (`ModContainer.registerConfig`) becomes a platform call to `NeoForgeConfigRegistry.INSTANCE.register(...)`. FCAP is a required dependency and is not bundled. |
| Attachments (2 types, 26 calls) | platform | Replace `holder.getData(TYPE)` with `EIOAttachments.get(holder, TYPE)`, so shared code never calls injected methods. Fabric: `AttachmentRegistry` (persistent codec, `syncWith` for client sync), `getAttached/setAttached`. Ids stay `enderio:`. |
| Data maps (4 files) | platform | Fabric: Ender IO reload listener that reads the same `data/<ns>/data_maps/...` files for Ender IO's own data map types. |
| Tags (`Tags`, 12 files) | shim | Shim declares the `TagKey`s with the same `c:` ids (no registration, so rule 3 is fine). Fabric's conventional tags use the same `c:` names. A Fabric game test checks that every shim tag is populated. |
| `SizedIngredient`, `SizedFluidIngredient`, `FluidIngredient` | shim | Value types with the same codecs. |
| `ICustomIngredient` / `IngredientType` | platform | Fabric `CustomIngredient` + `CustomIngredientSerializer`, ids `enderio:`. |
| Loot modifiers (`data/neoforge/loot_modifiers`) | fabric module | `LootTableEvents.MODIFY`. The Fabric jar drops `data/neoforge/**`. |
| Recipe conditions (`neoforge:conditions`) | datagen | Datagen also writes `fabric:load_conditions` (`fabric:all_mods_loaded`, `fabric:tags_populated` inside `fabric:not`). Each loader ignores the other's key. |
| `LogicalSide`, `Dist`, `@OnlyIn`, `EffectiveSide` | shim | Enums/annotations; `EffectiveSide` checks the current thread. |
| `ModList`, `FMLEnvironment`, `ModLoader.postEvent` | platform | `FabricLoader.getInstance().isModLoaded`, `getEnvironmentType`. Ender IO API events (`ModLoader.postEvent`, 4 uses) become a small Ender IO callback list. |
| `ModelData`, geometry loaders, `IDynamicBakedModel`, `IQuadTransformer` | client platform | Coordinate with the client rewrite now in progress: build conduit and painted models as 26.x vanilla `BlockStateModel`/`ItemModel` with `enderio:` model types where possible. On Fabric, use the **Fabric Model Loading API** (custom unbaked model / block state resolver) and the Fabric Renderer API for dynamic quads. NeoForge `ModelData` maps to Fabric `RenderDataBlockEntity#getRenderData`. Datagen must stop writing `neoforge:composite` for shared models (rule 3 forbids registering `neoforge:` ids on Fabric), or the Fabric project gets `enderio:composite`. |
| Other client hooks | client platform | Key mappings: `KeyMappingHelper`. GUI layers: `HudElementRegistry`. Particles: `ParticleFactoryRegistry`. Colours: `ColorProviderRegistry`. Tooltip components: `TooltipComponentCallback`. Level render stages and highlight: `WorldRenderEvents`. Entity and block entity renderers: vanilla/`EntityRendererRegistry`. Item decorations: Ender IO mixin with `@Inject` and prefixed members. Recipes on the client (`RecipesReceivedEvent`): Fabric `RecipeSynchronization` or Ender IO's own payload. |
| NeoForge extension overrides (about 85) | per method | Block entity hooks (`onLoad`, `onDataPacket`, `handleUpdateTag`, `onChunkUnloaded`, `getModelData`) become methods on Ender IO's own `EnderBlockEntity`. The NeoForge override calls them; on Fabric, `ServerBlockEntityEvents` and vanilla call sites do. Item/block hooks (`onItemUseFirst`, `getAppearance`, `shouldCauseReequipAnimation`, ...) get Fabric API equivalents or prefixed (`enderio$`) mixin hooks. **No unprefixed injected NeoForge interfaces** unless listed in `allowedMembers` with a reason. |
| Access transformer (41 lines) | per loader | Fabric class tweaker / access widener `enderio.classtweaker`, kept minimal (rule 5). |
| Game tests | split | Test bodies use vanilla `GameTestHelper` + `EnderGameTestHelper` and are shared. Registration is per loader (NeoForge test framework / Fabric `fabric-gametest-api-v1`). Client tests: `fabric-client-gametest-api-v1` adapter, as described in `docs/testing.md`. |
| Integrations | per loader | JEI, Jade and CC: Tweaked have Fabric 26.3 builds (section 6). Curios has no Fabric build; use **Trinkets Updated** (`trinkets_updated`, Fabric + NeoForge) behind an Ender IO accessory-slot interface. Accessories and the original Trinkets have no 26.x build. AE2 has no Fabric build since 1.20.1, so `enderio-modded-conduits` stays NeoForge only. |

### Shim allow-list (starting set)

Rewritten: `net.neoforged.api.distmarker`, `net.neoforged.fml.LogicalSide`, `net.neoforged.fml.util.thread.EffectiveSide`,
`net.neoforged.neoforge.registries.{DeferredRegister,DeferredHolder,DeferredItem,DeferredBlock}`,
`net.neoforged.neoforge.fluids.{FluidStack,FluidStackTemplate,SimpleFluidContent}`, `net.neoforged.neoforge.fluids.crafting`,
`net.neoforged.neoforge.common.Tags`, `net.neoforged.neoforge.common.util.Lazy`,
`net.neoforged.neoforge.common.crafting.SizedIngredient`, `net.neoforged.neoforge.network.handling.IPayloadContext`,
`net.neoforged.neoforge.network.PacketDistributor`, `net.neoforged.neoforge.client.network.ClientPacketDistributor`.

Passed through unchanged (provided by Forge Config API Port): `net.neoforged.neoforge.common.ModConfigSpec`,
`net.neoforged.fml.config`.

Adding an entry needs a reason: it must be a value type or a thin facade with no hooks into vanilla. The list lives in
`buildSrc/src/main/kotlin/ShimAllowList.kt` and is used by `shimReport` (section 5).

## 3. Isolation rules: how each is enforced

| Rule | Enforcement | Status |
| --- | --- | --- |
| 1. Mod-specific shim package | `RewriteShimImportsTask` (buildSrc) rewrites `net.neoforged.X` to `com.enderio.core.shim.neoforged.X` for allow-listed names only and fails on everything else. `checkJarPackages` on the Fabric jars fails on any class in `net.neoforged.*`. | **In use** by `endercore-fabric` (section 11); no compile stubs left (`ShimAllowList.FABRIC_COMPILE_STUBS` empty since section 10.4). |
| 2. Relocate bundled libraries | GraphLib3 is Jar-in-Jar on NeoForge. On Fabric it is shaded and relocated to `com.enderio.enderio.shadow.graph3` (Shadow plugin `relocate`), so `checkJarPackages` passes without an exception. Team Reborn Energy is a mod with its own id, so it goes in as a nested jar via Loom `include`, which rule 8 allows. FCAP is a dependency, not bundled. | TR Energy nested in `endercore-fabric` and declared in `checkJarPackages.allowedNestedJars`; GraphLib: plan (enderio). |
| 3. No shared registry names | The shim registers nothing by default. If it ever must, use the `endercore_shim:` namespace through one helper that asserts the namespace. A Fabric game test `RegistryNamespaceTest` lists every registry entry and fails if `enderio`/`endercore` added one in `minecraft`, `c`, `neoforge`, `forge` or `fabric`. The Fabric jar excludes `data/neoforge/**`, and a jar resource check (extend `CheckJarPackagesTask` with `forbiddenResources`) fails if any is left. | Plan. endercore registers nothing outside `endercore:`; the game test mod uses `endercore_gametest:`. |
| 4. Injected interfaces / added members | `CheckInjectedInterfacesTask` (buildSrc) reads `fabric.mod.json` (`loom:injected_interfaces`, mixin configs) and the class files. It fails if a member added to a foreign class has no `enderio$` prefix and is not in `allowedMembers`, if a mixin field is not `@Unique`, or if a member clashes with one added by a reference jar (Fabric API bundle with its nested jars, Porting Lib, FCAP, other shims). Wired into the Fabric projects' `check` from their first commit. | **In `endercore-fabric:check`** (prefix `endercore$`, references: Fabric API bundle, FCAP, TR Energy): 0 problems; one allowed member, `RecipeManager#recipeMap` (NeoForge's signature). |
| 5. Unobtrusive mixins | The same task fails on `@Overwrite`. Review rule: `@Inject`/`@ModifyExpressionValue`/`@WrapOperation` over `@Redirect`. Mixin config, class tweaker and nested jar ids are named `enderio`/`endercore` (no refmaps on 26.x). Next step: a `@Redirect` warning in the same task. | `@Overwrite` check done; endercore's 4 mixins use `@Inject`/`@WrapOperation` with `endercore$` handlers, config `endercore.mixins.json`. |
| 6. Standard Fabric APIs | Transfer API, Team Reborn Energy, `c:` tags (see section 2). Bridge game tests in both directions, as the matrix in `docs/testing.md`. | **Done for endercore**: 9 Fabric game tests pass (section 11). |
| 7. Declared incompatibilities | `fabric.mod.json` gets `"breaks": { "connector": "*" }` (Sinytra Connector: the NeoForge build should be used there). A unit test in the Fabric project parses the generated `fabric.mod.json` and asserts the entry. | `breaks: {connector: *}` in endercore's `fabric.mod.json`; the unit test is still open. |
| 8. Verify | `checkJarPackages` for the Fabric jars (allowed: `com.enderio.core` incl. shim, `com.enderio.enderio`). A `runCompatGameTestServer` run launches with Fabric API, FCAP, TR Energy, JEI, Jade, CC: Tweaked and Create Fly, and runs the bridge tests. **FCAP is the shim partner**: on Fabric it ships real `net.neoforged.fml.config.*` and `net.neoforged.neoforge.common.*` classes (and `net.minecraftforge.*`), which is exactly the collision rule 1 guards against. Create Fabric/Porting Lib and MineColonies have no Fabric 26.3 build (section 6); Create Fly (unofficial Create port) is a large co-load test but keeps everything in `com.zurrtum.create`. | `checkJarPackages` in `endercore-fabric:check` (286 classes, all in `com.enderio.core`); server launch with FCAP + TR Energy done; compat launch planned. |

## 4. Phases, effort and order

Effort is in agent-sessions (one focused session with a verifiable result). Gates are what must be true before a phase
starts, so the Fabric work never blocks or conflicts with the NeoForge stabilisation.

| # | Phase | Gate | Effort | Verifiable result |
| --- | --- | --- | --- | --- |
| 0 | Groundwork: this plan, `RewriteShimImportsTask`, `CheckInjectedInterfacesTask` | none | done | buildSrc unit tests (12) |
| 0b | Check dependency availability for 26.3: Fabric API modules (transfer, model loading, client gametest), Team Reborn Energy, Forge Config API Port, Fabric JEI/Jade/CC:T | none | done | Section 6; versions in `libs.versions.toml` (commented out) |
| 1 | Platform service scaffolding in **new files only**: `com.enderio.core.platform` interfaces + NeoForge impls (`isModLoaded`, environment, config registration, menu type/open helper, capability registrar, attachments accessor). New code uses them; old code stays. | none (new files) | done | Section 7; `:endercore:check` green (13 new unit tests) |
| 2 | NeoForge stabilisation (main track, other agents) | — | — | enderio compiles fully, datagen run, game tests + screenshot tests green |
| 3 | Decouple shared code, area by area, small PRs in files nobody is editing, following the recipe in section 8. Progress metric: `./gradlew :endercore:shimReport :enderio:shimReport`, on 2026-11-11 **endercore 55 references in 21 files, enderio 419 references in 171 files**; endercore after its
pass: **18 in 9 files** (section 9), after the enderio server-side pass **13 in 6 files**; enderio after its server-side pass: **173 in 89 files, 90 of them in non-client code** (section 10). | Phase 2 done for the touched package | 6–8 | metric goes to 0 for non-client code; NeoForge game tests stay green |
| | 3a events: hooks + NeoForge subscribers (85 files) | | 3 | |
| | 3b capabilities: `TransferAdapters.find*` + registrar (56 files) | | 2 | |
| | 3c attachments, data maps, ModList/FML, menus, custom ingredients, fluids | | 1.5 (endercore fluids done: `FluidProperties`/`Services.FLUIDS`) | |
| | 3d datagen: `fabric:load_conditions`, no `neoforge:composite` in shared models | | 0.5 | |
| 4 | Restructure into common/neoforge/fabric (git mv in one freeze window, history kept) + `checkCommonImports` in `check` | Phase 3 non-client done, all agent branches merged, short freeze agreed | 0.5, optional (section 11) | NeoForge build/tests identical before and after |
| 5 | Fabric bootstrap: Loom projects, `fabric.mod.json` (`breaks`), shim v1, rewrite wired, `checkJarPackages` + `checkInjectedInterfaces` in `check`; endercore-fabric launches | ~~Phase 4~~ (not needed, see section 11) | **endercore done**; enderio 0.5 | `:endercore-fabric:check`, `runServer` boots |
| 6 | Fabric common implementations: registries, networking, menus, config, attachments, data maps, loot, ingredients | Phase 5 | 1.5 (endercore's services incl. fluids, `Tags` and `fluids.crafting` shims done) | Fabric server boots with enderio, recipes load |
| 7 | Transfer bridges (Transfer API items/fluids, TR Energy) + bridge game tests both directions | Phase 6 | 1 (bridges + 8 tests done; enderio exposures, conduits left) | test matrix from `docs/testing.md` passes |
| 8 | Event hooks on Fabric (Fabric API events + prefixed mixins) and server game tests ported | Phase 6 | 3 | all shared server game tests pass on Fabric |
| 9 | Fabric client: model loading (conduits, painted, facades), BE renderers, screens, HUD, keys, particles, fluids, item decorations | Phase 8 + NeoForge client rewrite done | 4–5 (client game test harness written) | client game test screenshots pass (same checks as NeoForge) |
| 10 | Integrations on Fabric (JEI, Jade, CC:T, Trinkets Updated for the Curios slots) | Phase 9 | 2 | JEI categories open in client test |
| 11 | Compat/launch tests (rule 8), CI jobs for Fabric, release packaging | Phase 10 | 1 | CI green, compat launch passes |

**Total for Fabric after the NeoForge port: about 19–23 agent-sessions** (phases 3–11; was 25–29 before
`endercore-fabric`, 20–24 before the fluid/shim/client-test session of section 10). The first Fabric artifact took one session and confirmed the hybrid approach: the shared endercore
sources compiled on Fabric after 4 tiny shared fixes, 5 client exclusions and 4 compile stubs. Savings: phase 4 is
optional (the copy-and-rewrite build works on the current layout), phase 5 is done for endercore, and phases 6 and 7
are done for endercore's services and bridges. Unchanged: phase 3 for enderio (the biggest block), the event hooks
(phase 8) and the client (phase 9). Phase 3 (6–8) also
helps the NeoForge build, because it separates hooks from logic. The client (phase 9) has the widest range, because
it depends on how much of the NeoForge client rewrite lands on vanilla 26.x model APIs.

### Order and non-blocking rules

1. Now: phases 0, 0b and 1 only (all done). They add files and touch no existing source, so they do not conflict with the
   client-rewrite and modded-conduits agents.
2. Phase 3 runs package by package after that package is stable on NeoForge (common/server code first, client
   last). Each PR keeps the NeoForge game tests green and lowers the unshimmed count. Never edit a file another agent
   has open; coordinate through the port's status notes (retired since).
3. Phase 4 (the physical move) happens once, in a freeze window after all NeoForge branches are merged. One commit
   with only `git mv` + build files, so later rebases stay easy.
4. Phases 5–11 run in their own `fabric` projects and only add files there, except small shared-hook fixes, so the
   NeoForge release can ship at any point.

## 5. Groundwork in buildSrc (done)

- `ShimImportRewriter` + `RewriteShimImportsTask`: copies source roots, rewrites allow-listed `net.neoforged`
  names in code (not in strings, text blocks or comments), keeps passthrough names, and reports or fails on the rest
  with file and line. Unit tests: `buildSrc/src/test/kotlin/ShimImportRewriterTest.kt`.
- `InjectedInterfaceChecker` + `CheckInjectedInterfacesTask`: static check over the Fabric jars as described in
  section 3, rule 4. Unit tests build class files with ASM and nested jars in memory:
  `buildSrc/src/test/kotlin/InjectedInterfaceCheckerTest.kt`.
- Run the tests with `./gradlew -p buildSrc test`. buildSrc tests do not run as part of the main build.

- `shimReport` (registered in `mod-common-conventions` for every mod project): `RewriteShimImportsTask` in report-only
  mode (`writeSources=false`, `failOnViolation=false`) with the allow-list from `buildSrc/src/main/kotlin/ShimAllowList.kt`.
  It prints the unshimmed `net.neoforged` references per package (depth 5 by default, `-PshimReportDepth=0` for full
  packages) and the most used unshimmed names, and writes the full list to `build/reports/shimReport/report.txt`. It
  excludes `com.enderio.core.platform.neoforge` (loader implementations). Nothing depends on it, so normal builds are
  unchanged. Run: `./gradlew :endercore:shimReport :enderio:shimReport`.
- `CheckInjectedInterfacesTask` is registered in `endercore-fabric` (section 11); the usage snippet is in its KDoc.

## 6. Dependency availability for 26.3 (phase 0b, checked 2026-11-11)

Checked on the mavens' `maven-metadata.xml` and the Modrinth API; jar metadata (`fabric.mod.json`, packages) was read
from the downloaded files. Coordinates are also listed, commented out, in `gradle/libs.versions.toml`.

| Dependency | Coordinates | Repository | Status |
| --- | --- | --- | --- |
| Fabric Loader | `net.fabricmc:fabric-loader:0.20.1` | maven.fabricmc.net | available |
| Loom | `net.fabricmc.fabric-loom` `1.20.0-alpha.28` | maven.fabricmc.net | available (plan used alpha.23), but needs Gradle 9.9; **1.19.4 is used** (section 11) |
| Fabric API | `net.fabricmc.fabric-api:fabric-api:0.166.2+26.3` | maven.fabricmc.net | available |
| ↳ transfer | `fabric-transfer-api-v1` 8.0.27 (`Storage`, `ItemStorage.SIDED`, `FluidStorage`, `ContainerItemContext`, transactions) | in Fabric API | available |
| ↳ networking | `fabric-networking-api-v1` 6.4.1 | in Fabric API | available |
| ↳ attachments | `fabric-data-attachment-api-v1` 2.2.35 | in Fabric API | available |
| ↳ model loading | `fabric-model-loading-api-v1` 8.1.1: `CustomUnbakedBlockStateModel`, `BlockStateResolver`, `ModelModifier`, `ExtraModelKey` | in Fabric API | available |
| ↳ renderer | `fabric-renderer-api-v1` 17.0.19 + `fabric-renderer-indigo` 9.1.27 | in Fabric API | available |
| ↳ menus | `fabric-menu-api-v1` 2.0.31 (extended menu types; replaces the screen handler API) | in Fabric API | available |
| ↳ game tests | `fabric-gametest-api-v1` 4.0.36, `fabric-client-gametest-api-v1` 6.0.12 | in Fabric API | available |
| ↳ data generation | `fabric-data-generation-api-v1` 27.4.3 | in Fabric API | available |
| ↳ other modules the plan uses | `lifecycle-events-v1`, `events-interaction-v0`, `entity-events-v1`, `key-mapping-api-v1`, `rendering-v1`, `rendering-fluids-v1`, `loot-api-v3`, `resource-conditions-api-v1`, `resource-loader-v1`, `recipe-api-v1`, `convention-tags-v2`, `api-lookup-api-v1`, `particles-v1`, `object-builder-api-v1` | in Fabric API | available |
| Forge Config API Port | `fuzs.forgeconfigapiport:forgeconfigapiport-fabric:26.3.1` (needs Fabric API ≥ 0.160.6) | `https://raw.githubusercontent.com/Fuzss/modresources/main/maven/`, also Modrinth `forge-config-api-port` | available. Ships `net.neoforged.fml.config.*`, `net.neoforged.neoforge.common.*` (28 classes) and `net.minecraftforge.*` on Fabric, nests night-config 3.8.4. |
| Team Reborn Energy | `teamreborn:energy:5.0.0` | maven.fabricmc.net | available. Declares `minecraft >=26.1-`, Java ≥ 25, `fabric-transfer-api-v1 >=5.1.0`; built against transfer 7.0.0, and every transfer class it references exists in 8.0.27. Not on Modrinth: bundle with Loom `include`. |
| JEI | `mezz.jei:jei-26.3-fabric:31.17.0.109`, `jei-26.3-fabric-api`, `jei-26.3-common-api` | maven.blamejared.com | available (same version as the NeoForge build; nests `mezz_config`) |
| Jade | `maven.modrinth:jade:26.3.5+fabric` | Modrinth maven | available |
| CC: Tweaked | `cc.tweaked:cc-tweaked-26.3-fabric:1.121.0`, `cc-tweaked-26.3-fabric-api`, `cc-tweaked-26.3-core-api` | maven.squiddev.cc | available |
| Curios | `curios-fabric` stopped at 1.16.1 | maven.theillusivec4.top | **missing** (Curios 17 is NeoForge only) |
| Trinkets (emi) / Accessories (wispforest) | latest builds are for 1.21.1 / 1.21.10 | Modrinth, maven.wispforest.io | **missing** |
| Trinkets Updated | `maven.modrinth:trinkets-updated:4.2.1+26.3` (mod id `trinkets_updated`, Fabric + NeoForge, nests `yumi-mc-foundation`) | Modrinth maven | available: the Curios replacement on Fabric |
| AE2 | Fabric stopped at 15.4.12 (1.20.1) | modmaven.dev | **missing**, not a blocker (`enderio-modded-conduits` stays NeoForge only) |
| Mekanism, Refined Storage | NeoForge only | | n/a on Fabric |
| Sodium / Iris (renderer compat testing) | `maven.modrinth:sodium:mc26.3-0.9.3-beta.4-fabric`, `maven.modrinth:iris:1.11.7+26.3-fabric` | Modrinth maven | available |
| Almost Unified, FTB Ultimine, LaserIO | no 26.3 build for any loader | | missing (also stubbed on NeoForge) |
| Compat partner that ships NeoForge classes on Fabric | FCAP (above). Create Fabric (last 1.20.1), Porting Lib and MineColonies have no Fabric 26.3 build. | | FCAP **available**, others missing |
| Large co-load test | `maven.modrinth:create-fly:26.3-6.0.9-2` (unofficial Create port, mod id `create`, all classes in `com.zurrtum.create`) | Modrinth maven | available |

**Blockers: none.** Changes to the plan: Curios integration becomes Trinkets Updated on Fabric (phase 10, +0.5); the
rule 8 launch test uses FCAP as the shim partner plus Create Fly, JEI, Jade and CC: Tweaked.

## 7. Platform services (phase 1, done)

Package `com.enderio.core.platform` (endercore, shared). Implementations: `com.enderio.core.platform.neoforge`
(moves to the endercore NeoForge project in phase 4), listed in `endercore/src/main/resources/META-INF/services`.
`Services` loads each with `ServiceLoader` and fails if there are zero or several; a unit test shows the lookup works
inside the FML module layer. Signatures use only vanilla, Ender IO and shim-allow-listed types.

| Service | Covers | NeoForge implementation |
| --- | --- | --- |
| `Services.PLATFORM` (`PlatformInfo`) | loader name, `isModLoaded`, `modVersion`, physical client, dev environment, game/config dir, `currentServer()` | `ModList`, `FMLEnvironment`, `FMLPaths`, `ServerLifecycleHooks` |
| `Services.EVENTS` (`PlatformEvents`) | common setup, server lifecycle, server/level/player tick (`TickPhase`), player login/logout, commands, tags loaded, server reload listeners | `NeoForge.EVENT_BUS` listeners; common setup through the mod bus |
| `Services.TRANSFER` (`PlatformTransfer`, `Exposed`) | block lookups `findItems/findFluids/findEnergy(level, pos, side)`, cached lookups `cacheItems/cacheFluids/cacheEnergy`, item lookups `findEnergy/findFluids/hasFluidHandler(stack)`, block entity exposure per type, component-backed item energy/fluid exposure (optionally restricted to some fluids, the `StrictFluidHandlerItemStack` behaviour) | `platform.neoforge.transfer.NeoForgeTransferAdapters`/`NeoForgeItemTransfer`, `BlockCapabilityCache`, `RegisterCapabilitiesEvent` |
| `Services.MENUS` (`PlatformMenus`) | menu types with extra data (optionally with feature flags), `openMenu(player, provider, writer)` | `IMenuTypeExtension.create`, `player.openMenu` |
| `Services.ATTACHMENTS` (`PlatformAttachments`, `AttachmentSpec`, `EnderAttachment`) | attachment types (default, `MapCodec` serializer, copy on death, sync codec) and typed `get/getExisting/has/set/remove` on block entities, entities, chunks and levels | `AttachmentType` + `RegisterEvent` for `NeoForgeRegistries.ATTACHMENT_TYPES` |
| `Services.NETWORKING` (`PlatformNetworking`, `PayloadRegistrations`) | payload registration (to client, to server, bidirectional) with handlers taking the shimmed `IPayloadContext` | `RegisterPayloadHandlersEvent` |
| `Services.LOOKUPS` (`PlatformLookups`, `BlockLookup`, `ItemLookup`, `BlockLookupCache`) | Ender IO's own API types ("capabilities"): sided/unsided block lookups and unsided item lookups with `find`, block entity / item registration and cached block lookups; `invalidate(level, pos)` | `BlockCapability`/`ItemCapability` (interned, so `EnderIOCapabilities.*` and lookups with the same id are the same capability), `BlockCapabilityCache`, `Level#invalidateCapabilities` |
| `Services.BLOCK_ENTITIES` (`PlatformBlockEntities`) | what the NeoForge block entity hook defaults did (`requestModelDataUpdate`), for `EnderBlockEntity`'s own hooks | `IBlockEntityExtension#requestModelDataUpdate` |
| `Services.CONFIG` (`PlatformConfig`) | `ModConfigSpec` registration with the FML 12 types (`CLIENT`, `LOCAL`, `SYNCED`, `STARTUP`), optional file name | `ModContainer#registerConfig` |
| `Services.DATA_MAPS` (`PlatformDataMaps`, `DataMapSpec`, `EnderDataMap`) | data maps in NeoForge's file format (`data/<ns>/data_maps/<registry>/<name>.json`): `register(spec)` (codec, optional sync codec, targeted removers), `get(holder)`, `all(registry)` | `DataMapType`/`AdvancedDataMapType` + `RegisterDataMapTypesEvent`; `NeoForgePlatformDataMaps.type(map)` for datagen |
| `Services.GAMEPLAY` (`PlatformGameplay`) | `createFakePlayer(level, profile)`, `isSpecialPlantable(item)`, `finalizeSpawnerSpawn(mob, level, difficulty, reason, spawner, finalize)`, `onFluidPlaceBlock(level, pos, liquidPos, state)`, `isIgnitedByLava(state, level, pos, face)`, `withQueriedStack(lootParams, stack)` | `FakePlayer`, `SpecialPlantable`, `EventHooks.finalizeMobSpawnSpawner`/`finalizeMobSpawn`, `EventHooks.fireFluidPlaceBlockEvent`, `IBlockStateExtension#ignitedByLava`, `NeoForgeLootContextParams.QUERIED_STACK` |
| `Services.INGREDIENTS` (`PlatformIngredients`, `common.recipes.EnderIngredient`/`EnderIngredientType`) | custom item ingredients: `register(type)`, `toVanilla(ingredient)`, `unwrap(ingredient)` | `IngredientType` per type (registered in endercore's `RegisterEvent` listener) + `ICustomIngredient` adapter; JSON `"neoforge:ingredient_type"` unchanged |
| `Services.REGISTRIES` (`PlatformRegistries`) | `createRegistry(key, sync)` for custom static registries | `RegistryBuilder` (the entry point still registers them in `NewRegistryEvent`) |
| `ClientServices.CLIENT` (`PlatformClient`) | client setup, client tick, block entity and entity renderers, key mappings (and categories), menu screens, block state model types, item model types, special model renderers, fluid models, item decorators (`ItemDecorator`); since the client pass (10.2): model data (`EnderModelData`), standalone models, quad copy/create, tooltip components, block tints, player render layers, avatar render state modifiers, particles, picture-in-picture renderers, model layers, skull models, HUD layers (`HudLayer`), level and block outline renderers, mouse scroll, movement input, item tooltips | mod-bus client events (replayed by `NeoForgeClientModBusHooks`) and game-bus listeners; block state models are plain vanilla `BlockStateModel.Unbaked`s, wrapped as `CustomUnbakedBlockStateModel` by `BlockStateModelAdapter` (one per codec; `NeoForgeBlockStateModels.wrap` for datagen); level-aware models implement `LevelAwareBlockStateModel` |

Rules for using them:

- **Register during mod construction** (static initializers or the mod constructor). The NeoForge implementations
  queue registrations (`PendingRegistrations`) and replay them in endercore's mod-bus events. A registration after
  that event throws `IllegalStateException` instead of being lost (tested).
- Sending packets is not a service: `PacketDistributor`/`ClientPacketDistributor` are in the shim.
- Covered since the endercore pass (section 9): Ender IO's own capabilities (`Services.LOOKUPS`; Fabric
  `BlockApiLookup`/`ItemApiLookup`), item fluid handlers with filters (`exposeItemFluids(..., Predicate, ...)`),
  capability caches (`cache*`, `BlockLookup#createCache`) and block entity hooks (`EnderBlockEntity#onLoad`,
  `onChunkUnloaded`, `onDataPacket`, `handleUpdateTag`). Still open: entity capabilities, ~~`getModelData`/
  `requestModelDataUpdate` called directly from enderio~~ (done in 10.2: `EnderModelData`), proxyable capabilities
  (`RegisterCapabilitiesEvent#setProxyable`, NeoForge only, stays in enderio's NeoForge code), and fluids
  (`FluidType`, `BaseFlowingFluid`; phase 3c). Gameplay events (block break, interaction, teleport, spawn, ...) move
  to hook classes per area (phase 3a), not into `PlatformEvents`.
- Fabric notes for the new services: `BlockLookup` maps to `BlockApiLookup.get(id, type, Direction.class/Void.class)`,
  `BlockLookupCache` to `BlockApiCache` (Fabric caches need no invalidation, so `invalidate` and the invalidation
  listener are no-ops / never called), `requestModelDataUpdate` is a no-op, and the `EnderBlockEntity` hooks are
  called from `ServerBlockEntityEvents`/`ClientBlockEntityEvents` (load/unload) and Ender IO mixins (update tag and
  packet).
- Fabric notes for phase 6: menus need an `ExtendedMenuType` whose codec carries the bytes the writer produced;
  client payload handlers register from the client initializer; level attachments only persist on server levels;
  `onPlayerTick` needs an Ender IO mixin (`enderio$` prefix).

## 8. How to migrate a call site (recipe for phase 3)

1. Pick a package nobody else is working on and run
   `./gradlew :enderio:shimReport -PshimReportDepth=0`. The full list of references is in
   `enderio/build/reports/shimReport/report.txt`.
2. Find the service for each unshimmed reference in section 7. If none fits, add a method to the service interface
   and its NeoForge implementation (with a unit test if it has logic) in a separate commit.
3. Replace the call. Keep the behaviour and the point in the load order (mod construction) the same. Don't change
   payload ids, attachment ids, codecs or save formats.
4. Verify: `./gradlew :enderio:compileJava`, the package's game tests, and a lower report count for the package.
   One area per commit, e.g. `refactor(port): Move conduit capabilities to platform services`.

**Example 1: mod presence** (`ModCompatHelper`, `IntegrationWrapper`, `EnderIO`)

```java
// before
import net.neoforged.fml.ModList;
hasJEI = ModList.get().isLoaded("jei");

// after
import com.enderio.core.platform.Services;
hasJEI = Services.PLATFORM.isModLoaded("jei");
```

**Example 2: exposing energy from a block entity** (`SolarPanelBlockEntity`, registered in `EIOBlockEntities`)

```java
// before: NeoForge capability provider, attached by the block entity registration builder
public static final ICapabilityProvider<SolarPanelBlockEntity, Direction, EnergyHandler> ENERGY_STORAGE_PROVIDER =
    (be, side) -> side != Direction.UP ? TransferAdapters.exposeEnergy(be.energyStorage, be.node.getNetwork()) : null;
// EIOBlockEntities: .capability(Capabilities.Energy.BLOCK, SolarPanelBlockEntity.ENERGY_STORAGE_PROVIDER)

// after: Ender IO types only; the platform adapts to NeoForge capabilities or Team Reborn Energy
public static final PlatformTransfer.SidedExposure<SolarPanelBlockEntity, IEnergyStorage> ENERGY_EXPOSURE =
    (be, side) -> side != Direction.UP ? Exposed.of(be.energyStorage, be.node.getNetwork()) : null;
// EIOBlockEntities, right after the holder is created (still during mod construction):
Services.TRANSFER.exposeEnergy(holder, SolarPanelBlockEntity.ENERGY_EXPOSURE);
```

The state object passed to `Exposed.of` must be the same stable owner as before (here the network), see
`TransferAdapters`. Inventories use `Exposed.items(view, inventory)`. Lookups change the same way:
`TransferCapabilities.energy(level, pos, side)` becomes `Services.TRANSFER.findEnergy(level, pos, side)`. A
`BlockCapabilityCache` for a transfer capability becomes `Services.TRANSFER.cacheEnergy(level, pos, side, isValid,
listener)` (call `get()` instead of `getCapability()`; the result is already an Ender IO handler). In block entities
built on `EnderBlockEntity`, `TransferAdapters.wrapItems(getSelfCapability(Capabilities.Item.BLOCK, side))` becomes
`getSelfItems(side)` (likewise `getNeighbouringItems`, `*Fluids`, `*Energy`). In `EIOBlockEntities`,
`.capability(Capabilities.Energy.BLOCK, PROVIDER)` becomes `.exposeEnergy(EXPOSURE)` with an `Exposed`-returning
provider as above.

**Example 2b: Ender IO's own capabilities** (`EnderIOCapabilities`, `EIOCapabilityProviders`)

```java
// before
public static final BlockCapability<SideConfig, Direction> SIDE_CONFIG =
    BlockCapability.createSided(EnderIOAPI.rl("side_config"), SideConfig.class);
builder.capability(EnderIOCapabilities.SIDE_CONFIG, MachineBlockEntity.SIDE_CONFIG_PROVIDER);
SideConfig config = level.getCapability(EnderIOCapabilities.SIDE_CONFIG, pos, side);

// after: same id and type, so on NeoForge it is the same BlockCapability object
public static final BlockLookup<SideConfig, @Nullable Direction> SIDE_CONFIG =
    Services.LOOKUPS.sidedBlock(EnderIOAPI.rl("side_config"), SideConfig.class);
builder.lookup(EnderIOCapabilities.SIDE_CONFIG, MachineBlockEntity.SIDE_CONFIG_PROVIDER);
SideConfig config = EnderIOCapabilities.SIDE_CONFIG.find(level, pos, side);
```

Item capabilities use `Services.LOOKUPS.item(id, type)`, `registerItems(provider, List.of(EIOItems.X, ...))` and
`find(stack, null)`. NeoForge-only code that still needs the capability object (e.g. `setProxyable`) gets it from
`((NeoForgeBlockLookup<?, ?>) lookup).capability()` inside `platform.neoforge`/the NeoForge project.

**Example 3: network payloads** (`CoreNetwork`)

```java
// before
@EventBusSubscriber(modid = EnderCore.MOD_ID)
public class CoreNetwork {
    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1.0");
        registrar.playToClient(EmitParticlePacket.TYPE, EmitParticlePacket.STREAM_CODEC,
            ClientPayloadHandler.getInstance()::handleEmitParticle);
        registrar.playToServer(ClientboundDataSlotChange.TYPE, ClientboundDataSlotChange.STREAM_CODEC,
            ServerPayloadHandler.getInstance()::handleDataSlotChange);
    }
}

// after: called once from the mod constructor
public class CoreNetwork {
    public static void register() {
        Services.NETWORKING.register(PayloadRegistrations.create("1.0")
            .toClient(EmitParticlePacket.TYPE, EmitParticlePacket.STREAM_CODEC,
                ClientPayloadHandler.getInstance()::handleEmitParticle)
            .toServer(ClientboundDataSlotChange.TYPE, ClientboundDataSlotChange.STREAM_CODEC,
                ServerPayloadHandler.getInstance()::handleDataSlotChange));
    }
}
```

Handler methods keep their `(payload, IPayloadContext)` signature. Payload ids and codecs are unchanged, so the
protocol stays compatible.

**Attachments** follow the same pattern: `AttachmentType.builder(...)` in a `DeferredRegister` becomes
`Services.ATTACHMENTS.register(AttachmentSpec.builder(id, default).serialize(sameMapCodec).build())`, and
`be.getData(EIOAttachments.X)` becomes `EIOAttachments.X.get(be)`. Keep the same id and `MapCodec` so saved data
still loads, and coordinate with the saved-data migration work before touching `EIOAttachments`.

## 9. Progress: endercore decoupling (phase 3, endercore part, 2026-11-11)

Result: `:endercore:shimReport` went from **55 references in 21 files to 18 in 9 files**. Every remaining reference
is a deprecated NeoForge bridge that keeps `enderio` compiling unchanged, the decorators that `enderio` still
registers through NeoForge, or the fluid builder API. `endercore/shared-sources-baseline.txt` lists each with its reason.

What moved where:

| Before (shared) | After |
| --- | --- |
| `@Mod` on `EnderCore` | `platform.neoforge.NeoForgeEnderCore` calls `EnderCore.init()` (registers `CoreNetwork`) |
| `CoreNetwork` subscriber | `Services.NETWORKING` (same version and payloads) |
| `RecipeSyncEvents`, `ClientRecipeEvents` | `platform.neoforge.NeoForgeRecipeSyncHooks`, `platform.neoforge.client.NeoForgeClientRecipeHooks` (state stays in `RecipeLookup`) |
| `ServerLifecycleHooks` (`EnderBlockEntity`, `NbtSavedDataType`) | `Services.PLATFORM.currentServer()` |
| `TransferAdapters`, `ItemTransfer` internals, `StrictFluidHandlerItemStack` | `platform.neoforge.transfer.NeoForgeTransferAdapters`, `NeoForgeItemTransfer`, `NeoForgeStrictItemFluidHandler`; `ItemTransfer`/`TransferCapabilities` delegate to `Services.TRANSFER` |
| `ValueIOSerializable` on `EnergyStorage`/`ItemStackHandler` | dropped; `serialize(ValueOutput)`/`deserialize(ValueInput)` unchanged (nothing used the interface type) |
| `BlockCapabilityCache` in `EnderBlockEntity` | `getSelfItems/Fluids/Energy`, `getNeighbouringItems/Fluids/Energy` over `Services.TRANSFER.cache*` |
| NeoForge hook overrides in `EnderBlockEntity` | own `onLoad`, `onChunkUnloaded`, `onDataPacket`, `handleUpdateTag` (no `@Override`; NeoForge default bodies) |
| `BlockEntityTypeDeferredRegister` capability listener on the caller's bus | `Builder.exposeItems/exposeFluids/exposeEnergy/lookup`; all registrations replay in endercore's `RegisterCapabilitiesEvent` listener |
| `MenuDeferredRegister.register(name, IContainerFactory)` | `register(name, PlatformMenus.MenuFactory)` (source compatible: lambdas and method references retarget) |
| `ItemDeferredRegister.register(IEventBus)` override | removed (it only called super) |
| `FluidModelRegistration.register(event, fluids)` | `register(fluids)` through `ClientServices.CLIENT.registerFluidModel` |

Deprecated bridges (remove once `enderio` has migrated, and before phase 4; three of them import
`platform.neoforge`, which `checkSharedLoaderImports` tracks):

- ~~`common.transfer.TransferAdapters`~~: removed with the conduit capability API (section 10, second pass); the
  NeoForge-specific tests use `NeoForgeTransferAdapters`.
- ~~`common.capability.StrictFluidHandlerItemStack`~~, ~~`BlockEntityTypeDeferredRegister.Builder#capability`~~
  (with `NeoForgeCapabilityBridge`) and ~~`EnderBlockEntity#getSelfCapability/getNeighbouringCapability`~~:
  removed in the enderio pass (section 10).
- ~~`FluidModelRegistration.register(RegisterFluidModelsEvent, FluidDeferredRegister)`~~ and ~~`IItemDecorator` on
  `EnergyBarDecorator`/`FluidBarDecorator`~~: removed in section 10.4.

Fluids (phase 3c, done in the second Fabric session): `FluidDeferredRegister` takes Ender IO's
`common.fluid.FluidProperties` (NeoForge's `FluidType.Properties` names and defaults, plus the `BaseFlowingFluid` flow
values), so `fluidProperties(p -> p.density(1500))` compiles unchanged. Fluids come from `Services.FLUIDS`
(`PlatformFluids`): NeoForge creates the same `FluidType` (own `DeferredRegister` per namespace) and
`BaseFlowingFluid` source/flowing fluids as before (`FluidPropertiesTests` checks the mapping). Extra behaviour goes
through `Builder#behaviour(FluidBehaviour)` (random tick, animate tick) instead of subclassing. New:
`FluidDeferredRegister#registers()` (platform registers first), `FluidDeferredHolders#definition()`/`descriptionId()`.
~~`Builder#customFluid(BaseFlowingFluid...)`~~, ~~`register(IEventBus)`~~ and ~~`FluidDeferredHolders#type()`~~ were
removed in section 10.3 (with `PlatformFluids.Registrar#nativeFluidProperties/nativeFluidType`); the
`RegisterFluidModelsEvent` overload of `FluidModelRegistration` in section 10.4.

Behaviour notes for NeoForge:

- Capability providers added with `BlockEntityTypeDeferredRegister.Builder#capability` now register in endercore's
  `RegisterCapabilitiesEvent` listener instead of one on `enderio`'s mod bus. Endercore's listener runs first (same
  priority, dependency order). Only the order of providers for the same block entity type and capability could
  differ, and `enderio` registers none twice. Holders of a deferred register that was never registered are skipped,
  as before.
- `RegisterFluidModelsEvent` and `RegisterItemDecorationsEvent` replays are new; nothing in `enderio` uses them yet.

Guard: `./gradlew :endercore:checkSharedSources` runs `checkSharedNeoForgeReferences` (shim allow-list) and
`checkSharedLoaderImports` (no `com.enderio.core.platform.neoforge` imports in shared code), both against the
baseline. New references fail; fixed ones are reported as stale baseline entries. Part of `:endercore:check` since
section 10.4 (baseline empty).

Next steps for `enderio` (phase 3b), in order of payoff: `EIOBlockEntities` to `expose*`/`lookup`;
`EnderIOCapabilities` to `Services.LOOKUPS` (same ids, so it can be done one capability at a time);
`TransferAdapters.wrap*(level.getCapability(...))` to `Services.TRANSFER.find*`; `BlockCapabilityCache` users
(`CapacitorBankBlockEntity`, `SolarPanelBlockEntity`, `ConduitBundleBlockEntity`) to `cache*`/`createCache`; item
capability registrations in `EIOCapabilityProviders` to `exposeItemEnergy`/`exposeItemFluids`/`ItemLookup`. Then
delete the deprecated bridges above and their baseline entries.

## 10. Progress: enderio decoupling, server side (phase 3, 2026-11-11)

Result: `:enderio:shimReport` went from **426 references in 175 files** (419/171 when the plan was written) to
**173 in 89 files**. Non-client code went from about **343 references in 147 files to 90 in 61**; the 83 client
references were not touched (client rewrite in progress). endercore: **18 in 9 files to 13 in 6**. All 78 game tests,
775 enderio and 54 endercore unit tests pass.

NeoForge-only code of enderio lives in `com.enderio.enderio.platform.neoforge` (excluded from `shimReport` like
endercore's `platform.neoforge`; moves to the NeoForge project in phase 4). Shared code must not import it.

| Area | Before (shared) | After |
| --- | --- | --- |
| Entry point | `@Mod` on `EnderIO`, `IEventBus` in every `init` class | `platform.neoforge.NeoForgeEnderIO` calls `EnderIO.init(registrar)`; `EIO*.register(Consumer<DeferredRegister<?>>)` (same order); `FluidDeferredRegister#registers()` added. `NewRegistryEvent`, datapack registries, pack finders and inventory sorter IMC stay in the NeoForge entry point |
| Config | `ModContainer#registerConfig` | `Services.CONFIG` (same types and file names) |
| Own capabilities | `BlockCapability`/`ItemCapability` in `EnderIOCapabilities`, `stack.getCapability(...)` | `Services.LOOKUPS` lookups with the same ids (same NeoForge capabilities), `X.find(stack, null)`, `find(level, pos, side)` |
| Item energy/fluids | `RegisterCapabilitiesEvent` + `ItemAccessEnergyHandler`/`StrictFluidHandlerItemStack` | `Services.TRANSFER.exposeItemEnergy/exposeItemFluids` from `EIOCapabilityProviders.register()` (construction) |
| Block entity exposure | `Builder#capability(Capabilities.X.BLOCK, ICapabilityProvider)` | `Builder#exposeItems/exposeFluids/exposeEnergy/lookup` with `SidedExposure`/`BlockLookup.Provider` |
| Lookups and caches | `level.getCapability` + `TransferAdapters.wrap*`, `BlockCapabilityCache`, `getSelfCapability` | `Services.TRANSFER.find*/cacheEnergy`, `getSelfItems/getNeighbouringItems/...`; `PlatformTransfer#unwrapEnergy` (new) for "is this one of ours" |
| Lifecycle/tick events | `@EventBusSubscriber` | `Services.EVENTS` from `init.EIOEvents` (login, common setup, player/level tick, server started, reload listeners) |
| Gameplay events | `@SubscribeEvent` with NeoForge event parameters | shared hook methods with vanilla parameters (e.g. `CapacitorBankBlock.rightClickBlock(player, level, hit)` returns "cancel", `AversionObeliskManager.onFinalizeSpawn(...)`); `NeoForgeEnderIOEvents` / physical-client-only `NeoForgeEnderIOClientEvents` adapt the events with the same priorities and cancellation |
| Datapack sync, teleport event | `NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent)`, `NeoForge.EVENT_BUS.post(new EntityTeleportEvent(...))` | `PlatformEvents#onDatapackSync`, `PlatformEvents#fireEntityTeleport` (new) |
| Networking | `RegisterPayloadHandlersEvent` | `Services.NETWORKING` (`EIONetwork.register()`, same version "3" and ids) |
| Attachments | `DeferredRegister<AttachmentType>`, `be.getData(T)` | `Services.ATTACHMENTS` (same ids, codecs, order), `EIOAttachments.X.get(be)`; `FireCraftingManager.ATTACHMENT_TYPE` became `EIOAttachments.FIRE_CRAFTING_MANAGER` |
| Menus | `player.openMenu(provider, pos/writer)` | `Services.MENUS.openMenu(player, provider, writer)` |
| Data maps | `@EventBusSubscriber` `EIODataMaps` | registered in `NeoForgeEnderIOEvents` (types stay NeoForge, see below) |
| Misc | `ModList`, `FMLEnvironment.isProduction`, `ServerLifecycleHooks`, `FluidType.BUCKET_VOLUME` | `Services.PLATFORM`, `EnderFluidUtil.BUCKET_VOLUME` (new constant) |

Service methods added (the Fabric implementations must add them): `PlatformTransfer#unwrapEnergy(IEnergyStorage)`
(Fabric: return the Ender IO storage behind a Team Reborn Energy storage that Ender IO exposed),
`PlatformEvents#onDatapackSync(DatapackSync)` (Fabric: `ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS`, once per
player) and `PlatformEvents#fireEntityTeleport(Entity, ServerLevel, Vec3)` (Fabric: Ender IO's own teleport callback
list, which the inhibitor obelisk hook also needs; return the target unchanged when nothing cancels).
**Done** in `endercore-fabric` (merge into `26.3`, 2026-11-12): `FabricTransferAdapters.unwrapEnergyStorage`,
`SYNC_DATA_PACK_CONTENTS`, and `FabricPlatformEvents.ENTITY_TELEPORT` (a Fabric `Event`; callbacks get the previous
callback's target and cancel with null).

Behaviour notes for NeoForge:

- Item capability providers, block entity exposures and lookups now register in endercore's
  `RegisterCapabilitiesEvent` listener (as in section 9), conduit bundle capabilities, spawn eggs and proxyable
  capabilities (`HIGHEST`) in `NeoForgeCapabilities`. No capability is registered twice for the same type.
- `RecipeLookup.syncToClients` runs in common setup's main-thread work queue instead of on the parallel
  `FMLCommonSetupEvent` thread.
- `SetConduitConnectionConfigPacket` now also has its client handler (same `ConduitCommonPayloadHandler`). With the
  26.x single-handler `playBidirectional` only the server side was registered, so the server-to-client config sync
  in `ConduitMenu#broadcastChanges` had no handler. This is a deliberate fix, not a refactor.
- Payload handlers and attachment types are registered during mod construction (queued, replayed in the same events).
- Gameplay hooks keep NeoForge's semantics: `ConduitBundleBlock.handleCancelledBlockBreak` still only runs for a
  cancelled `BreakBlockEvent` reaching a `LOWEST` listener that does not receive cancelled events (so effectively
  never, as before).

The first pass left 90 non-client references; the second pass (10.1) handled the conduit capability API, data
maps, loot modifiers, farm task registration and most extension hooks, and lists what remains.

Not touched: all `client` packages (except three mechanical `EnderIOCapabilities.X.find(...)` call-site updates in
`TooltipHandler` and `ConduitScreen` that the capability change required), `compat/laserio` (not compiled; updated to
the new API without a compile check).

### 10.1 Second pass (2026-11-12): conduit capabilities, data maps, loot, API events, extension hooks

Result: `:enderio:shimReport` **170 references in 88 files to 121 in 52**; non-client **87 in 60 to 38 in 24**;
endercore **13 in 6 to 9 in 5** (`TransferAdapters` is gone). All 78 game tests, 776 enderio and 54 endercore unit
tests pass. (The first-pass figures above were 173/90; three references had already gone before this pass started.)

| Area | Before (shared) | After |
| --- | --- | --- |
| Conduit API | `ConduitType.Builder#exposeCapability(BlockCapability)`, `Conduit#proxyCapability(..., BlockCapability, C)` (plus a deprecated node-only overload), `ConduitCapabilityAccessor`/`ConduitNode#getCapability/getSidedCapability(BlockCapability, ...)`, `ConduitBlockConnection#getCapability/getSidedCapability` | the same methods over `BlockLookup`; new typed `getItems/getFluids/getEnergy(side)` (accessor, node, `ConduitBlockConnection#getItems()` ...), always queried from the side facing the conduit; `ConduitType.Builder#exposeEnergy()` + `Conduit#proxyEnergy(level, reader, node, side)` returning `Exposed<IEnergyStorage>`; the deprecated node-only `proxyCapability` overload is removed |
| Conduit bundle | `BlockCapabilityCache` per neighbour/capability/context, `createCapabilityProvider(BlockCapability)` registered for every exposed capability | `BlockLookup#createCache` and `Services.TRANSFER.cacheItems/cacheFluids/cacheEnergy` (same listener and validity); `createLookupProvider(lookup)` (registered from `NeoForgeCapabilities` once the conduit type registry is populated) and `ENERGY_EXPOSURE` registered with `EIOBlockEntities.CONDUIT`'s `exposeEnergy` |
| Item/fluid/energy conduits | `TransferAdapters.wrap*(x.getSidedCapability(Capabilities.*.BLOCK))`, `TransferAdapters.exposeEnergy` | `x.getItems()/getFluids()/getEnergy()`, `Exposed.of(storage, StateSnapshotter.STATELESS)` |
| `level.invalidateCapabilities` (bundle, energy conduit, machines, capacitor bank) | NeoForge `Level` method | `Services.LOOKUPS.invalidate(level, pos)` |
| AE2 module | `AECapabilities.IN_WORLD_GRID_NODE_HOST`, facade capability via `RegisterCapabilitiesEvent` + `NeoForgeItemLookup` cast | `AE2ConduitsModule.IN_WORLD_GRID_NODE_HOST = Services.LOOKUPS.block(sameId, IInWorldGridNodeHost.class)` (the same interned capability); facade via `CONDUIT_FACADE_PROVIDER.registerItems` (item resolved at registration). Mekanism/RS modules (not compiled) updated the same way |
| `TransferAdapters` | deprecated facade in `endercore` shared code | deleted; NeoForge-specific tests (`TransferBridgeTests`, `EnderGameTestHelper`, `MachineTransferAdapterTests`) use `NeoForgeTransferAdapters` |
| Data maps | `DataMapType`/`AdvancedDataMapType` in `GrindingBallData`, `VatReagent`, `RangeExtender`; registered in `NeoForgeEnderIOEvents` | `Services.DATA_MAPS.register(DataMapSpec...)` (same ids, codecs, sync, removers), `MAP.get(holder)`/`MAP.all(registry)`; `EIODataMaps.register()` loads them during construction |
| Loot modifiers | `BrokenSpawnerLootModifier` (`LootModifier`), serializer `DeferredRegister` in `EIOLootModifiers`, chest targets only in datagen | shared hook `BrokenSpawnerLoot.addDrops(loot, context)`; `platform.neoforge.NeoForgeBrokenSpawnerLootModifier` + `NeoForgeLootModifiers` (same `enderio:broken_spawner` id); chest injections in shared `init.EIOChestLoot` (datagen reads them) |
| Farm tasks | `RegisterFarmTasksEvent extends Event implements IModBusEvent`, `ModLoader.postEvent`, `@EventBusSubscriber EIOFarmTasks` | plain event + `RegisterFarmTasksEvent.LISTENERS` (`api.event.ApiEventListeners`, construction order), `EIOFarmTasks.register()` from `EnderIO.init` |
| Deprecated `api.integration` | `Integration#addEventListener(IEventBus, IEventBus)`, `IntegrationWrapper(…, IEventBus)`, `IntegrationMethods#createData(GatherDataEvent)` | `platform.neoforge.NeoForgeIntegration`/`NeoForgeIntegrations.wrapper(…, modEventBus)`; shared `IntegrationManager.wrapper(modid, supplier)`; `IntegrationMethods` (unused) removed |
| Fake players, plantables | `new FakePlayer(...)`, `instanceof SpecialPlantable`, `FarmingMachine#getPlayer(): FakePlayer` | `Services.GAMEPLAY.createFakePlayer/isSpecialPlantable`; `getPlayer(): ServerPlayer` |
| Powered spawner | `implements IOwnedSpawner`, `EventHooks.finalizeMobSpawnSpawner/finalizeMobSpawn` | `Services.GAMEPLAY.finalizeSpawnerSpawn(...)` (the NeoForge implementation passes `() -> Either.left(spawner)` as owner) |
| Registries | `RegistryBuilder` in `EnderIORegistries` | `Services.REGISTRIES.createRegistry(key, true)` |
| `EIOSoundTypes.EMPTY` | `DeferredSoundType` | vanilla `SoundType` (the sounds are constants) |
| `PaintedBlock` | `extends IBlockExtension` with `getFriction/getSoundType/shouldDisplayFluidOverlay/supportsExternalFaceHiding` | plain interface; the overrides are in `platform.neoforge.mixin.PaintedBlockExtensionMixin` (`enderio.neoforge.mixins.json`, declared in `neoforge.mods.toml`), applied to all 12 painted block classes; `PaintedBlockExtensionMixinTests` checks every registered `PaintedBlock` has them |
| `FluidStackTemplate` | unshimmed | on the shim allow-list (value type) |

Service methods added in this pass (Fabric implementations done in `endercore-fabric`, see section 11):

- `PlatformDataMaps#register(DataMapSpec)` returning `EnderDataMap` (`get(Holder)`, `all(Registry)`). Fabric: an Ender IO
  reload listener reading `data/<ns>/data_maps/<registry path>/<name>.json` in NeoForge's format (`replace`,
  `values` with ids and `#tags`, `remove` as a list or, for `DataMapSpec#removable`, an object of removers; later
  packs override earlier ones) plus an Ender IO payload syncing maps with a network codec on login and reload.
  Nothing in these files uses a `neoforge:` id, so Fabric reads exactly the generated files.
- `PlatformGameplay#createFakePlayer(ServerLevel, GameProfile)` (Fabric `FakePlayer.get`, which caches per profile),
  `#isSpecialPlantable(Item)` (Fabric: false), `#finalizeSpawnerSpawn(Mob, ServerLevel, DifficultyInstance,
  EntitySpawnReason, BlockEntity, boolean)` (Fabric: no event, `mob.finalizeSpawn(level, difficulty, reason, null)`
  when the flag is set, return true).
- `PlatformRegistries#createRegistry(ResourceKey, boolean sync)` (Fabric `FabricRegistryBuilder.create(key)`,
  `RegistryAttribute.SYNCED` when `sync`, `buildAndRegister()`).

Loader glue the Fabric side must add (no service; belongs to the future `enderio-fabric` project, its entry point
and mixins, see section 11 "Next steps"):

- Conduit bundle exposure: for every `ConduitType#exposedCapabilities()` lookup, `lookup.registerBlockEntity(
  EIOBlockEntities.CONDUIT, ConduitBundleBlockEntity.createLookupProvider(lookup))` once the conduit type registry is
  frozen (Fabric lookups accept registrations at any time). Energy is already registered through
  `Services.TRANSFER.exposeEnergy` in `EIOBlockEntities`.
- Loot: `LootTableEvents.MODIFY` adding a pool with a nested `EIOChestLoot.Injection#table()` entry to each target
  of `EIOChestLoot.ALL`, and `LootTableEvents.MODIFY_DROPS` (or a loot function) calling `BrokenSpawnerLoot.addDrops`
  for `minecraft:blocks/spawner`. The NeoForge `loot_modifiers` JSON (`neoforge:add_table`, `neoforge:loot_table_id`)
  is NeoForge-only and not read on Fabric (isolation rule 3).
- Painted blocks: Ender IO mixins for position-aware friction and sound (entity movement, step/place sounds) that use
  `PaintedBlock#getPaintState`; fluid overlay and face culling belong to the client rewrite.
- Deprecated integrations: none (`NeoForgeIntegrations` is NeoForge only).

Behaviour notes for NeoForge:

- Conduit energy is exposed through endercore's `RegisterCapabilitiesEvent` listener (registered unconditionally for
  the bundle) instead of enderio's; providers for lookups exposed by conduit types still register in
  `NeoForgeCapabilities`. Results are the same: the bundle asks each conduit in turn.
- The typed conduit accessors keep one cache per side (the old code kept one per side and context, and every caller
  used the opposite side as context), so the caches and invalidation are equivalent.
- Data map types are built when their holder class loads (mod construction, `EIODataMaps`) and registered in
  endercore's `RegisterDataMapTypesEvent` listener instead of enderio's.
- `FarmTaskManager` posts `RegisterFarmTasksEvent` to listeners in construction order instead of on the mod buses.
  Addons that subscribed with `@SubscribeEvent` must use `RegisterFarmTasksEvent.LISTENERS.addListener` (addon API
  change; the event no longer extends `Event`).
- The powered spawner no longer implements `IOwnedSpawner`; the `FinalizeSpawnEvent`s carry the same owner.
- The loot modifier serializer register is registered after `EnderIO.init` instead of inside it (other registry).

Remaining non-client references (38 in 24 files), by area, with the planned approach (**all but model data and the
client API events are done in 10.3; those two in the client pass, 10.2**):

- **Custom ingredients** (`ICustomIngredient`/`IngredientType`: `ConduitIngredient`, three soul binding ingredients,
  `EIOIngredientTypes`; 11): platform ingredient registration (phase 3c, with the fluid ingredient work).
- ~~**Client-consumed API events**~~ (6) and ~~**`ModelData`/`ModelProperty`**~~ (14): done in the client pass
  (10.2).
- **`MutableDataComponentHolder`** (soul binding API; 3): not a value type (NeoForge injects it into `ItemStack`), so
  not an allow-list entry. Replace with an Ender IO component accessor interface over `ItemStack`/`DataComponentGetter`.
- **Fluids** (`FireWaterFluid`; 2): `FluidProperties` + platform fluid factory (fluids work in progress elsewhere).
- **Single hooks** (1 each): `IEntityWithComplexSpawn` (`PaintedSandEntity`; Fabric: custom spawn payload or tracked
  data for the paint), `NeoForgeLootContextParams.QUERIED_STACK` (`FuelHelper`; a `PlatformGameplay` method returning
  the optional parameter, null on Fabric), `ICondition` (`ShapedEntityStorageRecipeBuilder`, a datagen-only builder in
  main: move to datagen), `FluidUtil` (`compat/laserio`, not compiled).
- Not counted by the report but NeoForge-only: extension *method calls* without imports, e.g.
  `BlockState#getSoundType(level, pos, entity)` in `PaintUtils`, `Holder#getData` (now only in
  `NeoForgePlatformDataMaps`). A Fabric compile of the shared sources will list the rest.

Not touched: `client` packages, except mechanical call-site updates the API changes required (`TooltipHandler`:
`GrindingBallData.DATA_MAP_TYPE.get(...)`), and `compat/jei` (`SagMillCategory`, `VATCategory`: data map lookups).

### 10.2 Client pass (2026-11-12): client registrations, client hooks, model data, block state models

Result: `:enderio:shimReport` **123 references in 52 files to 25 in 19**; client code (`client` packages, plus the
client-consumed API events and the model data in block entities) **85 to 6** (the 6 left are
`IClientFluidTypeExtensions`, fluids work); non-client **38 in 24 to 19 in 13**. endercore's shared code gained no
NeoForge references (`checkSharedSources` passes; 6 in 5 files after the Fabric fluids merge). All 81 game tests, 778
enderio and 73 endercore unit tests pass; `build` (all source sets incl. datagen and `endercore-fabric`) passes.
**No client was launched** (machine needed elsewhere): the screenshot run
(`./gradlew :enderio:runClientScreenshotTests`, 41 scenarios) and `runClientData` (should still write 0 files) are
pending, see the risk list below.

| Area | Before (shared) | After |
| --- | --- | --- |
| Client entry point | `@Mod(dist = CLIENT)` + `@EventBusSubscriber` on `EnderIOClient` | shared `EnderIOClient.init()`, called by `platform.neoforge.client.NeoForgeEnderIOClient.init` from `NeoForgeEnderIO` on the physical client, right after `EnderIO.init` (no second `@Mod` class, so construction order is fixed) |
| Registrations | mod-bus events in `EnderIOClient` | `ClientServices.CLIENT` (screens, BERs, entity renderers, block tints, standalone models, item decorators, player render layer, avatar render state modifier, particle provider and group, block state/item/special model types, fluid models, model layer, skull model, HUD layer, tooltip components, key mappings and category) |
| Client event subscribers | `@EventBusSubscriber` in `KeymapHandler`, `TooltipHandler`, `TravelTargetRendering`, `TravelParticleHandler`, `TravelClientEventHandler`, `ConduitHighlightEvent`, `ConduitProbeScrollListener`, `ConduitAdditionalModels`, `ClientFacadeVisibility` | a static `register()` each, called from `EnderIOClient.init()`, using `ClientServices.CLIENT` (client tick, item tooltip, level renderer, block outline renderer, mouse scroll, movement input, standalone models) or `Services.EVENTS.onPlayerTick` |
| Travel right clicks | `PlayerInteractEvent.RightClick*` subscribers | shared hooks `TravelClientEventHandler.emptyClick/blockOrItemClick`, called from `platform.neoforge.client.NeoForgeEnderIOClientEvents` (moved from `platform.neoforge`; still physical client only, so they also run for the integrated server's events, as before) |
| Conduit bundle client extension | `ConduitBundleExtension implements IClientBlockExtensions` | shared `ConduitBundleClientEffects` (hit/destroy particles, break sound); the `IClientBlockExtensions` adapter is in `NeoForgeEnderIOClient` |
| Client API events | `RegisterConduitScreenTypesEvent`, `RegisterConduitModelModifiersEvent`, `RegisterTravelRenderersEvent` extend `Event implements IModBusEvent`, `ModLoader.postEvent` | plain classes with `LISTENERS` (`ApiEventListeners`, as `RegisterFarmTasksEvent`), posted at the same points (client setup, model loading) |
| Model data | `ModelData`/`ModelProperty` in block entities (`getModelData()` overrides), `level.getModelData(pos)` in models | `EnderModelData`/`EnderModelProperty` (endercore `platform`), block entities implement `EnderModelDataProvider#getEnderModelData`; `platform.neoforge.mixin.ModelDataBlockEntityMixin` adds `getModelData()` to the five provider base classes and wraps the data in one NeoForge property (`NeoForgeModelData`); models call `ClientServices.CLIENT.getModelData(level, pos)`; `requestModelDataUpdate()` calls go through `Services.BLOCK_ENTITIES` |
| Block state models | `DynamicBlockStateModel`, `CustomUnbakedBlockStateModel` (`PaintedBlockModel`, `IOOverlayBlockStateModel`, `ConduitBundleModel`) | `LevelAwareBlockStateModel` (endercore; same methods and defaults as `DynamicBlockStateModel`, so on NeoForge they override the extension methods directly) and plain `BlockStateModel.Unbaked` registered with `registerBlockStateModelType`; datagen wraps them with `NeoForgeBlockStateModels.wrap(codec, model)` (one adapter per codec, so the `"type"` id is found and the JSON is unchanged) |
| Quads | `new BakedQuad(..., bakedNormals, bakedColors)`, `QuadTransforms`, `BakedColors`, `BakedNormals` in `Quads` | `ClientServices.CLIENT.copyQuad/transformQuad/colorQuad/createQuad` (the NeoForge implementation has the old code) |
| Standalone models | `StandaloneModelKey`, `ModelEvent.RegisterStandalone`, `SimpleUnbakedStandaloneModel` | `StandaloneModel<T>` handles (`standaloneBlockModelPart`/`standaloneQuadCollection`) registered from `onRegisterStandaloneModels` callbacks (every reload, as before) |
| HUD layer, decorators | `GuiLayer`, `IItemDecorator` | `HudLayer` (`registerHudLayer(HudLayer.Vanilla.CROSSHAIR, ...)`), `ItemDecorator` |

New `PlatformClient` methods (all implemented on Fabric since the Fabric client pass; section 11.1 lists the
actual implementations. At first `FabricPlatformClient` had stubs that throw
`UnsupportedOperationException`, to be implemented in phase 9 — suggested Fabric API in brackets):

- `registerKeyMapping(Supplier<KeyMapping>)` (default method: creates it right away; NeoForge defers it to
  `RegisterKeyMappingsEvent`), `registerKeyMappingCategory(KeyMapping.Category)` [categories are registered with the
  first key mapping or `KeyMapping.Category.register`].
- `getModelData(BlockAndTintGetter, BlockPos)` → `EnderModelData` [`level.getBlockEntityRenderData(pos)`; block
  entities implementing `EnderModelDataProvider` need `RenderDataBlockEntity#getRenderData` via an Ender IO mixin or
  injected interface].
- `standaloneBlockModelPart(Identifier)`, `standaloneQuadCollection(Identifier)`, `onRegisterStandaloneModels(Consumer<
  StandaloneModel.Registrar>)` [`ModelLoadingPlugin` extra models: `ExtraModelKey` + `SimpleUnbakedExtraModel`;
  callbacks run in the plugin's `onInitializeModelLoader`, every reload].
- `copyQuad`, `transformQuad`, `colorQuad`, `createQuad` [vanilla 10-argument `BakedQuad` constructor; transform the
  positions with the matrix; `colorQuad` has no per-vertex colour on Fabric: no-op or tint through the material].
- `registerTooltipComponent(Class, Function)` [`TooltipComponentCallback`].
- `registerBlockTintSources(List<BlockTintSource>, Collection<Supplier<Block>>)` [`BlockColorRegistry`/the 26.x Fabric
  tint source registry].
- `registerPlayerRenderLayer(Function<AvatarRenderer<AbstractClientPlayer>, RenderLayer<AvatarRenderState,
  PlayerModel>>)` [`LivingEntityRenderLayerRegistrationCallback` for player renderers].
- `registerAvatarRenderStateModifier(BiConsumer<Avatar, AvatarRenderState>)` [Ender IO mixin into
  `AvatarRenderer#extractRenderState`, `enderio$` prefix].
- `registerParticleProvider(Supplier<ParticleType<T>>, Function<SpriteSet, ParticleProvider<T>>)`
  [`ParticleProviderRegistry.register(type, factory::apply)`]; `registerParticleGroup(ParticleRenderType,
  Function<ParticleEngine, ParticleGroup<?>>)` [Fabric particle group API or mixin].
- `registerPictureInPictureRenderer(Class, Supplier)` [`PictureInPictureRendererRegistry`].
- `registerModelLayer(ModelLayerLocation, Supplier<LayerDefinition>)` [`ModelLayerRegistry`/`EntityModelLayerRegistry`];
  `registerSkullModel(SkullBlock.Type, ModelLayerLocation, Function<ModelPart, SkullModelBase>, Identifier)` [mixin into
  `SkullBlockRenderer` model/texture maps].
- `registerHudLayer(HudLayer.Vanilla, Identifier, HudLayer)` [`HudElementRegistry.attachElementAfter(
  VanillaHudElements.CROSSHAIR, id, layer::render)`].
- `registerLevelRenderer(Identifier, LevelRenderExtractor<T>, LevelRenderSubmitter<T>)` [level render events: extract
  after the level render state, submit with the custom geometry; keep the data in a field per frame].
- `registerBlockOutlineRenderer(BlockOutlineExtractor)` [block outline event, return false to cancel vanilla].
- `onMouseScroll(MouseScrollHandler)` [mixin into `MouseHandler#onScroll` before the hotbar scroll, cancel on true];
  `onMovementInputUpdate(BiConsumer<Player, ClientInput>)` [mixin at the end of `LocalPlayer#aiStep` input update];
  `onItemTooltip(ItemTooltipCallback)` [`ItemTooltipCallback`, player from `Minecraft.getInstance().player`].

Loader glue the Fabric side must add (no service): the conduit bundle hit/destroy particles and break sound
(`ConduitBundleClientEffects`; Fabric: mixins into `ParticleEngine#crack/destroy` and the break sound, or a
client block-break callback), the travel right-click hooks (`UseItemCallback`/`UseBlockCallback`/an empty-click
mixin calling `TravelClientEventHandler`), and `LevelAwareBlockStateModel` → `FabricBlockStateModel#emitQuads`
(collect the parts with the level and emit them).

Behaviour notes for NeoForge:

- Client registrations replay from endercore's mod-bus listeners (as in section 9) instead of enderio's; client hooks
  are added to the game bus at mod construction instead of by `@EventBusSubscriber` (same events, priorities and
  cancellation; order relative to other mods' listeners at the same priority may differ).
- `TravelTargetRendering.init()` and `ConduitScreenTypes.init()` run in the client setup work queue (main thread)
  instead of on the parallel `FMLClientSetupEvent` thread.
- Key mappings are still created in `RegisterKeyMappingsEvent` (lazily).
- Fluid models register through `FluidModelRegistration.register(fluids)` (service) instead of the deprecated event
  overload; the render info is read at construction instead of in the event.
- Model data: the NeoForge `ModelData` of Ender IO block entities now holds one property (`NeoForgeModelData.PROPERTY`)
  with the `EnderModelData`; empty data is still `ModelData.EMPTY`. Other mods that read Ender IO's old
  `ModelProperty` constants (none known) would have to unwrap it.
- The level renderer always sets its render data (null when there is nothing to draw); the level render state is
  reset every frame, so this is the same as not setting it.
- Addon API change: the three client registration events no longer extend `Event`; use `LISTENERS.addListener` during
  construction on the physical client.

Rendering-risk areas for the pending screenshot run (all are refactors meant to be identical): painted blocks and
painted slabs (model data path, `LevelAwareBlockStateModel`, quads), conduit bundles with and without facades and
hidden facades (model data, quad transforms and colours, standalone conduit part models), machine IO overlays
(`IOOverlayBlockStateModel`), travel anchor targets and backdrop (level renderer, standalone model), conduit
outline (block outline renderer), glider on players (render layer, render state modifier, glider standalone models),
glass item icons (decorator adapter), the range particle, the ender skull, block scene PiP renders (Enderface/
IO config overlay), the anchor HUD, and the datagen output (`runClientData` must still write 0 files, which confirms
`NeoForgeBlockStateModels.wrap` keeps the blockstate JSON).

Remaining client decoupling: ~~`IClientFluidTypeExtensions` (6, fluids work)~~ (unused imports, removed in 10.4), and
NeoForge extension *method calls*
that the report does not count, e.g. `BlockStateModel#collectParts(level, ...)`/`particleMaterial(level, ...)` on
vanilla models (`IOOverlayBlockStateModel`, `ConduitBundleModel`), `BlockState#getSoundType(level, pos, entity)`
(`ConduitBundleClientEffects`, `PaintUtils`), `onDataPacket` overrides in painted block entities, and the excluded
endercore client files (section 11). A Fabric compile of enderio's shared sources will list them; each needs a
`PlatformClient` method or a vanilla equivalent.

### 10.3 Third pass (2026-11-12): ingredients, fluids, single hooks, shared sources guard

Result: `:enderio:shimReport` non-client references **39 in 24 files to 19 in 11**; everything left is model data
(13) and the three client-consumed API events (6), both owned by the client rewrite. endercore **6 in 5 files to 3 in
3** (only client bridges `EnderIOClient` still uses). Whole enderio report: 123 references in 52 files to 104 in 39.

| Area | Before (shared) | After |
| --- | --- | --- |
| Custom ingredients | `ConduitIngredient`, `Any`/`Empty`/`FilledSoulStorageIngredient` implement `ICustomIngredient`; `IngredientType`s in a `DeferredRegister` (`EIOIngredientTypes`) | implement endercore's `common.recipes.EnderIngredient`; `TYPE` is an `EnderIngredientType` (same id, codec, stream codec) registered with `Services.INGREDIENTS.register(...)` from `EIOIngredientTypes.register()` (construction); `toVanilla()` unchanged for callers |
| Fire water | `FireWaterFluid extends BaseFlowingFluid` via `Builder#customFluid` | `FireWaterBehaviour` (`FluidBehaviour`) via `Builder#behaviour`; fire spreading uses `Services.GAMEPLAY.onFluidPlaceBlock`/`isIgnitedByLava` |
| Fluid datagen | `EIOLanguageProvider.add(holders.type().get(), ...)` | `add(holders.descriptionId(), ...)` (same `fluid_type.enderio.*` keys) |
| Soul API | `ComponentSoulBindable`, `ReadOnlyComponentSoulBindable`, `SingleComponentSoulHandler` over `MutableDataComponentHolder` | over Ender IO's `api.MutableComponentAccess` (`of(ItemStack)`); new `(ItemStack, type)` constructors keep callers unchanged. Addon API change: the `parent` field type |
| Painted sand | `PaintedSandEntity implements IEntityWithComplexSpawn` (paint id in the spawn packet) | synched `String` entity data `DATA_PAINT` (sent with the spawn packet), set by `setPaint`, the new `setBlockData` (used by `PaintedSandBlock`) and on load; clients copy it into `blockData` as before |
| Fuel | `NeoForgeLootContextParams.QUERIED_STACK` in `FuelHelper` | `Services.GAMEPLAY.withQueriedStack(params, stack)` |
| Recipe builder | `foundation.soul.ShapedEntityStorageRecipeBuilder` (main, `ICondition`) | `datagen.common.recipes.ShapedEntityStorageRecipeBuilder` |
| LaserIO (not compiled) | `FluidUtil.getFluidHandler` | `Services.TRANSFER.findFluids(stack)` (read only). Still excluded: no LaserIO for 26.3. Note: its compare-components flag looks inverted (pre-existing) |

Removed from endercore (unused now): `FluidDeferredRegister#register(IEventBus)`, `Builder#customFluid`,
`FluidDeferredHolders#type()`, `PlatformFluids.Registrar#nativeFluidProperties/nativeFluidType`, their three baseline
entries, the Fabric compile stubs `IEventBus`, `BaseFlowingFluid`, `FluidType` (and `ShimAllowList.FABRIC_COMPILE_STUBS`
entries), the shim `DeferredRegister#register(IEventBus)`. Kept (client): `FluidModelRegistration`'s
`RegisterFluidModelsEvent` overload and `IItemDecorator` on the bar decorators, with their stubs (removed in 10.4);
`EnderIOClient` still used both. endercore's `checkSharedSources` stays out of `:endercore:check` until those go (it already runs in
`./gradlew build` through `:endercore-fabric:check`).

Service methods added (both loaders):

| Method | NeoForge | Fabric (`endercore-fabric`) | Fabric game test |
| --- | --- | --- | --- |
| `PlatformIngredients#register(EnderIngredientType)`, `toVanilla`, `unwrap` | `IngredientType` with the type's codecs mapped over `NeoForgePlatformIngredients.Adapter` (`ICustomIngredient`), registered in `RegisterEvent` | `CustomIngredientSerializer` per type over `FabricPlatformIngredients.Adapter` (`CustomIngredient`, `requiresTesting = !isSimple`); `IngredientCodecMixin` wraps `Ingredient.CODEC` at the end of `<clinit>` so the **registered Ender IO types** are also read and written with `"neoforge:ingredient_type"` (other `neoforge:` types still fail, rule 3) | `IngredientGameTests`: a data pack recipe in NeoForge's format loads; codec and network round trips |
| `PlatformGameplay#onFluidPlaceBlock` | `EventHooks.fireFluidPlaceBlockEvent` | returns the state | `DataMapRegistryGameTests#gameplayHooks` |
| `PlatformGameplay#isIgnitedByLava` | `state.ignitedByLava(level, pos, face)` | `state.ignitedByLava()` | same |
| `PlatformGameplay#withQueriedStack` | `withOptionalParameter(QUERIED_STACK, stack)` | returns the builder | same |

Verified (server side only, no client launched): `./gradlew build` green (unit tests endercore 72, enderio 776,
endercore-fabric 52), `:enderio:runGameTestServer` **81/81**, `:endercore-fabric:runGametest` **22/22** endercore tests
(plus vanilla's `always_pass`).

New NeoForge game tests: `content.ingredients` (decode/encode of the datagen JSON through `Services.INGREDIENTS`) and
`PaintedBlockTests#paintedSandFallsWithPaint` (falling entity carries the paint in synched data, lands painted).

Guard: `:enderio:checkSharedSources` (in `:enderio:check`) works like endercore's: `checkSharedNeoForgeReferences`
(shim allow-list) and `checkSharedLoaderImports1/2` (no `com.enderio.enderio.platform.neoforge` /
`com.enderio.core.platform.neoforge` imports) over `src/main/java` minus `platform.neoforge`, against
`enderio/shared-sources-baseline.txt`. The baseline only holds the client rewrite's references (13 model data, 6 API
events, 85 in `client` packages). New references fail; fixed ones are only warned about as stale entries (remove them).

Behaviour notes for NeoForge:

- Ingredient types register in endercore's `RegisterEvent` listener instead of enderio's deferred register (same
  ids). `Ingredient#getCustomIngredient()` is now the adapter; use
  `Services.INGREDIENTS.unwrap` to get Ender IO's ingredient.
- Fire water's fluids are `NeoForgePlatformFluids` behaviour fluids (`BaseFlowingFluid.Source/Flowing` subclasses) with
  the same properties, ticking and fire spreading; they are no longer `FireWaterFluid` instances.
- Painted sand: the paint reaches clients as entity data instead of spawn extra data (wire format change, no
  behaviour change).

**Datagen output:** no change expected. Ingredient JSON is written by the same codecs (adapter type, same id, same
fields; covered by the `content.ingredients` game test), the language keys are the same `fluid_type.enderio.*`, and
the moved recipe builder writes the same recipe. `runClientData` should still write 0 files; check it in the next
client/datagen run.

### 10.4 Merge of pass 3 and the client pass (2026-11-12): shimReport 0, guards in `check`

Both 10.2 and 10.3 were based on the same commit; merged without code conflicts (only these docs). Afterwards:

- The six `IClientFluidTypeExtensions` references in enderio's `client` packages were **unused imports** (the fluid
  appearance already goes through `FluidClientUtil`/`FluidRendererUtil`); removed. No fluid client extension service
  was needed.
- `EnergyBarDecorator`/`FluidBarDecorator` implement only endercore's `ItemDecorator` (registered through
  `ClientServices.CLIENT.registerItemDecorator`; `NeoForgePlatformClient` adapts it with `decorator::render`).
- `FluidModelRegistration.register(RegisterFluidModelsEvent, ...)` removed (`EnderIOClient` already used
  `register(fluids)`). The Fabric compile stubs `IItemDecorator` and `RegisterFluidModelsEvent` are deleted;
  `ShimAllowList.FABRIC_COMPILE_STUBS` is empty.
- `:endercore:shimReport` **0** (189 files), `:enderio:shimReport` **0** (931 files; client and non-client). Both
  `shared-sources-baseline.txt` files are empty; `:endercore:checkSharedSources` is now part of `:endercore:check`
  (enderio's already was).

What the report does not count (still NeoForge-only in shared code): extension *method calls* without imports (see
the end of 10.2), and ~~the endercore client files excluded on Fabric (section 11)~~ (none left, section 11.1). A Fabric compile of enderio's
shared sources (`enderio-fabric`) lists them.

## 11. Progress: endercore on Fabric (`endercore-fabric`, 2026-11-11)

Result: **endercore builds, launches and passes its bridge game tests on Fabric**, built from the unmoved shared
sources with the hybrid approach of section 1.

| Check | Command | Result |
| --- | --- | --- |
| Build + isolation checks | `./gradlew :endercore-fabric:build` | green; jar `endercore-fabric-<version>.jar`, 286 classes, all in `com.enderio.core`, nested `META-INF/jars/energy-5.0.0.jar` |
| Dedicated server launch | `./gradlew :endercore-fabric:runServer -PendercoreStopAfterStart` | 48 mods incl. endercore, FCAP, TR Energy; `Done (1.822s)!`, then the dev hook stops it; no ERROR lines |
| Server game tests | `./gradlew :endercore-fabric:runGametest` | 22/22 pass: 9 transfer bridge, 4 fluid (`FluidGameTests`), 2 platform service, 5 data map/registry/gameplay (`DataMapRegistryGameTests`), 2 custom ingredient (`IngredientGameTests`, section 10.3) (report: `endercore-fabric/build/gametest/report.xml`) |
| Unit tests (fabric-loader-junit) | `./gradlew :endercore-fabric:test` (part of `build`) | 52/52: fluid ingredient codecs against the shared fixtures and all fluid ingredients in Ender IO's datagen output, `Tags` vs Fabric convention tags |
| Client game test | `./gradlew :endercore-fabric:runClientGametest` | **passes** (first run in section 12.5): renders the test block, the fluid and a level-aware model-data block, then the HUD with a test layer; screenshots checked with `enderio/src/screenshotCheck` (section 11.1) |
| Client launch smoke test | `./gradlew :endercore-fabric:runClient -PendercoreStopAfterStart` | starts (OpenGL), loads the client mixin targets, quits; no errors |
| NeoForge unaffected | `./gradlew :endercore:check :enderio:compileJava`, `./gradlew -p buildSrc test`, `:enderio:runGameTestServer` | green (72 endercore tests, 14 buildSrc tests, 79/79 enderio game tests) |

### How the build works

`endercore-fabric/build.gradle.kts` (Loom, plugin `net.fabricmc.fabric-loom`, i.e. no remapping):

1. `rewriteSharedNeoForge`: `RewriteShimImportsTask` copies `endercore/src/main/java` minus
   `com.enderio.core.platform.neoforge` and `com.enderio.core.data` (datagen runs on NeoForge, its output is shared),
   minus the excluded files below, and rewrites `ShimAllowList.SHIMMED` + `FABRIC_COMPILE_STUBS` to
   `com.enderio.core.shim.neoforged`. Any other NeoForge reference fails the build.
2. `rewriteSharedSources`: a second pass for `com.enderio.core.platform.neoforge` imports. `FABRIC_LEGACY_STUBS` is
   empty since the enderio pass removed `NeoForgeCapabilityBridge`, so it only fails the build if shared code imports
   a NeoForge platform class again.
3. The rewritten copy is compiled with `src/shim/java` (shim), `src/stubs/java` (compile stubs; empty and deleted
   since section 10.4, the `srcDir` entry is harmless) and `src/main/java`
   (Fabric platform services, entry points, mixins). Shared resources are copied minus `META-INF/services`.
4. `check` runs `checkJarPackages` (only `com.enderio.core`; nested jars must be declared: only TR Energy),
   `checkInjectedInterfaces` (prefix `endercore$`, reference jars: the Fabric API bundle with its nested modules, FCAP,
   TR Energy) and `:endercore:checkSharedSources`.

Because the copy-and-rewrite works on the current layout, **phase 4 (the physical move) is no longer needed** for
Fabric; it can still be done later for clarity.

Build changes outside the project: Loom **1.19.4** instead of 1.20.0-alpha.28 (the alpha needs Gradle 9.9, the build
uses 9.8.2); Loom needs a Java 25 Gradle daemon (`gradle/gradle-daemon-jvm.properties`, toolchain 25); Loom's
repositories come from its settings plugin `net.fabricmc.fabric-loom-repositories` (projects may not declare
repositories). `buildSrc`: `RewriteShimImportsTask.excludedFiles`, `CheckJarPackagesTask.checkNestedJars` /
`allowedNestedJars`, `ShimAllowList.FABRIC_COMPILE_STUBS` / `FABRIC_LEGACY_STUBS`.

### Shim (`com.enderio.core.shim.neoforged`, written from the public API shape)

| Shim type | Notes |
| --- | --- |
| `DeferredRegister` (+ `Items`, `Blocks`, `DataComponents`), `DeferredHolder`, `DeferredItem`, `DeferredBlock` | Entries are collected as on NeoForge; the Fabric entry point calls the new `register()` (replaces `register(IEventBus)`), in vanilla registry order. Holders extend `Holder.Reference` and resolve lazily. Custom registries come from `Services.REGISTRIES` (looked up in `BuiltInRegistries.REGISTRY`); no aliases (logged). |
| `FluidStack`, `SimpleFluidContent` | Same codec field names (`id`, `amount`, `components`); names via `FluidVariantAttributes`. No `FluidType`. |
| `IPayloadContext`, `PacketDistributor`, `ClientPacketDistributor` | Over Fabric play networking and `PlayerLookup`; multiple payloads are sent one by one. |
| `SizedIngredient`, `Lazy`, `LogicalSide`, `EffectiveSide`, `Dist`, `OnlyIn` | `SizedIngredient.NESTED_CODEC` always writes `count`, as NeoForge does. |
| `common.Tags` | Generated from NeoForge's API shape by `endercore-fabric/tools/generate_tags_shim.py` (re-run after NeoForge updates). Same constants and ids; the `c:` ids equal Fabric's `Conventional*Tags` (`TagsShimTests`). The 18 `neoforge:` tags keep their ids and stay empty on Fabric. |
| `fluids.crafting`: `FluidIngredient`, `SimpleFluidIngredient`, `CompoundFluidIngredient`, `DifferenceFluidIngredient`, `IntersectionFluidIngredient`, `FluidIngredientType`, `SizedFluidIngredient` | NeoForge's JSON (`"neoforge:ingredient_type"`, `children`/`ingredients`, `amount` default 1000, always written). Types are a fixed table, nothing is registered (rule 3); `neoforge:components` and `neoforge:custom_display` are not supported yet, and there is no recipe-viewer `display()`. Shared fixtures `endercore/src/test/resources/fluid_ingredient_compat.json` pass on both loaders. |

Compile stubs: none left. `IItemDecorator` and `RegisterFluidModelsEvent` went with the last client bridges
(section 10.4); `IEventBus`, `BaseFlowingFluid`, `FluidType` and the shim's `register(IEventBus)` with the fluid
bridges (section 10.3); `BlockCapability`, `BlockCapabilityCache`, `ICapabilityProvider` and
`platform.fabric.legacy.NeoForgeCapabilityBridge` with the bridges they served (section 10).
`ShimAllowList.FABRIC_COMPILE_STUBS` is empty.

### Platform services (`com.enderio.core.platform.fabric`)

| Service | State | Fabric implementation |
| --- | --- | --- |
| `PLATFORM` | full | `FabricLoader`; `currentServer()` tracked from `SERVER_STARTING`/`SERVER_STOPPED` |
| `EVENTS` | full | lifecycle/tick/connection/command/tags events, `ResourceLoader` reload listeners; player tick from `PlayerTickMixin`; common setup runs from endercore's `client`/`server` entry points (after every `main` entry point) |
| `TRANSFER` | full | `FabricTransferAdapters` (Transfer API items/fluids, TR Energy; `SnapshotParticipant` journals per state object, like NeoForge's), `FabricItemTransfer` (single-slot item context writing through to the stack), `ComponentEnergyItemStorage`, `ComponentFluidItemStorage` (incl. the strict filter); caches over `BlockApiCache` |
| `MENUS` | full | `ExtendedMenuType` with the extra data as raw bytes; feature flags set afterwards through the prefixed `MenuTypeAccessor` |
| `ATTACHMENTS` | full | Fabric data attachments (`persistent(serializer.codec())`, `copyOnDeath`, `syncWith(..., all())`) |
| `NETWORKING` | full | `PayloadTypeRegistry` + global receivers (client receivers from the client entry point); versions enforced by `NetworkVersionCheck` (configuration task exchanging `endercore:network_versions`, disconnect on mismatch or a client without endercore) |
| `FLUIDS` | full | `EnderFabricFluid` source/flowing fluids (`BaseFlowingFluid` behaviour) + `FluidVariantAttributes` handler (name key `fluid_type.<ns>.<name>`, light, temperature, viscosity / 200, gas flag, bucket sounds) |
| `CONFIG` | full | Forge Config API Port `ConfigRegistry` (`LOCAL` -> `COMMON`, `SYNCED` -> `SERVER`; FCAP 26.3.1 still uses the old names) |
| `LOOKUPS` | full | `BlockApiLookup`/`ItemApiLookup` (`Direction`/`Void` context); `invalidate` is a no-op |
| `BLOCK_ENTITIES` | full | no-op (no model data on Fabric) |
| `DATA_MAPS` | full | `FabricPlatformDataMaps`: reload listener `endercore:data_maps` reads NeoForge's `data/<ns>/data_maps/<registry>/<name>.json` stack (pack order); values are decoded (`RegistryOps`) and resolved (ids, `#tags`) on server `TAGS_LOADED`; `replace`, `{"value": ...}` entries, `remove` lists and (for `withRemover()`) remover objects as on NeoForge; maps with a network codec are sent per player on datapack sync (`endercore:data_map` payload), ignored by a client on its own integrated server |
| `GAMEPLAY` | full | `FakePlayer.get(level, profile)` (cached per profile), `isSpecialPlantable` false, `finalizeSpawnerSpawn` calls `mob.finalizeSpawn` when asked and never cancels; `onFluidPlaceBlock` returns the state, `isIgnitedByLava` is vanilla's, `withQueriedStack` adds nothing |
| `REGISTRIES` | full | `FabricRegistryBuilder.create(key)` (+ `RegistryAttribute.SYNCED` when `sync`), `buildAndRegister()` |
| `INGREDIENTS` | full | `FabricPlatformIngredients`: `CustomIngredientSerializer` per type, `CustomIngredient` adapter; `IngredientCodecMixin` reads/writes Ender IO's types in NeoForge's `"neoforge:ingredient_type"` format |
| `ClientServices.CLIENT` | full (every method, section 11.1); client game tests pass (section 12.5) | renderer registries, `KeyMappingHelper`, `MenuScreens`, `CustomUnbakedBlockStateModel` via a `BlockStateModelAdapter` (level-aware models wrapped for `emitQuads`), `ItemModels`/`SpecialModelRenderers` id mappers, `FluidRenderingRegistry`, `ExtractItemDecorationsCallback`, and the rest listed in 11.1 |

Registrations made during mod construction for objects that are not registered yet (block entity types, items, fluids,
menu types) wait for the registry entry (`FabricRegistration`, via `RegistryEntryAddedCallback`); unresolved ones are
logged after all entry points. Other hooks: `EnderBlockEntity#onLoad`/`onChunkUnloaded` from the block entity load and
chunk unload events (server and client), `onDataPacket`/`handleUpdateTag` from two client `@WrapOperation` mixins
(`ClientPacketListener`, `LevelChunk`), `RecipeManager#recipeMap()` injected with NeoForge's signature (the one entry in
`allowedMembers`), recipe sync to clients by marking the serializers of `RecipeLookup.syncToClients` types
(`RecipeSynchronization`) and rebuilding a `RecipeMap` on the client.

### Shared code: excluded files and fixes

Excluded from the Fabric build (`excludedSharedFiles` in the build script): **none** since the Fabric client pass
(11.1). Previously `FluidClientUtil`, `FluidRendererUtil`, `FluidBarDecorator` (NeoForge's `FluidModel#fluidTintSource`),
`EnderContainerScreen` (`renderSlotContents` hook, `Screen#getMinecraft`) and `BaseEnumPickerWidget`
(`Gui#pushScreenLayer`/`popScreenLayer`).

Tiny shared fixes (vanilla APIs instead of members NeoForge adds; same behaviour on NeoForge), commit
`fix(port): Use vanilla APIs in four shared endercore spots for Fabric`: `BlockEntityTypeDeferredRegister` (vanilla
`BlockEntityType(supplier, Set<Block>)`), `ArmorSlot` (`getNoItemIcon()` override instead of `setBackground`),
`NbtSavedDataType` (vanilla `SavedDataType` constructor; registries from the running server), `EnderBlockEntity`
(NeoForge's `ValueOutput#store(CompoundTag)` default spelled out).

### Behaviour differences on Fabric (endercore)

- Fluids: Ender IO handlers work in millibuckets; transfers are rounded down to whole millibuckets (81 droplets).
- `PlatformEvents.onCommonSetup` runs after all `main` entry points, `PlatformClient.onClientSetup` at `CLIENT_STARTED`.
- Attachments: values persist as `serializer.codec()` (nested), level attachments only on server levels.
- `EffectiveSide` treats only the server thread as the server.
- Ender IO fluids: vanilla only gives entities fluid physics in `#minecraft:water`/`#minecraft:lava`, so entities do
  not swim, drown or get pushed in Ender IO fluids on Fabric (NeoForge drives that from the `FluidType`). Light,
  temperature, viscosity and names are visible to other mods through `FluidVariantAttributes`.
- Data maps: no custom mergers/removers (later values replace earlier ones, a remover removes the value),
  `neoforge:conditions` in data map files are ignored, `mandatorySync` is not enforced (the network version check
  already rejects clients without endercore). Unknown ids and tags are skipped; a file that fails to decode is skipped
  as a whole (logged).
- Fake players are cached per level and profile by Fabric API (NeoForge: a new instance per call); spawner spawns fire
  no events and are never cancelled.

### Next steps

1. enderio on Fabric (phase 5 for enderio, 0.5): an `enderio-fabric` project with the same two rewrite passes and an
   `EnderIOFabric` entry point that calls `register()` on enderio's deferred registers. It needs the enderio phase 3
   decoupling first (see 10.1 for what is left). The `Tags` and `fluids.crafting` shims are done. Besides the
   rewrite and registration it must add the non-service loader glue listed in 10.1: conduit bundle lookup
   registrations for each `ConduitType#exposedCapabilities()` lookup, `LootTableEvents.MODIFY` (chest injections
   from `EIOChestLoot.ALL`) and `MODIFY_DROPS` (`BrokenSpawnerLoot.addDrops` for the spawner), and the painted
   block friction/sound mixins.
2. ~~Remove the remaining deprecated client bridges and the compile stubs.~~ Done (section 10.4).
3. Add the rule 7 `fabric.mod.json` unit test and the rule 3 `RegistryNamespaceTest`.
4. Optional: move to Loom 1.20 together with a Gradle 9.9 upgrade.
5. ~~Run the client game test (`./gradlew :endercore-fabric:runClientGametest`, GPU) and look at
   `endercore-fabric/runs/clientGametest/screenshots/endercore_fabric_world.png` and `endercore_fabric_hud.png`;
   also `runClient -PendercoreStopAfterStart`. Then port Ender IO's screenshot scenarios onto this harness (phase 9).~~
   Done (section 12.5).
6. ~~enderio: migrate `FireWaterFluid` to a `FluidBehaviour`, `EIOFluids.register` to `registers()`, datagen to
   `descriptionId()`, then delete the deprecated fluid bridges and their stubs.~~ Done (section 10.3). The service
   methods added by all three enderio decoupling passes are implemented on Fabric.

### 11.1 Fabric client pass (2026-11-12): every `PlatformClient` method, no excluded files

Result: `FabricPlatformClient` implements **every** `PlatformClient` method (no `UnsupportedOperationException`
left), and the five endercore client files that were excluded on Fabric compile there now (`excludedSharedFiles` is
empty). `checkInjectedInterfaces` reports 0 problems: new members are `endercore$`-prefixed or `@Unique`, and the
mixins use `@Inject`/MixinExtras only (no `@Redirect`/`@Overwrite`). **No client was launched** (machine needed
elsewhere). The client code is compile-checked, the pure parts are unit tested, and every client mixin is applied in
the unit tests: fabric-loader-junit runs as a client, so `ClientMixinTargetsTests` loads the targets and the
injection points are checked (`defaultRequire = 1`). Results: `:endercore-fabric:test` 75/75,
`:endercore-fabric:runGametest` 23/23, the full `build` passes and `:enderio:runGameTestServer` 82/82.

| `PlatformClient` method(s) | Fabric implementation |
| --- | --- |
| `registerKeyMappingCategory` | vanilla `KeyMapping.Category.register(id)` (duplicates ignored) |
| `getModelData` | `level.getBlockEntityRenderData(pos)` (`FabricBlockGetter`), unwrapped by `FabricModelData` |
| model data providers | `getRenderData()` must return `FabricModelData.renderData(this)`. A mod's own block entity overrides it. **enderio-fabric needs a mixin into its five provider base classes** (the counterpart of `ModelDataBlockEntityMixin`). endercore does not mix into `BlockEntity` itself: that would replace Fabric API's injected default for every block entity (rule 4). |
| `registerBlockStateModelType` | `CustomUnbakedBlockStateModel.register`. `BlockStateModelAdapter` wraps baked `LevelAwareBlockStateModel`s in `FabricLevelAwareBlockStateModel` (also through `asRoot()`). Its `emitQuads` collects the parts **with the level** and emits them as Fabric's default does (including the cutout-leaves transform). It forwards the level-aware particle material and material flags; `createGeometryKey` is null. |
| blockstate `"type"` key | NeoForge reads `"type"`, Fabric reads `"fabric:type"`. `BlockStateModelLoaderMixin` → `BlockStateTypeKeys` rewrites the shared (NeoForge-generated) blockstate files right after parsing. Only variants whose type was registered through endercore change. |
| `standaloneBlockModelPart`, `standaloneQuadCollection`, `onRegisterStandaloneModels` | One `ModelLoadingPlugin` runs the callbacks on every reload. Models are `ExtraModelKey` + `SimpleUnbakedExtraModel` with NeoForge's bake functions; `get()` is `ModelManager#getModel(key)`. |
| `copyQuad`, `transformQuad`, `createQuad` | Vanilla 10-argument `BakedQuad` (`FabricQuads`). Positions are transformed as points, as in NeoForge's `QuadTransforms`. The normal passed to `createQuad` is not stored (vanilla derives it). |
| `colorQuad` | **Workaround**: vanilla quads have no vertex colours. The coloured quad is a new instance, and its colour is kept in a weak identity map (it survives `copyQuad`/`transformQuad`). `FabricLevelAwareBlockStateModel` sets the colour on the emitter. Renderers that draw the quad another way draw it white. enderio's `BlockSceneRenderState` (PiP, alpha through `Quads.color`) must read `FabricQuads.colorOf` in enderio-fabric. |
| `registerTooltipComponent` | `ClientTooltipComponentCallback` |
| `registerBlockTintSources` | `BlockColorRegistry.register(list, blocks)` once the blocks are registered |
| `registerPlayerRenderLayer` | `LivingEntityRenderLayerRegistrationCallback` for `EntityTypes.PLAYER` (every skin renderer; not mannequins) |
| `registerAvatarRenderStateModifier` | `AvatarRendererMixin` (end of `extractRenderState`) |
| `registerParticleProvider`, `registerParticleGroup` | `ParticleProviderRegistry` (pending provider with `FabricSpriteSet`), `ParticleGroupRegistry` |
| `registerPictureInPictureRenderer` | `PictureInPictureRendererRegistry` (keyed by the renderer's state class) |
| `registerModelLayer` | `ModelLayerRegistry.registerModelLayer` |
| `registerSkullModel` | `SkullBlockRendererMixin` (start of `createModel`, registered types only) + `SkullBlockRendererAccessor` for the texture map |
| `registerHudLayer` | `HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ...)` |
| `registerLevelRenderer` | `LevelExtractionEvents.END_EXTRACTION` stores the data in the level render state's Fabric data; `LevelRenderEvents.COLLECT_SUBMITS` submits it |
| `registerBlockOutlineRenderer` | `LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION` stores the submitters on the outline render state; `LevelRenderEvents.BEFORE_BLOCK_OUTLINE` runs them and returns false to skip the vanilla outline |
| `onMouseScroll` | `MouseHandlerMixin` before `isSpectator()` in `onScroll`: the same point and scaled deltas as NeoForge (Fabric's `ClientHotbarScrollEvents` only covers the hotbar branch) |
| `onMovementInputUpdate` | `LocalPlayerMixin` right after `input.tick()` in `aiStep` |
| `onItemTooltip` | Fabric `ItemTooltipCallback`, player from `Minecraft.getInstance().player` |
| new: `pushScreenLayer`, `popScreenLayer` | NeoForge: `Gui#push/popScreenLayer`. Fabric: `GuiScreenLayersMixin` (`ScreenLayers`, prefixed members) keeps a layer stack; `setScreen` clears it; lower layers are drawn below the screen, each in a new stratum. Not done: resizing the lower layers when the window is resized. |
| new: `fluidTint(Fluid)`, `fluidTint(FluidStack)` | NeoForge: `FluidTintSource#color/colorAsStack`. Fabric: the vanilla `FluidModel#tintSource` on the legacy block state (stack components are not seen). |

Shared changes (NeoForge behaviour unchanged):

- `FluidClientUtil` reads the tint through `fluidTint`.
- `BaseEnumPickerWidget` uses `push/popScreenLayer`.
- `EnderContainerScreen` uses `this.minecraft` and draws slot overlays in `extractSlotOverlay`.
  - NeoForge: endercore's first NeoForge mixin (`platform.neoforge.mixin.client.AbstractContainerScreenMixin`, config
    `endercore.neoforge.mixins.json`) calls it at the end of `renderSlotContents`. So enderio subclasses that override
    `renderSlotContents` draw the overlay exactly as before.
  - Fabric: called after the item decorations in `extractSlot`.

The client run (`runClientGametest`, then `runClient -PendercoreStopAfterStart`; done in section 12.5, all confirmed) must confirm:

1. The model data block (`endercore_gametest:model_data_block`, blockstate with NeoForge's `"type"`) shows the gold
   block. This confirms the type-key rename, the adapter wrapping, `emitQuads` with the level and the render data
   snapshot.
2. The HUD screenshot shows the green test square, and the layer was called (`HudElementRegistry`).
3. The fluid and the machine still render (no regression from the wrapped adapter), with no missing textures.
4. No mixin or injector errors at startup. The unit tests already apply every client mixin.
5. NeoForge (`runClientScreenshotTests`): slot overlays in machine GUIs still draw. endercore's NeoForge client mixin
   is not applied by any headless test (NeoForge's unit tests run as a server).

Still to check later with enderio-fabric (endercore's test content does not cover them):

- standalone models
- quad colours of hidden facades
- level and outline renderers
- player layers and avatar state
- particles
- the skull model
- PiP
- scroll and movement hooks
- screen layers (enum picker)
- slot overlays

## 12. Progress: enderio on Fabric, server side (`enderio-fabric`, 2026-11-12)

Result: **enderio's shared sources compile, load and run on Fabric** (dedicated game test server). The project is built
like `endercore-fabric`, from the unmoved sources. **No client was launched** (the machine was needed elsewhere), and
the client packages are still left out.

| Check | Command | Result |
| --- | --- | --- |
| Compile | `./gradlew :enderio-fabric:compileJava` | 0 errors; 724 shared files copied, 103 of them rewritten (149 shim references) |
| Isolation | `./gradlew :enderio-fabric:check` | `checkJarPackages`: 941 classes, all in `com.enderio.enderio` (GraphLib relocated), one nested jar (endercore-fabric). `checkInjectedInterfaces`: 0 problems. `checkJarResources`: no `data/neoforge`, `data/fabric`, `data/forge`, loot modifiers or untranslated `neoforge:` keys |
| Server game tests | `./gradlew :enderio-fabric:runGametest --max-workers=2` | **16/16** (`enderio-fabric/build/gametest/report.xml`), see below |
| NeoForge unaffected | `./gradlew build :enderio:runGameTestServer` | green |

### How the build works (`enderio-fabric/build.gradle.kts`)

1. `patchSharedSources` (a Sync of `enderio/src/main/java`) does two things:
   - It applies `sharedSourcePatches`: regex patches per file for NeoForge API *calls* that need no import (patched
     vanilla overloads, extension methods). Each patch must match the shared original. If the shared code changes, the
     build fails until the entry is updated or deleted.
   - It drops `@Override` on overrides of NeoForge extension methods (`neoForgeExtensionOverrides`). The methods stay;
     the Fabric glue calls them where needed. Report: `build/reports/rewriteSharedSources/extension-overrides.txt`.
2. `rewriteSharedNeoForge` rewrites the shim allow-list to `com.enderio.core.shim.neoforged` and fails on any other
   NeoForge name. It leaves out `platform.neoforge`, the integrations without a Fabric 26.3 build (`compat.curios`,
   `almostunified`, `ftb_ultimine`, `laserio`; `compat.jei` until the client packages compile, see "Integrations"
   below) and every file in `client` except `FacadeUtil` (loader neutral, used by the conduit bundle's shapes).
3. `rewriteSharedSources` rewrites `dev.gigaherz.graph3` to `com.enderio.enderio.shadow.graph3`. `relocateGraphLib`
   (`RelocateClassesTask`, ASM) copies GraphLib's 14 classes into that package and into the jar (rule 2).
4. Resources: `enderio/src/main/resources` minus the access transformer and the NeoForge mixin configs, plus the
   output of `translateSharedData` (`TranslateNeoForgeDataTask`):
   - It is the datagen output with `neoforge:conditions` rewritten to `fabric:load_conditions` (`tag_empty` →
     `not(tags_populated)`, `mod_loaded` → `all_mods_loaded`, `not`/`and`/`or`), in 29 files.
   - NeoForge's loot modifiers are left out.
   - `neoforge:ingredient_type` is kept: endercore-fabric reads Ender IO's registered types in NeoForge's format.
   - Unknown NeoForge keys fail the task.
   - Why it is needed: in 26.x one bad recipe fails the whole registry load (for example `#c:ingots/tin` when no tin
     mod is installed).
   - It replaces the datagen half of phase 3d until datagen writes Fabric conditions itself.
5. `fabric.mod.json`: id `enderio`; depends on `endercore`, Fabric API, FCAP and TR Energy; `breaks: connector`.
   - Mixin configs: `enderio.mixins.json` (the shared server mixins in `com.enderio.enderio.mixin`:
     `SingleItemRecipeAccessor`, `PlayerMixin`, `RecipeMapMixin`, unchanged) and `enderio.fabric.mixins.json`.
   - Access widener `enderio.classtweaker`: the server entries of the AT plus four members NeoForge makes public itself.
6. endercore-fabric is nested (`include`), like Jar-in-Jar on NeoForge.

### Fabric glue (`com.enderio.enderio.platform.fabric`)

| NeoForge (`platform.neoforge`) | Fabric |
| --- | --- |
| `NeoForgeEnderIO` | `EnderIOFabric`: `EnderIO.init` collects the deferred registers, which are then registered **in vanilla registry order** (NeoForge registers per registry; registering in `init` order put items before blocks). Also the conduit datapack registry (`DynamicRegistries.registerSynced`) and the feature packs (`ResourceLoader.registerBuiltinPack`, see the gaps below). |
| `NeoForgeEnderIOEvents` | `FabricEnderIOEvents`: creative tabs (`MODIFY_OUTPUT_ALL`); legacy migration (`SERVER_STARTING`); recipe cache resets (`SERVER_STARTING` + `START_DATA_PACK_RELOAD`); conduit chunk unload; travel target sync on dimension change; soul vial (`UseEntityCallback`); inhibitor obelisk on `FabricPlatformEvents.ENTITY_TELEPORT`. One `UseBlockCallback` runs NeoForge's order: capacitor bank shift-click, other mods' wrenches, the spectator conduit screen, `WrenchableBlockHandler`, then `onItemUseFirst` of the yeta wrench, conduit probe, capacitors and XP rod. |
| `NeoForgeCapabilities` | `FabricEnderIOLookups`: in common setup, the conduit bundle exposes every `ConduitType#exposedCapabilities()` lookup, and spawn eggs get their soul lookups |
| `NeoForgeLootModifiers` | `FabricEnderIOLoot`: `LootTableEvents.MODIFY_DROPS` rolls `enderio:chests/<name>` into each target table's drops (what `neoforge:add_table` does) and calls `BrokenSpawnerLoot.addDrops` for `minecraft:blocks/spawner` |
| `PaintedBlockExtensionMixin`, NeoForge's position-aware hooks | `FabricExtensions` (NeoForge defaults, dispatched to painted blocks and conduit bundles) and prefixed mixins: `LivingEntityFrictionMixin`, `ItemEntityFrictionMixin`, `EntityStepSoundMixin`, `BlockItemMixin` (place sound and `IItemExtension#onBlockPlacedBy`, which applies the paint). All use `@WrapOperation` and only change Ender IO blocks. |
| events with no Fabric API equivalent | `ServerLevelMixin`: neighbour notify → fire crafting; entity tick pre → spawner mobs without AI; refuses spawns the aversion obelisk cancelled. `MobMixin`: `finalizeSpawn` → aversion/relocator obelisks, with a `@Unique` flag behind the prefixed `SpawnCancellable`. `ExperienceOrbMixin`: void vial. `PlayerAdvancementsMixin`: glider benefit (`@Share`). |

### Excluded, stubbed and patched (the remaining-work inventory)

| Category | What | Unblocked by |
| --- | --- | --- |
| ~~Client packages~~ | compiled since the Fabric client pass (section 12.1) | done |
| ~~Client stand-ins (`src/stubs`)~~ | deleted; the real classes compile (section 12.1) | done |
| Integrations | built: `compat.cctweaked`, `compat.jade`, `compat.jei` (once the client packages compile); `CuriosCompat` replaced by a Trinkets Updated adapter. Excluded: `compat.curios`, `almostunified` (stand-in `AlmostUnifiedCompat`), `ftb_ultimine`, `laserio` (no 26.3 build). See "Integrations" below | JEI/Jade: a client run |
| ~~Source patches (26 files, `sharedSourcePatches`)~~ | **0** since section 12.2: shared code calls `EnderIOServices.EXTENSIONS` (`platform.PlatformExtensions`) or the vanilla equivalent of a NeoForge default; the client patch (`ConduitBundleClientEffects`) too | done |
| `@Override` dropped (37 files) | `getCloneItemStack` 13, `shouldCauseReequipAnimation` 5, `onItemUseFirst` 4, `onDataPacket` 4, `getLightEmission` 4, `shouldCauseBlockBreakReset` 4; 2 each: `supportsExternalFaceHiding`, `onNeighborChange`, `onBlockPlacedBy`, `getSoundType`, `getMaxStackSize`, `getFriction`; 6 others 1 each | the server-visible ones are called through `ExtensionOverride` since section 12.2; the rest are client-only (below) |

Gameplay gaps on Fabric: **the server-side ones are closed (section 12.2)**. Left:

- ~~Experiment flags are always on~~: real custom feature flags since section 12.3, off by default as on NeoForge.
- Client phase (no server-visible effect, checked in NeoForge's patched sources: only `ClientHooks` or client-side
  code reaches them): `shouldCauseReequipAnimation`, `shouldCauseBlockBreakReset`; running particles
  (`addRunningEffects`: `Entity#spawnSprintParticle` runs on both sides, but the server adds no particles),
  `supportsExternalFaceHiding` (`Block#shouldRenderFace`), client-side break prediction of one conduit
  (`MultiPlayerGameMode`), and the light level the client renders for facades/tanks (`LightCoordsUtil`).
  `addLandingEffects` was on this list but is server-side (`LivingEntity#checkFallDamage` sends the particles):
  wired in section 12.3.
- ~~Teleports NeoForge reports that do not fire the hook yet~~: all of them fire it since section 12.3.

### Game tests (`src/gametest`, mod `enderio_fabric_gametest`)

Since section 12.2 the **shared game tests run on Fabric** (86 of them); the Fabric-only classes:

| Class | Tests |
| --- | --- |
| `TransferInteropGameTests` (rule 6) | TR Energy charges and drains a capacitor bank (commit, rollback); a bank in push mode fills a plain TR storage; the Transfer API feeds an alloy smelter and extracts its output; the Transfer API fills and drains a fluid tank (droplets ↔ mB) |
| `RegistryNamespaceGameTests` (rule 3) | every static and dynamic registry entry whose value is an Ender IO class is under `enderio`/`endercore`, and so are Ender IO's registries |
| `FabricGlueGameTests` | a painted block takes the paint's friction and sound; chest loot injection targets and table; the teleport hook passes when there is no obelisk; breaking a facade keeps the conduit (`ServerPlayerGameModeMixin`); a lava tank lights its surroundings (`BlockLightEngineMixin`); pick block keeps the paint; random teleports and `/tp` fire the hook with their cause |
| `LookupInvalidationGameTests` | an IO config change without a block update still reaches a conduit through its lookup cache |

`EnderTestHelper` stays for the Fabric-only tests.

Other changes:

- Shared code (NeoForge behaviour unchanged), commit `fix(port): Use vanilla APIs in six shared enderio spots`:
  `EIOTags` (`TagKey.create`), `EIORecipes` (`RecipeType.simple` spelled out), `SoulDataReloadListener` (no
  `getKeyOrNull`), `ConduitBlockItem` (`ItemStackTemplate(Holder, ...)`), `CoordinateSelectorItem` and
  `LocationPrintoutItem` (`Services.MENUS.openMenu`).
- endercore-fabric: the missing `FluidStackTemplate` shim.
- buildSrc: `RelocateClassesTask`, `TranslateNeoForgeDataTask` (with unit tests), and `checkNestedModJars` for the
  injected interface check.
- `:enderio:check` now compiles the game test and screenshot test sources (`compileGametestJava`,
  `compileScreenshotTestJava`).

### Integrations (phase 10, 2026-11-12)

All optional: compiled `compileOnly` against the Fabric builds (section 6), never nested (`checkJarPackages` and
`checkNestedModJars` unchanged and green), and Ender IO loads without any of them. The build changes are one block,
`// region Integrations` at the end of `enderio-fabric/build.gradle.kts`; the glue is in
`com.enderio.enderio.platform.fabric.compat`. `fabric.mod.json` lists the four mods under `suggests`.

| Mod | Fabric 26.3 build | How it is wired | Verified |
| --- | --- | --- | --- |
| CC: Tweaked | `cc-tweaked-26.3-fabric(-api)` 1.121.0 | shared `compat.cctweaked` unchanged; `EnderIO.init`'s `MOD_INTEGRATIONS` registers `EIOBundledRedstoneProvider` when `computercraft` is loaded (the stand-in is gone) | game test with CC loaded: the provider is registered, and a redstone conduit fed by a redstone block (west, red) outputs bit `1 << RED` on its insert side (east) through CC's provider lookup (`BundledRedstone.getOutput`, what a computer reads; `ComputerCraftAPI#getBundledRedstoneOutput` only asks CC's own blocks); the extract-only side gives -1, an unconnected side 0 |
| Jade | `maven.modrinth:jade:26.3.5+fabric` | shared `compat.jade` unchanged, registered through Jade's `jade` entrypoint | compiles; game test with Jade loaded: the plugin class was loaded through the entrypoint (common registration runs on the server). Client part needs a client run |
| JEI | `jei-26.3-fabric(-api)` 31.17.0.109 | shared `compat.jei`, registered through the `jei_mod_plugin` entrypoint. Fluids: `jeiSourcePatches` (5 of its 6 files) swap `NeoForgeTypes.FLUID_STACK` (mB) for `FabricTypes.FLUID_STACK` (droplets) through `FabricJeiFluids` (ingredient lists, `addFluidStack` amounts, `setFluidRenderer` capacities, ghost fluid drags). Recipes come from `RecipeLookup` as on NeoForge | `compat.jei` uses the client screens, so it is only compiled when the client packages are (`jeiCompiled`: no client file left out); until then the `jei_mod_plugin` line is dropped from `fabric.mod.json`. **Checked on a local merge with `fabric-client-port`**: compiles, `checkJarPackages` green, both game test runs 21/21. Needs a client run |
| Curios → Trinkets Updated | `maven.modrinth:trinkets-updated:4.2.1+26.3` (mod id `trinkets_updated`) | `compat.curios` stays excluded; `enderio-fabric/src/main/java/.../compat/curios/CuriosCompat.java` (same signature as the shared class, so the wireless charger, travel items and electromagnet are unchanged) calls `FabricAccessorySlots`, which loads `trinkets.TrinketsAccessorySlots` only after `isModLoaded`. `data/trinkets` adds the counterpart of the Curios `charm` slot: `legs/charm`, 2 slots on players, tag `trinkets:legs/charm` = staff of travelling + electromagnet | game test with Trinkets: the slot exists with 2 slots, its validator takes both items and refuses dirt, and `CuriosCompat` returns the live electromagnet stack |
| Almost Unified | no (latest `1.21.1-1.4.2`, Modrinth and maven.blamejared.com) | excluded, stand-in `AlmostUnifiedCompat` (as on NeoForge) | checked 2026-11-12 |
| FTB Ultimine | no (Fabric latest `26.1.2.7`, maven.ftb.dev) | excluded | checked 2026-11-12 |
| LaserIO | no (NeoForge only, latest `1.10.2` for 26.1.2, CurseForge) | excluded | checked 2026-11-12 |

`FireCraftingCategory` (shared) calls endercore's `ClientServices` for its GUI scene (`submitPictureInPicture`,
`currentScissor`, `submitMultiLayerBlockModel`; NeoForge: the same calls as before), so it needs no Fabric patch.

Merging with `fabric-client-port`: one conflict, in this document's "Excluded, stubbed and patched" table (take the
client branch's rows and this branch's "Integrations" row).

Game tests (`IntegrationGameTests`), two runs:

- `./gradlew :enderio-fabric:runGametest`: none of the mods is present. Every integration class exists in the mod but
  was not loaded (`FabricLauncher#isClassLoaded`), after going through the guarded accessory lookup, which returns
  empty.
- `./gradlew :enderio-fabric:runGametest -PwithIntegrations`: JEI, Jade, CC: Tweaked and Trinkets Updated on the
  classpath (`localRuntime`, dev runs only); the CC, Trinkets and Jade checks above. Mod-specific test code is in
  separate classes (`ComputerCraftTestSupport`, `TrinketsTestSupport`) so the first run never loads it.

What a client run (`runClient -PwithIntegrations`, after the client merge) must confirm (JEI, Jade and Trinkets: done in section 12.5):

- JEI: the ten Ender IO categories with the server's recipe counts (as the NeoForge `jei` screenshot scenario);
  fluid gauges and amounts in the tank, VAT, soul engine and weather obelisk categories (droplet conversion: 1000 mB
  must show as one bucket, the gauge fill must match NeoForge); the fire crafting 3D scene; recipe transfer (alloy
  smelter, VAT, weather obelisk, fluid tank, crafter); ghost drags of items and fluids into filters and machine ghost
  slots; recipe click areas; subtype interpreters (soul vials, conduits).
- Jade: soul-bound tooltip on a powered spawner/soul binder; facade-covered conduit bundles show the facade's name and
  icon and no conduit widgets.
- Trinkets: the `legs/charm` slots show in the inventory (icon reused from Trinkets' belt slot), take the travel staff
  and electromagnet; the electromagnet works from the slot (`ServerPayloadHandler`), the travel staff teleports from
  it, the wireless charger charges items in it.
- CC: Tweaked: a computer reads `redstone.getBundledInput` from a redstone conduit (covered on the server by the game
  test; a client run only adds the in-world check).

### Next steps (enderio on Fabric)

1. ~~Wire or accept the server-side gaps; turn the source patches into platform methods~~: done (section 12.2).
2. ~~Port the shared game tests~~: they run on Fabric from the same sources (section 12.2).
3. ~~Client (phase 9)~~: compiled, glued and headless-tested (section 12.1); first client runs in section 12.5.
4. Datagen writes `fabric:load_conditions` (after that, `translateSharedData` only checks).
5. Integrations (phase 10): built and server-tested (see "Integrations" above); JEI, Jade and Trinkets checked on the client in section 12.5.
   The compat launch with FCAP and Create Fly (rule 8) is done, server side (section 12.4).
6. Server-side leftovers: ~~`/spreadplayers` and shulker teleports~~ (section 12.3); ~~dedicated-server smoke run of
   `enderio-fabric`~~ (section 12.4).

### 12.1 Fabric client pass (2026-11-12): enderio's client code on Fabric, headless only

Result: **all of enderio's client code compiles in `enderio-fabric`** (the `client` packages, the shared client mixins
`GliderRotationMixin`/`BlockBreakingFacadeMixin`, `EnderIOSelfClientIntegration`); the four client stand-ins are
deleted. **No client was launched** (the machine was needed elsewhere): the work is compile-checked and unit-tested
headlessly; the client game test is written, not run.

| Check | Command | Result |
| --- | --- | --- |
| Compile | `./gradlew :enderio-fabric:compileJava :enderio-fabric:compileClientGametestJava` | 0 errors |
| Client mixins and model logic (Fabric Loader as a client) | `./gradlew :enderio-fabric:test` | 14/14: `EnderIOClientMixinTests` 6, `ClientModelLogicTests` 8 |
| Build, isolation checks, `checkClientSources` | `./gradlew build --max-workers=2` | green; unit tests enderio 782, endercore 73, endercore-fabric 77, enderio-fabric 14; `checkJarPackages` 1141 classes in `com.enderio.enderio` (was 941); `checkInjectedInterfaces` 0 problems; 38 files with a dropped `@Override` (was 37) |
| Server game tests | `:enderio-fabric:runGametest`, `:enderio:runGameTestServer` | 16/16, 86/86 (NeoForge unaffected) |
| First client run | `./gradlew :enderio-fabric:runClientGametest` | written here, **run in section 12.5** (passes, 79 screenshots) |

How the client compiles with almost no patches: NeoForge client API *calls* in shared client code (no import, so
`shimReport` did not count them) now go through new `PlatformClient` methods (NeoForge: the old call, unchanged
behaviour; Fabric: the vanilla equivalent):

| Shared call (NeoForge extension) | New `ClientServices.CLIENT` method | Fabric |
| --- | --- | --- |
| `BlockStateModel#collectParts(level, pos, state, random, parts)` (conduit facades, IO overlay, outlines, block scenes) | `collectParts(model, level, ...)` | level-aware for `LevelAwareBlockStateModel`; other models give their plain parts (gap: a Fabric model whose quads depend on the level shows its default quads inside a facade, overlay or scene) |
| `BlockStateModel#hasMaterialFlag(level, ...)` | `hasMaterialFlag(model, level, ...)` | `FabricBlockStateModel#materialFlags(level, ...)` |
| `new BakedQuad.MaterialInfo(..., ambientOcclusion)` (9 components on NeoForge, 8 in vanilla) | `materialInfo(template, ...)` | vanilla constructor |
| `SubmitNodeCollector#submitMultiLayerBlockModel` (block scene PiP) | `submitMultiLayerBlockModel(collector, ...)` | `FabricBlockModelSubmit`: one block sheet render type; quads coloured through `colorQuad` (ghost blocks, hidden facades) are drawn as custom geometry with `FabricQuads.colorOf`. This is the "`BlockSceneRenderState` reads `FabricQuads.colorOf`" requirement, done in endercore-fabric without a patch. |
| `GuiGraphicsExtractor#submitPictureInPictureRenderState`, `#peekScissorStack` | `submitPictureInPicture`, `currentScissor` | `guiRenderState`/`scissorStack` (Fabric API's transitive access widener) |
| `setTooltipForNextFrame(..., ItemStack, x, y)` | `setItemTooltipForNextFrame` | vanilla overload without the stack |
| `EntityRenderState#setRenderData/getRenderData(ContextKey)` (glider layer) | `renderStateData(id)` → `RenderStateData<T>` | `RenderStateDataKey` + `FabricRenderState` |
| `Block.shouldRenderFace(level, pos, ...)` (capacitor bank BER) | `shouldRenderFace(level, ...)` | vanilla 3-argument version (no neighbour face hiding by facades or painted blocks) |

Vanilla equivalents in shared code (NeoForge behaviour unchanged):

- `Transformation#isIdentity` → `Transformation.IDENTITY.equals`; `Transformation#applyOrigin` → `Quads.applyOrigin`
  (same matrix).
- The soul filter and obelisk screens draw their slot hints in endercore's loader-neutral `extractSlotOverlay`
  instead of overriding NeoForge's `renderSlotContents` (same drawing; NeoForge calls it at the end of
  `renderSlotContents`).
- `Slot#setBackground` → an override of vanilla `getNoItemIcon`. This removes the two server-side `Slot#setBackground`
  patches, so empty-slot icons show on Fabric.
- The screenshot helpers use `EnderContainerScreen#getGuiLeft` or the (unobfuscated) vanilla fields instead of
  NeoForge's `getLeftPos`.
- `SyncedRecipeLookup.recipeMap` (endercore-fabric) is public for enderio's recipe hooks.

Left Fabric-only (the client block in `enderio-fabric/build.gradle.kts`): `clientSourcePatches` in 1 file
(`ConduitBundleClientEffects`: position-aware `getSoundType` → `FabricExtensions`, like the server-side conduit
bundle patches); `clientExtensionOverrides` = `getRenderBoundingBox` (`CapacitorBankBER`; gap: the bank display is
culled with its block on Fabric); and one access widener entry, `Particle#gravity` (travel particles). Without the new
service methods the client would have needed patches in about 15 more files.

Fabric client glue (`com.enderio.enderio.platform.fabric.client`):

| NeoForge (`platform.neoforge.client`) | Fabric |
| --- | --- |
| `NeoForgeEnderIOClient.init` (`EnderIOClient.init()`) | `EnderIOFabricClient` (`client` entry point; runs after every `main` entry point, so content is registered). Menu screens, renderers, models, tints, particles, HUD etc. register through `ClientServices` in `EnderIOClient.init`, already implemented on Fabric (section 11.1). |
| `NeoForgeEnderIOClientEvents` | `FabricEnderIOClientEvents`: ladder tick (`Services.EVENTS.onPlayerTick`) and tooltip; `ConduitSorter.clientSortTypes` on `ClientPlayConnectionEvents.JOIN`; recipe caches on `ClientRecipeSynchronizedEvent` (Fabric syncs the recipes endercore registered for sync); travel `RightClickBlock`/`RightClickItem` → `UseBlockCallback`/`UseItemCallback` (both logical sides, like NeoForge's physical-client listeners) |
| `PlayerInteractEvent.RightClickEmpty` | `MinecraftEmptyClickMixin` (`startUseItem`, before vanilla's second `heldItem.isEmpty()`, where NeoForge fires it) |
| `IClientBlockExtensions` (`ConduitBundleExtension`) | `ClientLevelMixin` (`addDestroyBlockEffect` HEAD; `@WrapOperation` of `addBreakingParticles`: the two points where NeoForge calls `addDestroyEffects`/`addHitEffects`) and `LevelEventHandlerMixin` (`@WrapOperation` of the level event 2001 break sound, `playBreakSound`). Only conduit bundles are affected. |
| `ModelDataBlockEntityMixin` (`getModelData`) | `ModelDataBlockEntityMixin` (`getRenderData()` → `FabricModelData.renderData(this)`) on the same five provider base classes. Only Ender IO's own classes change; the method has Fabric API's exact signature (rule 4). |
| client payload handlers | nothing to do: `EIONetwork` registers them with endercore's `PayloadRegistrations`, whose Fabric client side binds them to `ClientPlayNetworking` |

Mixin configs: the Fabric copy of `enderio.mixins.json` lists the two shared client mixins under `client`;
`enderio.fabric.client.mixins.json` has the four glue mixins (`defaultRequire = 1`, `enderio$` handlers, `@Inject`
and MixinExtras only). There is no second blockstate `"type"` rename: endercore's `BlockStateModelLoaderMixin` covers
enderio's model types, which register through `registerBlockStateModelType`.

Headless tests (`enderio-fabric/src/test`; fabric-loader-junit runs them as a client):

- `EnderIOClientMixinTests` loads the target of every enderio client mixin (shared and Fabric glue) and checks that
  the `enderio$` handler is there; with `defaultRequire = 1` a missing injection point fails. It also scans the
  compiled mod classes for `EnderModelDataProvider` block entities and checks that each has a non-default
  `getRenderData()`.
- `ClientModelLogicTests` (with the real Fabric `PlatformClient`) covers:
  - painted-quad retexturing (`Quads.retexture` with fake sprites: UVs moved into the paint sprite, partial faces,
    tint index and mapper, colours kept);
  - the multi-layer submit colour;
  - `Quads.applyOrigin` and the conduit connection rotation to all six sides;
  - the model data path (render data → `ClientServices.CLIENT.getModelData` → `ConduitBundleModel`;
    `IOOverlayBlockStateModel` over a plain vanilla model).

  The full conduit quad assembly needs the model manager and the block atlas, so it is left to the client run.

First client run (`runClientGametest`, the task name `.github/workflows/verify.yml` expects; written, not run):

- Source set `clientGametest`, mod `enderio_fabric_client_gametest`: the shared scenarios from
  `enderio/src/screenshotTest` (rewritten to the shim by `rewriteScreenshotSources`; left out: `neoforge/`, `jei/`,
  `JeiScenario`, `Scenarios`, `ScreenshotTestRunner`) and `screenshotCheck`.
- `FabricClientTestDriver` implements `ClientTestContext` on `ClientGameTestContext`/`TestSingleplayerContext` (the
  mapping in `docs/testing.md`).
- `EnderIOScreenshotClientGameTest` creates a consistent superflat world, runs `Shots.prepareWorld` and the scenarios,
  records every screenshot through the shared `ScreenshotRecorder` (blank and missing-texture checks; no Fabric
  references yet) and writes `report.txt`, `result.txt` and `junit.xml`.
- Default scenarios: `machines,conduits,decoration,power,items,guis,world,world_in_gui`. Others with
  `-PscreenshotTests=...` (`all` for the 16 non-JEI scenarios).
- Output: `enderio-fabric/runs/clientGametest/screenshots/enderio/` (CI uploads `runs/clientGametest/screenshots/`).

What the first run must confirm, beyond section 11.1's list (confirmed in section 12.5):

- conduit bundles with model data: connections, cores, IO overlays, facades, the hidden facade colour;
- painted blocks and slabs, machine IO overlays;
- the Enderface and IO config block scenes (ghost alpha through `FabricBlockModelSubmit`);
- the glider layer and rotation, travel anchors and range particles, capacitor bank displays, empty-slot icons;
- no mixin errors in the log.

### 12.2 Server-side gaps closed, shared game tests on Fabric (2026-11-12)

Result: **`sharedSourcePatches` is empty (26 files → 0)**, the known server-side gameplay gaps are wired, and **the shared
NeoForge game tests run on Fabric**: `:enderio-fabric:runGametest` **101/101** (86 shared + 15 Fabric-only); `:enderio:runGameTestServer` 93/93. No client was
launched.

#### `EnderIOServices.EXTENSIONS` (`com.enderio.enderio.platform.PlatformExtensions`)

enderio's own platform service (loaded with `Services.load`; `META-INF/services` per loader, the NeoForge file is
excluded from the Fabric jar). It holds the NeoForge extension calls shared code made: sound type, friction and light
with level and position, player-aware pick block, `canCatchFire`, the position-aware `BlockParticleOption`,
`getEnchantmentLevel`, `getXpRepairRatio`, `Ingredient#isCustom`, `TooltipFlag#hasShiftDown`, `getPersistentData`,
fluid light level and name, custom feature flags and the creative tab builder.

- NeoForge (`platform.neoforge.NeoForgePlatformExtensions`): exactly the call shared code made before.
- Fabric (`platform.fabric.FabricExtensions`): NeoForge's defaults, plus Ender IO's own overrides of the extension
  methods through `ExtensionOverride` (a `ClassValue`-cached reflective lookup of the method in `com.enderio` classes;
  the methods stay in the shared classes, without `@Override` on Fabric). Painted blocks follow the paint as on
  NeoForge (`PaintedBlockExtensionMixin` there).
- `super` calls to NeoForge defaults became their vanilla bodies (`state.getCloneItemStack(...)`, `getFriction()`,
  `state.getSoundType()`, `state.getLightEmission()`, `InteractionResult.PASS`, `oldStack != newStack`,
  `loadWithComponents`, NeoForge's `onDestroyedByPlayer` default inlined); the empty `super.onNeighborChange` calls
  are gone. `ReinforcedObsidianBlock` overrides vanilla `dropFromExplosion`, fluid tank items are `stacksTo(1)`:
  same result on NeoForge, now also on Fabric.

#### How each gap is closed on Fabric

| Gap | Fabric hook |
| --- | --- |
| Pick block (conduit bundles, painted blocks, painted travel anchor) | `PlayerPickItemEvents.BLOCK` → the block's player-aware `getCloneItemStack` |
| Breaking one conduit / the facade, not the bundle | `ServerPlayerGameModeMixin` wraps `removeBlock` in `destroyBlock` with the block's `onDestroyedByPlayer` (`willHarvest` computed first, as NeoForge); `PlayerBlockBreakEvents.CANCELED` → `ConduitBundleBlock.handleCancelledBlockBreak` |
| Position-dependent light (facades, fluid tanks, legacy machines, emitting fused quartz) | `BlockLightEngineMixin` (`getEmission`, light source propagation; reads the chunk, since `Level#getBlockEntity` is null on the light thread), `ChunkAccessLightMixin` (such blocks count as light sources) |
| `onNeighborChange` | `LevelNeighborChangeMixin` at the head of `Level#updateNeighbourForOutputSignal` (all six neighbours, as NeoForge) |
| Painted item place sound | `BlockItemMixin` wraps `getPlaceSound(BlockState)` |
| Vanilla teleports → inhibitor obelisk | endercore-fabric: `FabricPlatformEvents.ENTITY_TELEPORT` callbacks get a `TeleportCause`; `ThrownEnderpearlTeleportMixin` (player pearls), `LivingEntityTeleportMixin` (`randomTeleport`), `TeleportCommandMixin` (`@WrapMethod` on `performTeleport`). The inhibitor ignores `COMMAND`, as on NeoForge. Completed in section 12.3: exactly NeoForge's set, with shulkers and `/spreadplayers` |
| Feature packs in dev | not a dev-only issue: the packs contain only `pack.mcmeta` with `features.enabled`; Fabric API's `ModNioPackResources#create` returns null for packs without namespaces, from the jar too. Registered again since section 12.3, with real custom feature flags and a placeholder file |
| `shouldCauseReequipAnimation`, `shouldCauseBlockBreakReset` | client phase: NeoForge only calls them from `ClientHooks` |
| Piston push of conduit bundles | no gap: vanilla does not push blocks with block entities |

Found by the shared tests: **endercore-fabric called `EnderBlockEntity#onLoad` inside the chunk load**; a machine
reading neighbour redstone there loaded the next chunk from within the load and hung the server. onLoad now runs at
the start of the level's next tick, like NeoForge's `Level#addFreshBlockEntities`.

#### Shared game tests on Fabric

`enderio-fabric/build.gradle.kts`, region "Shared game tests":

1. `copySharedGametests` copies `enderio/src/gametest/java` and rewrites `net.neoforged.testframework` to
   `com.enderio.enderio.fabric.gametest.testframework` (a small Fabric version: `DynamicTest`, `@ForEachTest`,
   `@TestHolder`, `@GameTest`, `@RegisterStructureTemplate`, `StructureTemplateBuilder`, `ExtendedGameTestHelper`).
   Two test-only rewrites for `ConduitBreakTests`: NeoForge's `FakePlayer` → Fabric API's, `onDestroyedByPlayer` →
   `FabricExtensions.destroyedByPlayer`.
2. `rewriteSharedGametests` maps allow-listed NeoForge names to the shim (and fails on others).
3. `generateSharedGametestBridges` (`GenerateSharedGametestBridgesTask`, buildSrc) writes one Fabric test class per
   shared class (`fabric.gametest.shared`): Fabric `@GameTest` with the shared `timeoutTicks`/`setupTicks`/`required`
   and a structure id; the classes become `fabric-gametest` entrypoints (`fabric.mod.json` is expanded).
4. Runtime: `SharedGameTests` invokes each `DynamicTest` method once with a recorder (structure + body), builds the
   helper the body asks for from the vanilla helper's `GameTestInfo`, and serves the structures through
   `StructureTemplateManagerMixin` (test mod only). `@GameTest(template = "ns:path")` names a structure file directly.
5. `gametests.EnderIOTests` (Fabric stand-in) registers `enderio_tests:test_number`; the shared test resources are
   copied (minus `neoforge.mods.toml`).

The shared helpers are loader-neutral now (`Services.TRANSFER`, `Services.GAMEPLAY.createFakePlayer`); `GlassTests`
reads light through `EnderIOServices.EXTENSIONS`, `RealWorldMigrationTests` uses vanilla's `SavedDataStorage`
constructor. NeoForge behaviour unchanged.

| Group (`@ForEachTest`) | Fabric | Not on Fabric |
| --- | --- | --- |
| machines (alloy smelter 2, capacitor bank 4, SAG mill 3, slicer 1, soul binder 1, Stirling generator 3) | 14 | |
| conduit (basic 2, break 9, bundle load 2, energy 7, fluid/item 8) | 28 | |
| content (fire crafting 5, glass 1, ingredients 1, paint 2, soul vial 1, storage 1, travel 1) | 12 | |
| migration (`WorldMigrationTests` 7, `RealWorldMigrationTests` 2) | 9 | |
| regression (issues) | 15 | |
| network.validation | 8 | |
| transfer (`TransferBridgeTests`) | | 6: tests of NeoForge's transfer API adapters; Fabric's bridges are covered by `TransferInteropGameTests` |
| AE2 (`enderio-modded-conduits`) | | excluded (no Fabric build) |

### 12.3 Teleport hook parity, feature flags, landing effects (2026-11-12)

Result: the last server-side items of 12.2 are code. `:enderio-fabric:runGametest` **112/112** (86 shared +
26 Fabric-only), `:enderio:runGameTestServer` **93/93**, `./gradlew build --max-workers=2` green. No client was launched.

#### Teleport hook: exactly NeoForge's `EntityTeleportEvent` set

Checked in NeoForge 26.3.0.102's patched sources (the callers of the `EventHooks` teleport methods). `TeleportCause`
now has one value per NeoForge subclass:

| NeoForge event (call site) | `TeleportCause` | Fabric hook (endercore-fabric) |
| --- | --- | --- |
| base event (mods) | `MOD` | `Services.EVENTS.fireEntityTeleport` |
| `EnderPearl` (`ThrownEnderpearl#onHit`, player owners only) | `ENDER_PEARL` | `ThrownEnderpearlTeleportMixin`, now at NeoForge's point (after `connection.isAcceptingMessages()`): a cancelled pearl skips the endermite roll, portal cooldown, teleport, damage and landing sound, as on NeoForge |
| `ItemConsumption` (`checkPositionAndTeleport` with a consumed stack: `TeleportRandomlyConsumeEffect`, chorus fruit eaten by players and foxes) | `ITEM_CONSUMPTION` | `TeleportRandomlyConsumeEffectMixin` marks the call, `LivingEntityTeleportMixin` fires |
| `EnderEntity` (`checkPositionAndTeleport` for endermen; `Shulker#teleportSomewhere`) | `ENDER_ENTITY` | `LivingEntityTeleportMixin`; `ShulkerTeleportMixin` (cancelled: that attempt fails and the next is tried; target: the block position's corner) |
| `TeleportCommand` (`/tp`) | `COMMAND` | `TeleportCommandMixin` |
| `SpreadPlayersCommand` (`/spreadplayers`) | `SPREAD_PLAYERS_COMMAND` | `SpreadPlayersCommandMixin` (cancelled: that entity stays, the others move) |

- `RANDOM` is gone: other `randomTeleport` callers (cats, other mods) fire nothing, as on NeoForge.
- `TeleportCause#isCommand` covers both commands; the inhibitor obelisk ignores both, as NeoForge's listener does.
- One difference is kept: the pearl target reported is vanilla's teleport position (the pearl's previous
  position); NeoForge reports and uses the pearl's current position.

Game tests (`TeleportHookGameTests`, 8; the two older teleport tests moved there):

- a pig's `randomTeleport` fires nothing;
- an enderman fires `ENDER_ENTITY` (and a cancelled one stays);
- the chorus fruit effect fires `ITEM_CONSUMPTION`;
- a shulker fires `ENDER_ENTITY` (and a cancelled one stays);
- `/tp`; `/spreadplayers` (and a cancelled one stays);
- a player's pearl with a forced endermite roll lands and spawns the endermite; the same pearl cancelled: no
  teleport, no damage, no endermite.

#### Feature flags on Fabric: real custom flags, off by default

Decision: **NeoForge's mechanism, ported**, instead of a config option or a datapack toggle.

- endercore-fabric's `FeatureFlagsMixin` adds the flags mods declare to vanilla's `main` universe right before
  `FeatureFlags.REGISTRY` is built (where NeoForge calls `FeatureFlagLoader`).
  - A mod declares its flag file in `fabric.mod.json`:
    `"custom": {"endercore:feature_flags": "META-INF/feature_flags.json"}`.
  - Same file and format as NeoForge's `featureFlags` entry, same rule (own namespace only).
  - `FabricFeatureFlags.get(id)` replaces NeoForge's `FeatureFlagRegistry#getFlag`.
- enderio-fabric: `FabricExtensions#customFeatureFlag` returns the real flags (`enderio:enderface`, `enderio:niard`;
  `enderio:farming_station` and its pack were removed on both loaders later: the block was never tied to it, and
  `RetiredFeatureFlags` drops the id from old worlds' `level.dat`, see `docs/port-26.3-notes.md` "World migration"). The blocks' `requiredFeatures` and the enderface's own check work as on
  NeoForge: unless the world enables the flag, the blocks are disabled (cannot be placed). The block items carry no
  flag on either loader (`registerSimpleBlockItem` does not copy the block's flags, unlike vanilla's
  `Items.registerBlock`), so they still show in the creative tab; a shared issue, left as is.
- The feature packs (now two) are registered again (`ResourceLoader.registerBuiltinPack`, `PackActivationType.NORMAL`,
  not enabled by default). Fabric API refuses packs without data, so the Fabric jar adds
  `data/enderio/fabric_feature_pack.txt` to each (read by nothing).

Why not a config option or a datapack toggle:

- The flag state lives in the world (`level.dat` `enabled_features`, by id). With the same ids on both loaders a
  world moves either way with its experiments; a config gate would be per installation.
- Unknown flag ids are dropped from `level.dat` on load: the old always-on Fabric state would have erased a
  NeoForge world's `enderio:*` flags on its first save.
- Blocks, items and block entities are registered on both loaders whatever the flags, so no world data is lost
  either way.

Behaviour differences left (documented, not code):

- The packs are listed under "Data Packs", not "Experiments" (Fabric API has no `PackSource.FEATURE`). As on
  NeoForge, a feature pack only takes effect when the world is created. On a dedicated server:
  `initial-enabled-packs=vanilla,enderio:enderface` (NeoForge: `mod/enderio:data/enderio/datapacks/enderface`).
- The pack ids differ (`enderio:enderface` vs `mod/enderio:data/enderio/datapacks/enderface`): a moved world logs
  "Missing data pack" for the other loader's id but keeps the flag (vanilla keeps a loaded world's
  `enabled_features` whether or not the pack is there; tested).
- Dev worlds created with the earlier always-on Fabric builds have no `enderio:*` flags, so their enderfaces and
  niards are disabled until the world is recreated (no release had that behaviour).

Game tests (`FeatureFlagGameTests`, 4). The game test server itself enables every pack and flag, so the tests use a
fresh pack repository, as a new world does:

- the flags are in the registry under NeoForge's ids;
- a new world has them off (blocks disabled; the packs are there, request their flag and are not selected);
- `initial-enabled-packs` with `enderio:enderface` enables only that flag;
- a NeoForge `level.dat` with `enderio:niard` and NeoForge's pack id keeps the flag through loading and writes it
  back.

#### Client-phase review

`addLandingEffects` is server-side: `LivingEntity#checkFallDamage` runs on the server and sends the particles.
`LivingEntityLandingEffectsMixin` wraps that `sendParticles` call with the block's override
(`FabricExtensions#landingEffects`, through `ExtensionOverride`), so a conduit facade sends its paint's particles.
Game test: `FabricGlueGameTests#landingOnAConduitBundleUsesItsLandingEffects`.

Shared fix (NeoForge too), found on the way:

- `ConduitBundleBlock#addLandingEffects` called client particle code (`ConduitBreakParticle`) for bare conduits
  from this server path, and `addRunningEffects` did the same when the server ticked a sprinting entity on a
  bundle. On a dedicated server that is a `NoClassDefFoundError`.
- Bare conduits now send no landing particles (singleplayer loses particles that were added from the server
  thread), and running effects return early on the server (the server adds no particles anyway).

The rest of the list stays client phase (see the gaps list in section 12).

### 12.4 Verification of the merged tip and compat launch tests (isolation rule 8, 2026-11-12)

Merged tip `7ad01ca1b` (review follow-ups + Fabric client pass), server side only (no client launched):

| Check | Result |
| --- | --- |
| `./gradlew build --max-workers=2` | green; unit tests enderio 783, endercore 74, endercore-fabric 77, enderio-fabric 14 (`:enderio-fabric:test`) |
| `:enderio:runGameTestServer` | 92/92 |
| `:endercore-fabric:runGametest` | 27/27 |
| `:enderio-fabric:runGametest` | 17/17 (16 Ender IO incl. `lookup_invalidation_game_tests_conduit_sees_io_config_change_without_block_update`, plus vanilla's `always_pass`) |
| `:endercore-fabric:runServer -PendercoreStopAfterStart`, `:enderio-fabric:runServer -PendercoreStopAfterStart` | each alone: starts and stops; no errors besides the first-run `server.properties` notice; enderio warns that its three feature packs cannot register in dev (known gap, section 12) |

No integration fixes were needed.

After merging the server-gaps branch (section 12.2), the server-leftovers branch (section 12.3) and the integrations branch (Fabric integrations, CC: Tweaked,
Jade, JEI, Trinkets Updated) on top (`FireCraftingCategory` now calls `ClientServices` itself, its three Fabric
`jeiSourcePatches` are gone):

| Check | Result |
| --- | --- |
| `./gradlew build --max-workers=2`, `./gradlew -p buildSrc test` | green; unit tests enderio 783, endercore 74, endercore-fabric 77, enderio-fabric 14 |
| `:enderio:runGameTestServer` | 93/93 |
| `:endercore-fabric:runGametest` | 27/27 |
| `:enderio-fabric:runGametest` | 116/116 (115 Ender IO: shared tests, Fabric-only tests incl. lookup invalidation, teleport and feature flag tests, 4 integration tests; plus `always_pass`) |
| `:enderio-fabric:runGametest -PwithIntegrations` (62 mods: JEI, Jade, CC: Tweaked, Trinkets Updated) | 116/116 |
| `:endercore-fabric:runServer`, `:enderio-fabric:runServer` with `-PendercoreStopAfterStart` | start and stop; no ERROR line, no warning from Ender IO (feature packs register again, section 12.3); this covers the shared fix for the conduit bundle's server-side landing/running effects on a real dedicated server |
| `:enderio-fabric:runCompatServer` / `runCompatGametest` / `:enderio:runCompatServer` | 0 problems each; the compat game tests 116/116 |

Compat launch tests (commands and log check: `docs/testing.md`, "Isolation checks"). The mods are in their own
configuration and source set, never in a published jar. All from the Modrinth maven; where several loaders share a
version number, the Modrinth version id is used.

| Run | Mods (besides Fabric API/NeoForge) | Result |
| --- | --- | --- |
| `:enderio-fabric:runCompatServer` (60 mods) | FCAP 26.3.1 (real `net.neoforged.*` classes), Create Fly 26.3-6.0.9-2, Lithium mc26.3-0.26.3, FerriteCore 9.0.0, Alternate Current mc26.3-1.9.0, Architectury 22.0.5, Balm 26.3.0.3 (+ Kuma API), Puzzles Lib 26.3.17, Collective 26.3.0-8.86, GeckoLib 5.5.7, TerraBlender 26.3.0.0.9, TR Energy 5.0.0 | starts and stops; **0 problems, 0 findings**: no mixin warnings or conflicts, no duplicate classes/packages, no registry clashes, no ERROR line |
| `:enderio-fabric:runCompatGametest` (61 mods) | the same | **17/17** (116/116 after the merges) game tests pass with those mods' mixins applied (hoppers, redstone, entities, levels); 0 problems |
| `:enderio:runCompatServer` (NeoForge) | AE2 26.3.1-alpha + GuideME 26.3.7-alpha (the ME conduit is active), Powah 9.0.0-alpha + Cloth Config 26.3.159, SecurityCraft v1.10.2.1-beta4, Lithium, FerriteCore, Alternate Current, Architectury, Balm, Collective, GeckoLib, TerraBlender; plus the usual dev mods JEI, Jade, CC: Tweaked, Curios, enderio-modded-conduits | starts and stops; **0 problems**; 1 finding from another mod (TerraBlender's refmap, dev only). Fixed on the way: enderio-modded-conduits used the deprecated `logoFile` (now `bannerFile`, like enderio and endercore) |

Not in the NeoForge run: Puzzles Lib 26.3.17. Its access transformer makes `BlockEntity#type` public, which NeoForge
26.3.0.102's `ReplaceFieldWithGetterAccess` coremod rejects; the server crashes in `Blocks.<clinit>` with only
Puzzles Lib and NeoForge frames in the trace (an incompatibility between those two, not with Ender IO). Create
(official), MineColonies, Porting Lib, Sinytra Connector and Mekanism have no 26.3 build for the respective loader
(Connector is declared in `breaks` anyway).

Limits: a server start loads most, but not all, mixin targets (e.g. `ExperienceOrb` and `PlayerAdvancements` are
loaded by the compat game tests or not at all), and nothing client-side is covered. Client mixins with other mods
(Sodium/Iris, section 6) need a client run.

CI: the `fabric-gametests` job runs `:enderio-fabric:runCompatServer` after the game tests (writes `eula.txt`
first) and uploads the report and log (`compat-launch-fabric`). The NeoForge compat run is not on CI yet.

### 12.5 First Fabric client runs (2026-11-12): screenshots, integrations, Sodium

Result: **the Fabric client was run for the first time** (endercore-fabric and enderio-fabric client game tests,
`runClient`, JEI/Jade/Trinkets, Sodium). Ender IO on Fabric now looks like NeoForge in every shared screenshot (all
within the 2 % reference tolerance against NeoForge's images); nine bugs were found and fixed on the way.

| Run | Result |
| --- | --- |
| `:endercore-fabric:runClientGametest` | passes: gold block from model data (level-aware model, `"type"` → `"fabric:type"` rename, render data), tinted test fluid, machine; the HUD shot shows the green layer square. The test's camera fell two blocks before the shot (fixed: barrier) |
| `:enderio-fabric:runClientGametest -PscreenshotTests=all` | 79 screenshots, passes (the 16 shared non-JEI scenarios + `fabric_models`); against NeoForge's references all 29 that have one differ by at most 1.94 % (threshold 2 %) |
| same with `-PwithIntegrations -PscreenshotTests=jei,integrations` | passes: JEI's 10 categories with the server's counts (alloy smelting 120, enchanter 108, fire crafting 2, SAG 71, slicing 5, soul binding 22, soul engine 6, tank 21, VAT 10, weather 3), transfers into alloy smelter, VAT (+max), weather obelisk and fluid tank, the four recipe click areas, 2 ghost ingredient handlers; the 12 JEI shots differ from NeoForge's by at most 0.6 % |
| same with `-PwithSodium` (Sodium mc26.3-0.9.3-beta.5) | passes (after one retry: a load timeout while another client was running); all models render; only `decoration_glass` (3.9 %) and `decoration` (2.9 %) differ from NeoForge: Sodium's smooth lighting shades the floor next to Ender IO's light-blocking glass darker (Indigo: 0.27 %) |
| `:enderio-fabric:runClient -PendercoreStopAfterStart` | starts and quits; no mixin, model or texture warnings (only FCAP's "recommends modmenu") |
| Final checkpoints | `./gradlew build --max-workers=2` and `-p buildSrc test` green; `:enderio-fabric:runGametest` 117/117 with and without `-PwithIntegrations`; `:enderio:runGameTestServer` 94/94; a verification client run matches all 79 Fabric references |

#### Bugs found and fixed

| Bug | Fix |
| --- | --- |
| Client crash at startup: `ParticleGroupRegistry` parses `ParticleRenderType#name` as an identifier (`ENDERIO_RANGE`) | shared: name `enderio:range` (NeoForge uses it as a label) |
| Enchanter and powered spawner invisible: their block models use NeoForge's `"loader": "neoforge:composite"` | endercore-fabric `FabricCompositeModel` (`endercore:composite`, Fabric `UnbakedModelDeserializer`; children by id or inline with NeoForge's root `"transform"`, `NeoForgeTransforms`) + `ModelDiscoveryMixin` (marks children as roots; vanilla only discovers parent chains) |
| The 11 Ender IO buckets failed to parse (`neoforge:fluid_container`, missing model) | endercore-fabric `FabricFluidContainerItemModel` (`endercore:fluid_container`: NeoForge's layers, mask quads built as NeoForge does; mask texture derived from vanilla's buckets). Differences: the fluid always comes from the model JSON (Ender IO only uses buckets), emissive fluids use vanilla light emission instead of NeoForge's unlit render types |
| (both) NeoForge asset keys in the Fabric jar | buildSrc `NeoForgeAssetTranslator` (in `TranslateNeoForgeDataTask`, unit tested): `loader: neoforge:composite` → `fabric:type: endercore:composite`, `neoforge:fluid_container` → `endercore:fluid_container`, the mask texture id; anything else `neoforge:` fails the build. enderio-fabric routes `src/main/resources/assets` through `translateSharedAssets`; `checkJarResources` rejects `"neoforge:` in assets |
| No filter screen opened (sneak + use, and from a conduit's filter slot): `Extended menu ... must be opened with an ExtendedMenuProvider` | shared: `AbstractFilterItem`/`RedstoneFilterItem` open through `Services.MENUS.openMenu` (no extra data); the redstone filters call their menu factory instead of `MenuType#create(int, Inventory)` (Fabric's extended types throw there). NeoForge unchanged |
| Water in tanks, tank items and gauges untinted (white) | endercore-fabric `fluidTint`: water → `0xFF3F76E4`, NeoForge's water tint without a level (vanilla's water tint source returns white there) |
| Client crash with Jade: `Data providers cannot implement IComponentProvider since Minecraft 1.21.6` | shared: split into `SoulBoundDataProvider` (server) + `SoulBoundComponentProvider` (client), same uid. **Also a NeoForge bug**, fixed independently by the NeoForge client run with the same split; the merge kept that one implementation for both loaders |
| Trinkets charm slot tooltip showed `trinkets.slot.legs.charm` | `assets/enderio_fabric/lang/en_us.json` ("Charm") |
| endercore client game test: the player fell, so the fluid check scanned the wrong region; `tr_buffer` had no blockstate | test fixes |

Test-only fixes in shared code (NeoForge harness behaviour unchanged): `Shots.openHeldItemScreen` stops sneaking
even when `use` throws (one failing scenario no longer breaks the next one's screens); `MissingTextureDetector`
requires green near zero (the big item filters' own `#FF26FF` texture was reported as a missing texture; a real
missing texture, shaded or mip-mapped, has none).

#### Harness changes (`enderio-fabric/src/clientGametest`)

- The world is NeoForge's test world: vanilla's flat-all-dimensions dimensions (`WorldPresets.createTestWorldDimensions`)
  and seed 1146, set through `TestWorldBuilder#adjustSettings` (Fabric's default plains superflat changed the horizon
  and the grass tint in every world shot).
- The player is `Dev`, as in NeoForge's run (Loom picks a random `PlayerNNN`; the default skin depends on it).
- `jei` runs on Fabric when JEI is loaded (`-PwithIntegrations`): the shared `JeiDriver`/`JeiScenario` with a Fabric
  copy of the test plugin (`jei_mod_plugin` entrypoint).
- Fabric-only scenarios: `fabric_models` (all buckets next to vanilla's, the composite blocks in the inventory and
  placed) and `integrations` (with Jade/Trinkets loaded: `fabric_jade_facade`, `fabric_jade_conduit`,
  `fabric_trinkets_inventory`, `fabric_trinkets_charm_hover`; checks the charm slot count through Trinkets' API).
- `-PwithSodium` adds Sodium to the dev client runs; `runClient -PendercoreStopAfterStart` now quits once started.

#### Integrations on the client

- JEI: see the table. Fluid amounts: the gauges in the tank, VAT and soul engine categories match NeoForge's pixel
  for pixel, i.e. `FabricJeiFluids` converts mB to droplets (1000 mB = one bucket = 81000 droplets). The order of
  recipes on some pages differs (fire crafting, VAT: recipe map order); the fire crafting 3D scene renders.
- Jade: a facade-covered bundle shows the facade's block ("Stone Bricks", Minecraft) and no conduit widgets; a bare
  bundle shows "Conduit Bundle" (Ender IO).
- Trinkets Updated: hovering the leggings slot shows the `legs` group; hovering its charm slot shows both `legs/charm`
  slots (electromagnet and travel staff in them). The CC: Tweaked client side was not checked (the server side is
  covered by its game test).

#### Screenshot references: Fabric has its own

Decision: **`enderio-fabric/src/clientGametest/references`**, compared with the shared verifier's 2 % tolerance and
rewritten with `-PupdateScreenshotReferences` (as on NeoForge), instead of comparing against NeoForge's references.

- NeoForge's screenshot run always loads JEI, so every NeoForge GUI shot has JEI's corner buttons (about 1.1 % of the
  image); Fabric's default run has no JEI.
- Fabric has shots NeoForge has no references for yet (the six scenarios written without a client run, the
  Fabric-only scenarios), and the JEI and integration shots only exist in the `-PwithIntegrations` run.
- Cross-loader parity was checked when the references were made: every Fabric image with a NeoForge counterpart
  differs from it by less than 2 % (largest: `decoration` 1.94 %, the glass row; GUIs about 1.1 %, JEI's buttons).
  To repeat the check, compare the two reference folders (both 854x480).
- Sodium is not part of the references (it shades differently next to light-blocking glass).

#### What still differs from NeoForge

- Fluid container models do not read a filled container's contents (only the JSON's fluid; Ender IO only uses
  buckets).
- The order of recipes on some JEI pages.
- Under Sodium: ambient occlusion next to Ender IO's light-blocking glass.
- Unchanged from 12.1: the capacitor bank display is culled with its block (`getRenderBoundingBox`), no neighbour face
  hiding by facades and painted blocks, level-dependent quads of non-Ender IO models inside facades and block scenes.
