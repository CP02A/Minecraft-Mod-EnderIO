# Fabric port plan (Ender IO 26.3)

Status: design and build-tool groundwork only. Nothing is moved and no Fabric project exists yet. Read together with
`porting/PORT_STATUS.md` (NeoForge 26.3 port), `docs/Isolation-rules.md` (the eight isolation rules) and
`docs/testing.md`.

Versions: Minecraft 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.166.0+26.3, Loom 1.20.0-alpha.23,
MDG 2.0.148. 26.x is unobfuscated, so there is no Parchment, no intermediary remapping and no refmaps.

## 1. Decision: MultiLoader layout + a narrow import-rewrite shim

Two plans pulled in different directions:

- `PORT_STATUS.md` agreed on a **MultiLoader-Template layout**: `common` (vanilla) + `neoforge` + `fabric`, with all
  loader calls behind platform services.
- `Isolation-rules.md` rule 1 describes a **shim**: shared source keeps its `net.neoforged.*` imports, and the Fabric
  build copies it and rewrites them to a mod-specific shim package.

**Recommendation: a hybrid.** Use the MultiLoader layout, with platform services and loader modules for everything
that has behaviour. Use import rewriting only for a short allow-list of NeoForge *value types and thin facades*. On
Fabric these are cheap to write, they hold no hooks, and they are used everywhere. The numbers below explain why.

### Survey: NeoForge API use (port/26.3 at 5c32585e9)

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
| Integrations | per loader | JEI has Fabric builds (same plugin, Fabric entry point). Jade has a Fabric build. Check Curios against Trinkets/Accessories. CC: Tweaked has a Fabric build. `enderio-modded-conduits` stays NeoForge only at first. |

### Shim allow-list (starting set)

Rewritten: `net.neoforged.api.distmarker`, `net.neoforged.fml.LogicalSide`, `net.neoforged.fml.util.thread.EffectiveSide`,
`net.neoforged.neoforge.registries.{DeferredRegister,DeferredHolder,DeferredItem,DeferredBlock}`,
`net.neoforged.neoforge.fluids.{FluidStack,SimpleFluidContent}`, `net.neoforged.neoforge.fluids.crafting`,
`net.neoforged.neoforge.common.Tags`, `net.neoforged.neoforge.common.util.Lazy`,
`net.neoforged.neoforge.common.crafting.SizedIngredient`, `net.neoforged.neoforge.network.handling.IPayloadContext`,
`net.neoforged.neoforge.network.PacketDistributor`, `net.neoforged.neoforge.client.network.ClientPacketDistributor`.

Passed through unchanged (provided by Forge Config API Port): `net.neoforged.neoforge.common.ModConfigSpec`,
`net.neoforged.fml.config`.

Adding an entry needs a reason: it must be a value type or a thin facade with no hooks into vanilla.

## 3. Isolation rules: how each is enforced

| Rule | Enforcement | Status |
| --- | --- | --- |
| 1. Mod-specific shim package | `RewriteShimImportsTask` (buildSrc) rewrites `net.neoforged.X` to `com.enderio.core.shim.neoforged.X` for allow-listed names only and fails on everything else. `checkJarPackages` on the Fabric jars fails on any class in `net.neoforged.*`. | Task + unit tests done; trial run on real sources done. |
| 2. Relocate bundled libraries | GraphLib3 is Jar-in-Jar on NeoForge. On Fabric it is shaded and relocated to `com.enderio.enderio.shadow.graph3` (Shadow plugin `relocate`), so `checkJarPackages` passes without an exception. Team Reborn Energy is a mod with its own id, so it goes in as a nested jar via Loom `include`, which rule 8 allows. FCAP is a dependency, not bundled. | Plan. |
| 3. No shared registry names | The shim registers nothing by default. If it ever must, use the `endercore_shim:` namespace through one helper that asserts the namespace. A Fabric game test `RegistryNamespaceTest` lists every registry entry and fails if `enderio`/`endercore` added one in `minecraft`, `c`, `neoforge`, `forge` or `fabric`. The Fabric jar excludes `data/neoforge/**`, and a jar resource check (extend `CheckJarPackagesTask` with `forbiddenResources`) fails if any is left. | Plan. |
| 4. Injected interfaces / added members | `CheckInjectedInterfacesTask` (buildSrc) reads `fabric.mod.json` (`loom:injected_interfaces`, mixin configs) and the class files. It fails if a member added to a foreign class has no `enderio$` prefix and is not in `allowedMembers`, if a mixin field is not `@Unique`, or if a member clashes with one added by a reference jar (Fabric API bundle with its nested jars, Porting Lib, FCAP, other shims). Wired into the Fabric projects' `check` from their first commit. | Task skeleton + unit tests done. |
| 5. Unobtrusive mixins | The same task fails on `@Overwrite`. Review rule: `@Inject`/`@ModifyExpressionValue`/`@WrapOperation` over `@Redirect`. Mixin config, class tweaker and nested jar ids are named `enderio`/`endercore` (no refmaps on 26.x). Next step: a `@Redirect` warning in the same task. | `@Overwrite` check done. |
| 6. Standard Fabric APIs | Transfer API, Team Reborn Energy, `c:` tags (see section 2). Bridge game tests in both directions, as the matrix in `docs/testing.md`. | Plan. |
| 7. Declared incompatibilities | `fabric.mod.json` gets `"breaks": { "connector": "*" }` (Sinytra Connector: the NeoForge build should be used there). A unit test in the Fabric project parses the generated `fabric.mod.json` and asserts the entry. | Plan. |
| 8. Verify | `checkJarPackages` for the Fabric jars (allowed: `com.enderio.core` incl. shim, `com.enderio.enderio`). A `runCompatGameTestServer` run launches with Fabric API, FCAP, TR Energy and at least one mod that ships its own NeoForge-style shim on Fabric (for example Create Fabric with Porting Lib; MineColonies if it has a Fabric 26.3 build), and runs the bridge tests. | Package check exists; launch test planned. |

## 4. Phases, effort and order

Effort is in agent-sessions (one focused session with a verifiable result). Gates are what must be true before a phase
starts, so the Fabric work never blocks or conflicts with the NeoForge stabilisation.

| # | Phase | Gate | Effort | Verifiable result |
| --- | --- | --- | --- | --- |
| 0 | Groundwork: this plan, `RewriteShimImportsTask`, `CheckInjectedInterfacesTask` | none | done | buildSrc unit tests (12) |
| 0b | Check dependency availability for 26.3: Fabric API modules (transfer, model loading, client gametest), Team Reborn Energy, Forge Config API Port, Fabric JEI/Jade/CC:T | none | 0.25 | Versions in `libs.versions.toml` (commented out) |
| 1 | Platform service scaffolding in **new files only**: `com.enderio.core.platform` interfaces + NeoForge impls (`isModLoaded`, environment, config registration, menu type/open helper, capability registrar, attachments accessor). New code uses them; old code stays. | none (new files) | 1 | `:endercore:check` green |
| 2 | NeoForge stabilisation (main track, other agents) | — | — | enderio compiles fully, datagen run, game tests + screenshot tests green |
| 3 | Decouple shared code, area by area, small PRs in files nobody is editing. Progress metric: unshimmed-reference count from `RewriteShimImportsTask` (`failOnViolation=false`), now endercore 21 / enderio 185 files. | Phase 2 done for the touched package | 6–8 | metric goes to 0 for non-client code; NeoForge game tests stay green |
| | 3a events: hooks + NeoForge subscribers (85 files) | | 3 | |
| | 3b capabilities: `TransferAdapters.find*` + registrar (56 files) | | 2 | |
| | 3c attachments, data maps, ModList/FML, menus, custom ingredients, fluids | | 1.5 | |
| | 3d datagen: `fabric:load_conditions`, no `neoforge:composite` in shared models | | 0.5 | |
| 4 | Restructure into common/neoforge/fabric (git mv in one freeze window, history kept) + `checkCommonImports` in `check` | Phase 3 non-client done, all agent branches merged, short freeze agreed | 1.5 | NeoForge build/tests identical before and after |
| 5 | Fabric bootstrap: Loom projects, `fabric.mod.json` (`breaks`), shim v1, rewrite wired, `checkJarPackages` + `checkInjectedInterfaces` in `check`; endercore-fabric launches | Phase 4 | 2 | `:endercore:fabric:check`, `runServer` boots |
| 6 | Fabric common implementations: registries, networking, menus, config, attachments, data maps, loot, ingredients | Phase 5 | 3 | Fabric server boots with enderio, recipes load |
| 7 | Transfer bridges (Transfer API items/fluids, TR Energy) + bridge game tests both directions | Phase 6 | 2.5 | test matrix from `docs/testing.md` passes |
| 8 | Event hooks on Fabric (Fabric API events + prefixed mixins) and server game tests ported | Phase 6 | 3 | all shared server game tests pass on Fabric |
| 9 | Fabric client: model loading (conduits, painted, facades), BE renderers, screens, HUD, keys, particles, fluids, item decorations | Phase 8 + NeoForge client rewrite done | 4–5 | client game test screenshots pass (same checks as NeoForge) |
| 10 | Integrations on Fabric (JEI, Jade, CC:T; others as available) | Phase 9 | 1.5 | JEI categories open in client test |
| 11 | Compat/launch tests (rule 8), CI jobs for Fabric, release packaging | Phase 10 | 1 | CI green, compat launch passes |

**Total for Fabric after the NeoForge port: about 26–30 agent-sessions** (phases 1 and 3–11). Phase 3 (6–8) also
helps the NeoForge build, because it separates hooks from logic. The client (phase 9) has the widest range, because
it depends on how much of the NeoForge client rewrite lands on vanilla 26.x model APIs.

### Order and non-blocking rules

1. Now: phases 0, 0b and 1 only. They add files and touch no existing source, so they do not conflict with the
   client-rewrite and modded-conduits agents.
2. Phase 3 runs package by package after that package is stable on NeoForge (common/server code first, client
   last). Each PR keeps the NeoForge game tests green and lowers the unshimmed count. Never edit a file another agent
   has open; coordinate through `PORT_STATUS.md`.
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

Neither task is registered in any project yet; the usage snippets are in their KDoc.
