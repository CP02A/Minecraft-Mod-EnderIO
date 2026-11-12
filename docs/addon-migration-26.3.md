# Migrating an Ender IO addon from 1.21.1 to 26.3

This page lists every change to Ender IO's API (`com.enderio.enderio.api`) and to the endercore types the API uses
between the `1.21.1` branch and the 26.3 port. It does not repeat Minecraft's or NeoForge's own changes, except where
they show up in Ender IO's signatures.

Why most of it changed: Ender IO now builds its shared code for NeoForge and Fabric. The API therefore no longer
exposes NeoForge types (capabilities, the event bus, NeoForge's transfer interfaces); it uses small loader-neutral
types from endercore (`com.enderio.core.platform`) instead. On NeoForge these map onto the same NeoForge objects as
before (same ids), so other mods that only talk to Ender IO through NeoForge capabilities see no difference.

> **Decision (2026-11-12):** these API breaks are accepted for the 26.3 release, without compatibility layers
> for the old NeoForge-style signatures. Revisit if addon authors ask for it. The cheapest option would be deprecated
> `BlockCapability` overloads and still posting the old events on the NeoForge mod bus, NeoForge only, about one
> agent session.

Quick list:

| Area | Change |
| --- | --- |
| Requirements | Minecraft 26.3, NeoForge 26.3, Java 25 |
| All | `ResourceLocation` → `Identifier`, `GuiGraphics` → `GuiGraphicsExtractor` in API signatures (vanilla renames) |
| [Capabilities](#capabilities-enderiocapabilities) | `EnderIOCapabilities.*` are `BlockLookup`/`ItemLookup` instead of `BlockCapability`/`ItemCapability` |
| [Transfer types](#transfer-interfaces) | `IItemHandler`, `IFluidHandler`, `IEnergyStorage`, `IItemHandlerModifiable` come from `com.enderio.core.common.transfer` |
| [Conduit API](#conduits) | `proxyCapability`, `exposeCapability`, `getCapability`, `getSidedCapability` take a `BlockLookup`; energy has its own `exposeEnergy()`/`proxyEnergy`; typed `getItems/getFluids/getEnergy` |
| [API events](#api-events-listeners-instead-of-the-mod-bus) | `RegisterFarmTasksEvent`, `RegisterConduitScreenTypesEvent`, `RegisterConduitModelModifiersEvent`, `RegisterTravelRenderersEvent` no longer extend `Event`; use `LISTENERS.addListener` |
| [Model modifiers](#conduit-model-modifiers) | `createConnectionQuads` lost its `RenderType`; `getModelDependencies` returns `List<Identifier>` |
| [Travel renderers](#travel-renderers) | `render(...)` → `extract(...)` returning a `Submitter` |
| [Conduit screens](#conduit-screen-types) | `renderLabels` takes a `GuiGraphicsExtractor` |
| [Integrations](#deprecated-integration-api) | `Integration#addEventListener` moved to `NeoForgeIntegration`, `IntegrationMethods` removed, `ClientIntegration#renderHangGlider` → `extractHangGlider` |
| [Souls](#souls) | `parent` field of the component soul classes is a `MutableComponentAccess`; souls carry a `data_version` |
| [Ingredients](#custom-ingredients) | Ender IO's ingredients implement endercore's `EnderIngredient`; `TYPE` is an `EnderIngredientType` |
| [Data maps](#data-maps) | `GrindingBallData.DATA_MAP_TYPE` is an `EnderDataMap` |
| [Farming](#farming) | `FarmingMachine#getPlayer()` returns `ServerPlayer` |
| [Registries](#registries) | created through `Services.REGISTRIES` (same keys; nothing to change for users) |

## Capabilities (`EnderIOCapabilities`)

All fields of `EnderIOCapabilities` are now `BlockLookup<T, C>` or `ItemLookup<T, C>` (`com.enderio.core.platform`),
created through `Services.LOOKUPS`. Ids, API types and contexts are unchanged. On NeoForge a lookup is backed by the
`BlockCapability`/`ItemCapability` with the same id, type and context; NeoForge interns capabilities, so
`BlockCapability.createSided(EnderIOAPI.rl("side_config"), SideConfig.class)` in your mod returns the very capability
Ender IO uses. NeoForge-only addons can keep their own capability constants and `RegisterCapabilitiesEvent` code.

Querying:

```java
// 1.21.1
SideConfig config = level.getCapability(EnderIOCapabilities.SIDE_CONFIG, pos, side);
ItemFilter filter = stack.getCapability(EnderIOCapabilities.ITEM_FILTER);

// 26.3
SideConfig config = EnderIOCapabilities.SIDE_CONFIG.find(level, pos, side);
ItemFilter filter = EnderIOCapabilities.ITEM_FILTER.find(stack, null);
```

Providing (loader-neutral; call during mod construction):

```java
// 1.21.1
@SubscribeEvent
static void registerCaps(RegisterCapabilitiesEvent event) {
    event.registerItem(EnderIOCapabilities.ITEM_FILTER, (stack, ctx) -> new MyFilter(stack), MY_FILTER_ITEM.get());
    event.registerBlockEntity(EnderIOCapabilities.SIDE_CONFIG, MY_BE.get(), (be, side) -> be.sideConfig(side));
}

// 26.3
EnderIOCapabilities.ITEM_FILTER.registerItems((stack, ctx) -> new MyFilter(stack), List.of(MY_FILTER_ITEM));
EnderIOCapabilities.SIDE_CONFIG.registerBlockEntity(MY_BE, (be, side) -> be.sideConfig(side));
```

(`registerItems` takes `Supplier`s, e.g. `DeferredItem`s; `registerBlockEntity` takes a `Supplier` of the block entity
type.) Cached block queries: `lookup.createCache(serverLevel, pos, context)` replaces `BlockCapabilityCache.create(...)`,
and `Services.LOOKUPS.invalidate(level, pos)` replaces `level.invalidateCapabilities(pos)`.

A third-party capability can be used wherever Ender IO's API now asks for a `BlockLookup`: create a lookup with the
capability's id and type (`Services.LOOKUPS.block(...)` for `Void` context, `sidedBlock(...)` for `Direction`).

```java
// AE2's in-world grid node host, as Ender IO's ME conduit does it
public static final BlockLookup<IInWorldGridNodeHost, @Nullable Void> IN_WORLD_GRID_NODE_HOST =
    Services.LOOKUPS.block(AECapabilities.IN_WORLD_GRID_NODE_HOST.name(), IInWorldGridNodeHost.class);
```

## Transfer interfaces

NeoForge 26 replaced `IItemHandler`/`IFluidHandler`/`IEnergyStorage` with the transactional `ResourceHandler`/
`EnergyHandler` API. Ender IO keeps simulate/execute interfaces with the old shape in endercore and adapts them to
each loader's transfer API. Every Ender IO API that took or returned a NeoForge handler now uses these:

| 1.21.1 (NeoForge) | 26.3 (endercore) |
| --- | --- |
| `net.neoforged.neoforge.items.IItemHandler` | `com.enderio.core.common.transfer.IItemHandler` |
| `net.neoforged.neoforge.items.IItemHandlerModifiable` | `com.enderio.core.common.transfer.IItemHandlerModifiable` |
| `net.neoforged.neoforge.fluids.capability.IFluidHandler` | `com.enderio.core.common.transfer.IFluidHandler` |
| `net.neoforged.neoforge.energy.IEnergyStorage` | `com.enderio.core.common.transfer.IEnergyStorage` |

Affected API: `ItemFilter`, `FluidFilter`, `ItemFilterContext`, `FilterMenuProvider`, `ConduitBundle`, the conduit
accessors below. `FluidStack` is still NeoForge's on NeoForge.

To get a handler of any block (not only through a conduit), use `Services.TRANSFER`:

```java
// 1.21.1
IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);

// 26.3 (endercore IItemHandler over NeoForge's ResourceHandler, or Fabric's Storage)
IItemHandler items = Services.TRANSFER.findItems(level, pos, side);
IFluidHandler fluids = Services.TRANSFER.findFluids(level, pos, side);
IEnergyStorage energy = Services.TRANSFER.findEnergy(level, pos, side);
// cached: Services.TRANSFER.cacheItems/cacheFluids/cacheEnergy(serverLevel, pos, side[, isValid, listener]).get()
```

Exposing your own storage goes through `Services.TRANSFER.exposeItems/exposeFluids/exposeEnergy(blockEntityType,
(be, side) -> Exposed.of(view, stateOwner))`. The state owner implements `StateSnapshotter` and must be a stable object
(the loader's transactions roll back through it); see `docs/fabric-port-plan.md` section 8, example 2.

Behaviour change: change callbacks of an exposed handler fire for transfers that another mod later rolls back.

## Conduits

### Capability access from a conduit

`ConduitCapabilityAccessor`, `ConduitNode` and `ConduitBlockConnection` take a `BlockLookup` instead of a
`BlockCapability`, and gained typed accessors for items, fluids and energy. The typed accessors always query the
neighbour from the side facing the conduit (what every caller passed before) and return endercore handlers.

```java
// 1.21.1
IItemHandler target = connection.getSidedCapability(Capabilities.ItemHandler.BLOCK);
IFluidHandler tank = node.getSidedCapability(Capabilities.FluidHandler.BLOCK, side);
IEnergyStorage energy = node.getCapability(Capabilities.EnergyStorage.BLOCK, side, side.getOpposite());
SideConfig config = node.getSidedCapability(EnderIOCapabilities.SIDE_CONFIG, side);

// 26.3
IItemHandler target = connection.getItems();
IFluidHandler tank = node.getFluids(side);
IEnergyStorage energy = node.getEnergy(side);
SideConfig config = node.getSidedCapability(EnderIOCapabilities.SIDE_CONFIG, side); // a BlockLookup now
```

### Exposing through the conduit bundle

`ConduitType.Builder#exposeCapability` takes a `BlockLookup`; `Conduit#proxyCapability` takes the lookup in the same
position. The deprecated node-only overload `proxyCapability(Level, ConduitNode, BlockCapability, C)` is removed:
override the overload with the `ConnectionReader` (its `node` is nullable, always null on the client).

```java
// 1.21.1
ConduitType.builder(MyConduit::new, MyConnectionConfig.TYPE)
    .exposeCapability(MyCapabilities.THING)
    .build();

@Override
public <T, C> T proxyCapability(Level level, ConduitNode node, BlockCapability<T, C> capability, C context) { ... }

// 26.3
ConduitType.builder(MyConduit::new, MyConnectionConfig.TYPE)
    .exposeCapability(MyLookups.THING) // Services.LOOKUPS.sidedBlock(id, Thing.class)
    .build();

@Override
public <T, C> T proxyCapability(Level level, ConnectionReader connectionReader, @Nullable ConduitNode node,
        BlockLookup<T, C> lookup, @Nullable C context) {
    if (lookup == MyLookups.THING) { ... }
    return null;
}
```

Energy is no longer a capability an addon exposes: declare it with `exposeEnergy()` and override `proxyEnergy`, which
returns the storage together with its transaction state; the platform adapts it to NeoForge's `EnergyHandler` (or
Team Reborn Energy on Fabric).

```java
// 1.21.1
.exposeCapability(Capabilities.EnergyStorage.BLOCK)

public <T, C> T proxyCapability(Level level, ConnectionReader reader, @Nullable ConduitNode node,
        BlockCapability<T, C> capability, @Nullable C context) {
    if (capability == Capabilities.EnergyStorage.BLOCK) {
        return (T) new MyConduitEnergyStorage(node);
    }
    return null;
}

// 26.3
.exposeEnergy()

@Override
public Exposed<IEnergyStorage> proxyEnergy(Level level, ConnectionReader reader, @Nullable ConduitNode node,
        @Nullable Direction side) {
    // STATELESS when the storage holds nothing itself and only forwards to other handlers.
    return Exposed.of(new MyConduitEnergyStorage(node), StateSnapshotter.STATELESS);
}
```

`ConduitType` (a record) gained the component `exposesEnergy` after `exposedCapabilities`; code that calls the
canonical constructor directly must pass it (the builder and the two-argument constructor are unchanged).

### Other conduit signatures

- `Conduit#texture()`, `ConduitModelModifier#getTexture`, `ConduitType.builder(BiFunction<Identifier, Component, T>,
  ...)`: `Identifier`.
- `Conduit#addToTooltip(TooltipContext, Consumer<Component>, TooltipFlag, DataComponentGetter)`: vanilla's
  `TooltipProvider` gained the last parameter.
- `ConduitIngredient`: see [custom ingredients](#custom-ingredients).

### Conduit model modifiers

`ConduitModelModifier#createConnectionQuads` no longer gets a `RenderType` (26.x quads carry their own layer). It is
called once per cull face and once with `facing == null` for unculled quads; return each quad for one of them only.
`getModelDependencies()` returns block model ids; fetch the baked part with `ConduitAdditionalModels.modelOf(id)`.

```java
// 1.21.1
public List<BakedQuad> createConnectionQuads(Holder<Conduit<?, ?>> conduit, @Nullable CompoundTag data,
        @Nullable Direction facing, Direction connectionDirection, RandomSource rand, @Nullable RenderType type) { ... }

public List<ModelResourceLocation> getModelDependencies() {
    return List.of(ModelResourceLocation.standalone(MyMod.rl("block/my_connector")));
}

// 26.3
public List<BakedQuad> createConnectionQuads(Holder<Conduit<?, ?>> conduit, @Nullable CompoundTag data,
        @Nullable Direction facing, Direction connectionDirection, RandomSource rand) {
    return ConduitAdditionalModels.modelOf(MY_CONNECTOR).getQuads(facing); // vanilla BlockStateModelPart
}

public List<Identifier> getModelDependencies() {
    return List.of(MY_CONNECTOR); // MyMod.rl("block/my_connector")
}
```

(`BakedQuad` is `net.minecraft.client.resources.model.geometry.BakedQuad` in 26.x.)

### Conduit screen types

`ConduitScreenType#renderLabels` and `renderScreenLabels` take vanilla's `GuiGraphicsExtractor` (26.x's replacement for
`GuiGraphics`); `drawString` is `text`, and `blit` takes a render pipeline and the texture size. `ConduitScreenHelper`
sprite parameters are `Identifier`s.

```java
// 1.21.1
protected void renderLabels(ConduitMenuDataAccess<U> data, GuiGraphics g, int x, int y, Font font, int mx, int my) {
    g.drawString(font, TITLE, x, y, 0x404040, false);
}

// 26.3 (text colours need an alpha byte in 26.x: alpha 0 is not drawn)
protected void renderLabels(ConduitMenuDataAccess<U> data, GuiGraphicsExtractor g, int x, int y, Font font, int mx, int my) {
    g.text(font, TITLE, x, y, 0xFF404040, false);
}
```

## API events: listeners instead of the mod bus

`RegisterFarmTasksEvent`, `RegisterConduitScreenTypesEvent`, `RegisterConduitModelModifiersEvent` and
`RegisterTravelRenderersEvent` are plain classes now (no `Event`, no `IModBusEvent`); `@SubscribeEvent` methods for them
are never called. Each has a static `LISTENERS` (`com.enderio.enderio.api.event.ApiEventListeners`). Add your listener
during mod construction; the three client events only on the physical client. Ender IO posts each event at the same
point as before (farm tasks: first use; screen types and travel renderers: client setup; model modifiers: every model
load). Listeners run in the order they were added, i.e. mod construction order.

```java
// 1.21.1
@EventBusSubscriber(modid = MyAddon.MODID, bus = EventBusSubscriber.Bus.MOD)
public class MyAddonEvents {
    @SubscribeEvent
    public static void farmTasks(RegisterFarmTasksEvent event) {
        event.register(FarmTaskType.HARVEST, MY_TASK);
    }
}

@EventBusSubscriber(modid = MyAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MyAddonClientEvents {
    @SubscribeEvent
    public static void screens(RegisterConduitScreenTypesEvent event) { event.register(MY_TYPE.get(), new MyScreenType()); }
    @SubscribeEvent
    public static void modifiers(RegisterConduitModelModifiersEvent event) { event.register(MY_TYPE.get(), MyModifier::new); }
    @SubscribeEvent
    public static void travel(RegisterTravelRenderersEvent event) { event.register(MY_TARGET_TYPE.get(), MyTravelRenderer::new); }
}

// 26.3: mod constructor
public MyAddon(IEventBus modEventBus, Dist dist) {
    RegisterFarmTasksEvent.LISTENERS.addListener(event -> event.register(FarmTaskType.HARVEST, MY_TASK));

    if (dist.isClient()) {
        MyAddonClient.init(); // separate class, so the server never loads client classes
    }
}

public final class MyAddonClient {
    public static void init() {
        RegisterConduitScreenTypesEvent.LISTENERS.addListener(e -> e.register(MY_TYPE.get(), new MyScreenType()));
        RegisterConduitModelModifiersEvent.LISTENERS.addListener(e -> e.register(MY_TYPE.get(), MyModifier::new));
        RegisterTravelRenderersEvent.LISTENERS.addListener(e -> e.register(MY_TARGET_TYPE.get(), MyTravelRenderer::new));
    }
}
```

## Travel renderers

`TravelRenderer` follows 26.x's extract/submit split: `extract` runs on the main thread with level access and returns
a `Submitter` that only uses captured values (or `null` to draw nothing). The level renderer argument is gone.

```java
// 1.21.1
public class MyTravelRenderer implements TravelRenderer<MyTarget> {
    public void render(MyTarget target, LevelRenderer levelRenderer, PoseStack poseStack, double distanceSquared,
            boolean active, float partialTick) {
        // draw with a MultiBufferSource ...
    }
}

// 26.3
public class MyTravelRenderer implements TravelRenderer<MyTarget> {
    public @Nullable Submitter extract(MyTarget target, ClientLevel level, Camera camera, double distanceSquared,
            boolean active, float partialTick) {
        var name = target.name(); // read everything here
        return (poseStack, collector, cameraState) -> {
            // submit geometry through the SubmitNodeCollector, e.g. collector.submitCustomGeometry(...)
        };
    }
}
```

## Deprecated integration API

The `api.integration` package stays deprecated for removal. Changes:

- `Integration#addEventListener(IEventBus, IEventBus)` is gone from the shared interface. NeoForge integrations that
  listen to events implement `com.enderio.enderio.platform.neoforge.NeoForgeIntegration` and are registered with
  `NeoForgeIntegrations.wrapper(modid, supplier, modEventBus)`.
- `IntegrationManager.wrapper(modid, supplier, modEventBus)` and `new IntegrationWrapper(modid, supplier, modEventBus)`
  lost the bus parameter.
- `IntegrationMethods` (unused) is removed, including `createData(GatherDataEvent)`.
- `ClientIntegration#renderHangGlider(PoseStack, MultiBufferSource, int, int, AbstractClientPlayer, float)` is replaced
  by `extractHangGlider(Player, float)` returning a `HangGliderSubmitter` (called while the player's render state is
  extracted; the submitter gets a pose already rotated for gliding).

```java
// 1.21.1
public class MyIntegration implements Integration {
    @Override
    public void addEventListener(IEventBus modEventBus, IEventBus forgeEventBus) {
        forgeEventBus.addListener(this::onSomething);
    }
}
IntegrationWrapper<MyIntegration> wrapper = IntegrationManager.wrapper("othermod", () -> MyIntegration::new, modEventBus);

// 26.3 (NeoForge)
public class MyIntegration implements NeoForgeIntegration {
    @Override
    public void addEventListener(IEventBus modEventBus, IEventBus forgeEventBus) {
        forgeEventBus.addListener(this::onSomething);
    }
}
IntegrationWrapper<MyIntegration> wrapper = NeoForgeIntegrations.wrapper("othermod", () -> MyIntegration::new, modEventBus);

// 26.3, integrations without event listeners (any loader)
IntegrationWrapper<MyIntegration> wrapper = IntegrationManager.wrapper("othermod", () -> MyIntegration::new);
```

```java
// 1.21.1
public void renderHangGlider(PoseStack poseStack, MultiBufferSource buffer, int light, int overlay,
        AbstractClientPlayer player, float partialTick) { ... }

// 26.3
public @Nullable HangGliderSubmitter extractHangGlider(Player player, float partialTick) {
    var glider = findGlider(player); // read player state here
    return (poseStack, collector, light, overlay) -> { /* submit the glider model */ };
}
```

## Souls

- `ComponentSoulBindable`, `ReadOnlyComponentSoulBindable` and `SingleComponentSoulHandler`: the protected `parent`
  field (and the constructor parameter) changed from NeoForge's `MutableDataComponentHolder` to
  `com.enderio.enderio.api.MutableComponentAccess`. New `(ItemStack, DataComponentType<Soul>)` constructors keep
  `new ComponentSoulBindable(stack, MY_SOUL)` compiling. Subclasses that read `parent` use the same `get`/`set`
  methods.

  ```java
  // 1.21.1
  public MySoulBindable(MutableDataComponentHolder parent) { super(parent, MyComponents.SOUL.get()); }

  // 26.3
  public MySoulBindable(ItemStack stack) { super(stack, MyComponents.SOUL.get()); }
  // or: super(MutableComponentAccess.of(stack), MyComponents.SOUL.get())
  ```

- `Soul`'s codec writes a `data_version` field; souls without one (saved on 1.21.1) have their entity data run through
  vanilla's DataFixer when loaded. `Soul.of(Identifier)` and `entityTypeId()` use `Identifier`.
- `SoulBoundUtils` uses `EnderIOCapabilities.SOUL_BINDABLE_ITEM.find(stack, null)`; register your soul-bindable items
  as shown under [capabilities](#capabilities-enderiocapabilities).

## Custom ingredients

`ConduitIngredient`, `AnySoulBindableIngredient`, `EmptySoulBindableIngredient` and `FilledSoulStorageIngredient`
implement endercore's `com.enderio.core.common.recipes.EnderIngredient` instead of NeoForge's `ICustomIngredient`.
`TYPE` is an `EnderIngredientType` (same id, codec and JSON). `of(...)`/`toVanilla()` are unchanged.

```java
// 1.21.1
IngredientType<?> type = ingredient.getType();
if (vanillaIngredient.getCustomIngredient() instanceof ConduitIngredient conduit) { ... }

// 26.3
EnderIngredientType<?> type = ingredient.type();
if (Services.INGREDIENTS.unwrap(vanillaIngredient) instanceof ConduitIngredient conduit) { ... }
```

`getItems()` is no longer an override; ingredients expose `items()` (item holders) and `display()` (26.x
`SlotDisplay`). Recipe JSON for sized ingredients changed with 26.x (`NESTED_CODEC`): data packs that add Ender IO
machine recipes must be regenerated or rewritten.

## Data maps

`GrindingBallData.DATA_MAP_TYPE` is an `EnderDataMap<Item, GrindingBallData>` (`Services.DATA_MAPS`; same id
`enderio:grinding_ball`, same JSON):

```java
// 1.21.1
GrindingBallData data = stack.getItemHolder().getData(GrindingBallData.DATA_MAP_TYPE);

// 26.3
GrindingBallData data = GrindingBallData.DATA_MAP_TYPE.get(stack.typeHolder());
```

## Farming

`FarmingMachine#getPlayer()` returns a `ServerPlayer` (the fake player is created through
`Services.GAMEPLAY.createFakePlayer`). Code that only used it as a player is unaffected.

## Registries

`EnderIORegistries` creates its registries with `Services.REGISTRIES.createRegistry(key, true)` instead of NeoForge's
`RegistryBuilder`. Keys, sync and contents are unchanged; `DeferredRegister.create(EnderIORegistries.Keys.CONDUIT_TYPE,
MODID)` keeps working.

## New API

- `com.enderio.enderio.api.MutableComponentAccess`: read/write data components of an `ItemStack` without NeoForge's
  `MutableDataComponentHolder`.
- `com.enderio.enderio.api.event.ApiEventListeners`: the listener lists above.
- `Conduit#proxyEnergy`, `ConduitType.Builder#exposeEnergy` (`@ApiStatus.AvailableSince("8.3.0")`).
- `ConduitCapabilityAccessor#getItems/getFluids/getEnergy`, `ConduitBlockConnection#getItems/getFluids/getEnergy`.
- endercore: `Services.LOOKUPS`, `Services.TRANSFER`, `Services.DATA_MAPS`, `Services.INGREDIENTS`, `Services.PLATFORM`
  (`isModLoaded`), and the other platform services (`com.enderio.core.platform.Services`).

## The `enderio-modded-conduits` addon

Not API, but if you copied its structure: `ConduitCommonModule#buildConduitConditions` is gone (conditions are passed
to `BootstrapContext#register(key, value, conditions...)`), and `buildRecipes(RecipeOutput)` reads registries through
`recipeOutput.lookup(...)`. The Mekanism and Refined Storage modules are not compiled for 26.3 (no 26.3 builds of
those mods yet); see `docs/re-enabling-mekanism-rs-conduits.md`.

Conduits of an addon that is not installed are no longer dropped from bundles (and no longer fail the bundle): they
are kept as hidden conduits and come back when the addon registers them again
(`ConduitBundleBlockEntity#getHiddenConduitCount`). Keep your conduit ids, connection config types and their codecs
stable, or old hidden data cannot be read back.
