package com.enderio.enderio.client;

import com.enderio.core.client.fluid.FluidModelRegistration;
import com.enderio.core.client.item.FluidBarDecorator;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.core.platform.client.HudLayer;
import com.enderio.core.platform.client.PlatformClient;
import com.enderio.core.platform.client.StandaloneModel;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIOAPI;
import com.enderio.enderio.api.conduits.model.RegisterConduitModelModifiersEvent;
import com.enderio.enderio.api.conduits.screen.RegisterConduitScreenTypesEvent;
import com.enderio.enderio.api.travel.RegisterTravelRenderersEvent;
import com.enderio.enderio.client.content.conduits.ConduitFacadeColor;
import com.enderio.enderio.client.content.conduits.ConduitHighlightEvent;
import com.enderio.enderio.client.content.conduits.ConduitProbeScrollListener;
import com.enderio.enderio.client.content.conduits.gui.ConduitScreen;
import com.enderio.enderio.client.content.conduits.gui.screen_type.ConduitScreenTypes;
import com.enderio.enderio.client.content.conduits.gui.screen_type.EnergyConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.FluidConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.ItemConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.RedstoneConduitScreenType;
import com.enderio.enderio.client.content.conduits.model.ConduitAdditionalModels;
import com.enderio.enderio.client.content.conduits.model.ConduitItemModel;
import com.enderio.enderio.client.content.conduits.model.bundle.ConduitBundleModel;
import com.enderio.enderio.client.content.conduits.model.facades.ClientFacadeVisibility;
import com.enderio.enderio.client.content.conduits.model.facades.FacadeItemModel;
import com.enderio.enderio.client.content.conduits.model.modifier.RedstoneConduitModelModifier;
import com.enderio.enderio.client.content.enderface.EnderfaceRenderer;
import com.enderio.enderio.client.content.filters.fluid.ClientEnderFluidFilterTooltip;
import com.enderio.enderio.client.content.filters.fluid.EnderFluidFilterScreen;
import com.enderio.enderio.client.content.filters.item.ClientEnderItemFilterTooltip;
import com.enderio.enderio.client.content.filters.item.ClientExistingItemFilterTooltip;
import com.enderio.enderio.client.content.filters.item.ClientLimitedItemFilterTooltip;
import com.enderio.enderio.client.content.filters.item.EnderItemFilterScreen;
import com.enderio.enderio.client.content.filters.item.LimitedItemFilterScreen;
import com.enderio.enderio.client.content.filters.redstone.RedstoneCountFilterScreen;
import com.enderio.enderio.client.content.filters.redstone.RedstoneDoubleChannelFilterScreen;
import com.enderio.enderio.client.content.filters.redstone.RedstoneTimerFilterScreen;
import com.enderio.enderio.client.content.filters.soul.ClientEnderSoulFilterTooltip;
import com.enderio.enderio.client.content.filters.soul.EnderSoulFilterScreen;
import com.enderio.enderio.client.content.fluid_tank.FluidTankContentsRenderer;
import com.enderio.enderio.client.content.glass.GlassIconDecorator;
import com.enderio.enderio.client.content.keymaps.KeymapHandler;
import com.enderio.enderio.client.content.machines.IOOverlayBlockStateModel;
import com.enderio.enderio.client.content.machines.gui.screen.AlloySmelterScreen;
import com.enderio.enderio.client.content.machines.gui.screen.AttractorObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.AversionObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.CapacitorBankScreen;
import com.enderio.enderio.client.content.machines.gui.screen.CrafterScreen;
import com.enderio.enderio.client.content.machines.gui.screen.DrainScreen;
import com.enderio.enderio.client.content.machines.gui.screen.EnchanterScreen;
import com.enderio.enderio.client.content.machines.gui.screen.FarmingStationScreen;
import com.enderio.enderio.client.content.machines.gui.screen.FluidTankScreen;
import com.enderio.enderio.client.content.machines.gui.screen.ImpulseHopperScreen;
import com.enderio.enderio.client.content.machines.gui.screen.InhibitorObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.NiardScreen;
import com.enderio.enderio.client.content.machines.gui.screen.PaintingMachineScreen;
import com.enderio.enderio.client.content.machines.gui.screen.PoweredSpawnerScreen;
import com.enderio.enderio.client.content.machines.gui.screen.RelocatorObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SagMillScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SlicerScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SoulBinderScreen;
import com.enderio.enderio.client.content.machines.gui.screen.SoulEngineScreen;
import com.enderio.enderio.client.content.machines.gui.screen.StirlingGeneratorScreen;
import com.enderio.enderio.client.content.machines.gui.screen.TravelAnchorScreen;
import com.enderio.enderio.client.content.machines.gui.screen.VacuumChestScreen;
import com.enderio.enderio.client.content.machines.gui.screen.VatScreen;
import com.enderio.enderio.client.content.machines.gui.screen.WeatherObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.WiredChargerScreen;
import com.enderio.enderio.client.content.machines.gui.screen.WirelessChargerScreen;
import com.enderio.enderio.client.content.machines.gui.screen.XPObeliskScreen;
import com.enderio.enderio.client.content.machines.gui.screen.XPVacuumScreen;
import com.enderio.enderio.client.content.machines.renderer.blockentity.CapacitorBankBER;
import com.enderio.enderio.client.content.machines.renderer.blockentity.FluidTankBER;
import com.enderio.enderio.client.content.machines.renderer.blockentity.NiardBER;
import com.enderio.enderio.client.content.machines.renderer.blockentity.ObeliskBER;
import com.enderio.enderio.client.content.misc_blocks.EnderSkullRenderer;
import com.enderio.enderio.client.content.paint.PaintedBlockColor;
import com.enderio.enderio.client.content.paint.PaintedSandRenderer;
import com.enderio.enderio.client.content.paint.model.PaintedBlockModel;
import com.enderio.enderio.client.content.paint.model.PaintedItemModel;
import com.enderio.enderio.client.content.tools.ActiveGliderRenderLayer;
import com.enderio.enderio.client.content.tools.CoordinateMenuScreen;
import com.enderio.enderio.client.content.tools.GliderModels;
import com.enderio.enderio.client.content.travel.TravelAnchorHud;
import com.enderio.enderio.client.content.travel.TravelAnchorRenderer;
import com.enderio.enderio.client.content.travel.TravelClientEventHandler;
import com.enderio.enderio.client.content.travel.TravelParticleHandler;
import com.enderio.enderio.client.content.travel.TravelTargetRendering;
import com.enderio.enderio.client.foundation.particle.RangeParticle;
import com.enderio.enderio.client.foundation.particle.RangeParticleGroup;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderState;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderer;
import com.enderio.enderio.client.foundation.tooltip.TooltipHandler;
import com.enderio.enderio.content.filters.fluid.EnderFluidFilter;
import com.enderio.enderio.content.filters.item.existing.ExistingItemFilter;
import com.enderio.enderio.content.filters.item.general.EnderItemFilter;
import com.enderio.enderio.content.filters.item.limited.LimitedItemFilter;
import com.enderio.enderio.content.filters.soul.EnderSoulFilter;
import com.enderio.enderio.content.misc_blocks.skull.EnderSkullBlock;
import com.enderio.enderio.init.EIOBlockEntities;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOConduitTypes;
import com.enderio.enderio.init.EIOEntities;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIOMenus;
import com.enderio.enderio.init.EIOParticles;
import com.enderio.enderio.init.EIOTravelTargets;
import java.util.List;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/**
 * Shared client setup: registers screens, renderers, models and client hooks through {@link ClientServices#CLIENT}.
 * Called once during mod construction on the physical client (NeoForge:
 * {@code platform.neoforge.client.NeoForgeEnderIOClient}).
 */
public final class EnderIOClient {

    private EnderIOClient() {
    }

    public static void init() {
        PlatformClient client = ClientServices.CLIENT;

        client.onClientSetup(EnderIOClient::clientSetup);
        registerClientTooltipComponents(client);
        registerScreens(client);
        registerRenderers(client);
        registerBlockTints(client);
        client.onRegisterStandaloneModels(EnderIOClient::registerStandaloneModels);
        registerItemDecorators(client);
        client.registerPlayerRenderLayer(ActiveGliderRenderLayer::new);
        client.registerAvatarRenderStateModifier((avatar, renderState) -> {
            if (avatar instanceof Player player) {
                ActiveGliderRenderLayer.extract(player, renderState);
            }
        });
        client.registerParticleProvider(EIOParticles.RANGE_PARTICLE, RangeParticle.Provider::new);
        client.registerParticleGroup(RangeParticleGroup.RENDER_TYPE, RangeParticleGroup::new);
        registerModels(client);
        client.registerPictureInPictureRenderer(BlockSceneRenderState.class, BlockSceneRenderer::new);
        client.registerModelLayer(EnderSkullRenderer.ENDER_SKULL, EnderSkullRenderer.EnderSkullModel::createMobHeadLayer);
        client.registerSkullModel(EnderSkullBlock.EIOSkulls.ENDERMAN, EnderSkullRenderer.ENDER_SKULL,
                EnderSkullRenderer.EnderSkullModel::new, EnderSkullRenderer.TEXTURE);
        client.registerHudLayer(HudLayer.Vanilla.CROSSHAIR, EnderIO.rl("anchor_hud"), TravelAnchorHud.INSTANCE);

        // Ender IO's own client API registrations (posted during client setup / model loading).
        RegisterTravelRenderersEvent.LISTENERS.addListener(EnderIOClient::registerTravelRenderers);
        RegisterConduitModelModifiersEvent.LISTENERS.addListener(EnderIOClient::registerConduitCoreModelModifiers);
        RegisterConduitScreenTypesEvent.LISTENERS.addListener(EnderIOClient::registerConduitScreenTypes);

        // Client hooks (previously @EventBusSubscriber classes).
        KeymapHandler.register();
        TooltipHandler.register();
        TravelTargetRendering.register();
        TravelParticleHandler.register();
        TravelClientEventHandler.register();
        ConduitHighlightEvent.register();
        ConduitProbeScrollListener.register();
        ConduitAdditionalModels.register();
        ClientFacadeVisibility.register();
    }

    private static void clientSetup() {
        TravelTargetRendering.init();
        ConduitScreenTypes.init();
    }

    private static void registerClientTooltipComponents(PlatformClient client) {
        client.registerTooltipComponent(EnderItemFilter.class, ClientEnderItemFilterTooltip::new);
        client.registerTooltipComponent(ExistingItemFilter.class, ClientExistingItemFilterTooltip::new);
        client.registerTooltipComponent(LimitedItemFilter.class, ClientLimitedItemFilterTooltip::new);
        client.registerTooltipComponent(EnderSoulFilter.class, ClientEnderSoulFilterTooltip::new);
        client.registerTooltipComponent(EnderFluidFilter.class, ClientEnderFluidFilterTooltip::new);
    }

    private static void registerScreens(PlatformClient client) {
        // Filter screens
        client.registerMenuScreen(EIOMenus.BASIC_ITEM_FILTER, EnderItemFilterScreen::new);
        client.registerMenuScreen(EIOMenus.ADVANCED_ITEM_FILTER, EnderItemFilterScreen::new);
        client.registerMenuScreen(EIOMenus.BIG_ITEM_FILTER, EnderItemFilterScreen::new);
        client.registerMenuScreen(EIOMenus.BIG_ADVANCED_ITEM_FILTER, EnderItemFilterScreen::new);
        client.registerMenuScreen(EIOMenus.LIMITED_ITEM_FILTER, LimitedItemFilterScreen::new);
        client.registerMenuScreen(EIOMenus.BASIC_FLUID_FILTER, EnderFluidFilterScreen::new);
        client.registerMenuScreen(EIOMenus.BASIC_SOUL_FILTER, EnderSoulFilterScreen::new);
        client.registerMenuScreen(EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER, RedstoneDoubleChannelFilterScreen::new);
        client.registerMenuScreen(EIOMenus.REDSTONE_TIMER_FILTER, RedstoneTimerFilterScreen::new);
        client.registerMenuScreen(EIOMenus.REDSTONE_COUNT_FILTER, RedstoneCountFilterScreen::new);

        // Machines
        client.registerMenuScreen(EIOMenus.ALLOY_SMELTER, AlloySmelterScreen::new);
        client.registerMenuScreen(EIOMenus.SAG_MILL, SagMillScreen::new);
        client.registerMenuScreen(EIOMenus.STIRLING_GENERATOR, StirlingGeneratorScreen::new);
        client.registerMenuScreen(EIOMenus.SLICE_N_SPLICE, SlicerScreen::new);
        client.registerMenuScreen(EIOMenus.IMPULSE_HOPPER, ImpulseHopperScreen::new);
        client.registerMenuScreen(EIOMenus.SOUL_BINDER, SoulBinderScreen::new);
        client.registerMenuScreen(EIOMenus.POWERED_SPAWNER, PoweredSpawnerScreen::new);
        client.registerMenuScreen(EIOMenus.VACUUM_CHEST, VacuumChestScreen::new);
        client.registerMenuScreen(EIOMenus.XP_VACUUM, XPVacuumScreen::new);
        client.registerMenuScreen(EIOMenus.CRAFTER, CrafterScreen::new);
        client.registerMenuScreen(EIOMenus.DRAIN, DrainScreen::new);
        client.registerMenuScreen(EIOMenus.NIARD, NiardScreen::new);
        client.registerMenuScreen(EIOMenus.WIRED_CHARGER, WiredChargerScreen::new);
        client.registerMenuScreen(EIOMenus.WIRELESS_CHARGER, WirelessChargerScreen::new);
        client.registerMenuScreen(EIOMenus.PAINTING_MACHINE, PaintingMachineScreen::new);
        client.registerMenuScreen(EIOMenus.SOUL_ENGINE, SoulEngineScreen::new);
        client.registerMenuScreen(EIOMenus.TRAVEL_ANCHOR, TravelAnchorScreen::new);
        client.registerMenuScreen(EIOMenus.XP_OBELISK, XPObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.FARMING_STATION, FarmingStationScreen::new);
        client.registerMenuScreen(EIOMenus.INHIBITOR_OBELISK, InhibitorObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.AVERSION_OBELISK, AversionObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.RELOCATOR_OBELISK, RelocatorObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.ATTRACTOR_OBELISK, AttractorObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.WEATHER_OBELISK, WeatherObeliskScreen::new);
        client.registerMenuScreen(EIOMenus.VAT, VatScreen::new);

        // Storage
        client.registerMenuScreen(EIOMenus.CAPACITOR_BANK, CapacitorBankScreen::new);
        client.registerMenuScreen(EIOMenus.FLUID_TANK, FluidTankScreen::new);

        // Misc screens
        client.registerMenuScreen(EIOMenus.COORDINATE, CoordinateMenuScreen::new);
        client.registerMenuScreen(EIOMenus.CONDUIT_MENU, ConduitScreen::new);
        client.registerMenuScreen(EIOMenus.ENCHANTER, EnchanterScreen::new);
    }

    private static void registerRenderers(PlatformClient client) {
        for (var capBank : EIOBlockEntities.CAPACITOR_BANKS.values()) {
            client.registerBlockEntityRenderer(capBank, CapacitorBankBER::new);
        }

        client.registerBlockEntityRenderer(EIOBlockEntities.NIARD, NiardBER::new);
        client.registerBlockEntityRenderer(EIOBlockEntities.XP_OBELISK, c -> new ObeliskBER(c, EIOItems.EXPERIENCE_ROD::get));
        client.registerBlockEntityRenderer(EIOBlockEntities.INHIBITOR_OBELISK, c -> new ObeliskBER(c, () -> Items.ENDER_PEARL));
        client.registerBlockEntityRenderer(EIOBlockEntities.AVERSION_OBELISK, c -> new ObeliskBER(c, EIOBlocks.ENDERMAN_HEAD::asItem));
        client.registerBlockEntityRenderer(EIOBlockEntities.RELOCATOR_OBELISK, c -> new ObeliskBER(c, () -> Items.PRISMARINE));
        client.registerBlockEntityRenderer(EIOBlockEntities.ATTRACTOR_OBELISK, c -> new ObeliskBER(c, EIOItems.ELECTROMAGNET::get));
        client.registerBlockEntityRenderer(EIOBlockEntities.WEATHER_OBELISK, c -> new ObeliskBER(c, () -> Items.FIREWORK_ROCKET));

        // TODO:  Custom model and BER for mind killer maybe?
        client.registerBlockEntityRenderer(EIOBlockEntities.MIND_KILLER, c -> new ObeliskBER(c, () -> Items.ZOMBIE_HEAD));

        client.registerBlockEntityRenderer(EIOBlockEntities.FLUID_TANK, FluidTankBER::new);
        client.registerBlockEntityRenderer(EIOBlockEntities.PRESSURIZED_FLUID_TANK, FluidTankBER::new);

        client.registerBlockEntityRenderer(EIOBlockEntities.ENDER_SKULL, EnderSkullRenderer::new);

        client.registerEntityRenderer(EIOEntities.PAINTED_SAND, PaintedSandRenderer::new);
    }

    private static void registerBlockTints(PlatformClient client) {
        client.registerBlockTintSources(ConduitFacadeColor.tintSources(), List.of(EIOBlocks.CONDUIT_BUNDLE));

        client.registerBlockTintSources(PaintedBlockColor.tintSources(), List.of(
            EIOBlocks.PAINTED_FENCE,
            EIOBlocks.PAINTED_FENCE_GATE,
            EIOBlocks.PAINTED_SAND,
            EIOBlocks.PAINTED_STAIRS,
            EIOBlocks.PAINTED_CRAFTING_TABLE,
            EIOBlocks.PAINTED_REDSTONE_BLOCK,
            EIOBlocks.PAINTED_TRAPDOOR,
            EIOBlocks.PAINTED_WOODEN_PRESSURE_PLATE,
            EIOBlocks.PAINTED_SLAB,
            EIOBlocks.PAINTED_GLOWSTONE,
            EIOBlocks.PAINTED_WALL));

        for (var glassBlocks : EIOBlocks.GLASS_BLOCKS.values()) {
            for (var entry : glassBlocks.COLORS.entrySet()) {
                // Block tint colours are ARGB in 26.x; without an alpha byte the glass is invisible.
                int color = ARGB.opaque(entry.getKey().getMapColor().col);
                client.registerBlockTintSources(List.of(state -> color), List.of(entry.getValue()));
            }
        }
        // Item tints are data driven since 26.x (glass items: "minecraft:constant" tints, painted items and facades
        // are tinted by their item models).
    }

    private static void registerStandaloneModels(StandaloneModel.Registrar registrar) {
        GliderModels.register(registrar);
        registrar.register(TravelAnchorRenderer.BACKDROP_MODEL);
    }

    private static void registerItemDecorators(PlatformClient client) {
        // Register tools
        client.registerItemDecorator(EIOItems.LEVITATION_STAFF, FluidBarDecorator.INSTANCE);

        // Register all glass blocks
        EIOBlocks.GLASS_BLOCKS.values()
                .forEach(blocks -> blocks.getAllBlocks()
                        .forEach(block -> client.registerItemDecorator(block, GlassIconDecorator.INSTANCE)));
    }

    private static void registerModels(PlatformClient client) {
        client.registerBlockStateModelType(PaintedBlockModel.ID, PaintedBlockModel.Unbaked.MAP_CODEC);
        client.registerBlockStateModelType(IOOverlayBlockStateModel.ID, IOOverlayBlockStateModel.Unbaked.MAP_CODEC);
        client.registerBlockStateModelType(ConduitBundleModel.ID, ConduitBundleModel.Unbaked.MAP_CODEC);

        client.registerItemModelType(PaintedItemModel.ID, PaintedItemModel.Unbaked.MAP_CODEC);
        client.registerItemModelType(ConduitItemModel.ID, ConduitItemModel.Unbaked.MAP_CODEC);
        client.registerItemModelType(FacadeItemModel.ID, FacadeItemModel.Unbaked.MAP_CODEC);

        // Fluids need a client FluidModel (textures, tint) in 26.x, or they render with the missing model.
        FluidModelRegistration.register(EIOFluids.FLUIDS);

        client.registerSpecialModelRenderer(EnderIO.rl("fluid_tank_contents"), FluidTankContentsRenderer.Unbaked.MAP_CODEC);
    }

    private static void registerTravelRenderers(RegisterTravelRenderersEvent event) {
        event.register(EIOTravelTargets.TRAVEL_ANCHOR_TYPE.get(), TravelAnchorRenderer::new);
        event.register(EIOTravelTargets.ENDERFACE_TYPE.get(), EnderfaceRenderer::new);
    }

    // region Conduits

    private static void registerConduitCoreModelModifiers(RegisterConduitModelModifiersEvent event) {
        event.register(EIOConduitTypes.REDSTONE.get(), RedstoneConduitModelModifier::new);
    }

    private static void registerConduitScreenTypes(RegisterConduitScreenTypesEvent event) {
        event.register(EIOConduitTypes.ENERGY.get(), new EnergyConduitScreenType());
        event.register(EIOConduitTypes.FLUID.get(), new FluidConduitScreenType());
        event.register(EIOConduitTypes.REDSTONE.get(), new RedstoneConduitScreenType());
        event.register(EIOConduitTypes.ITEM.get(), new ItemConduitScreenType());
    }

    // endregion
}
