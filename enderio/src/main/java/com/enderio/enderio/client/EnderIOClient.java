package com.enderio.enderio.client;

import net.minecraft.util.ARGB;
import com.enderio.core.client.fluid.FluidModelRegistration;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import com.enderio.core.client.item.FluidBarDecorator;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIOAPI;
import com.enderio.enderio.api.conduits.model.RegisterConduitModelModifiersEvent;
import com.enderio.enderio.api.conduits.screen.RegisterConduitScreenTypesEvent;
import com.enderio.enderio.api.travel.RegisterTravelRenderersEvent;
import com.enderio.enderio.client.content.conduits.ConduitBundleExtension;
import com.enderio.enderio.client.content.conduits.ConduitFacadeColor;
import com.enderio.enderio.client.content.conduits.gui.ConduitScreen;
import com.enderio.enderio.client.content.conduits.gui.screen_type.ConduitScreenTypes;
import com.enderio.enderio.client.content.conduits.gui.screen_type.EnergyConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.FluidConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.ItemConduitScreenType;
import com.enderio.enderio.client.content.conduits.gui.screen_type.RedstoneConduitScreenType;
import com.enderio.enderio.client.content.conduits.model.modifier.RedstoneConduitModelModifier;
import com.enderio.enderio.client.content.enderface.EnderfaceRenderer;
import com.enderio.enderio.client.content.filters.fluid.ClientEnderFluidFilterTooltip;
import com.enderio.enderio.client.content.filters.fluid.EnderFluidFilterScreen;
import com.enderio.enderio.client.content.filters.item.EnderItemFilterScreen;
import com.enderio.enderio.client.content.filters.item.LimitedItemFilterScreen;
import com.enderio.enderio.client.content.filters.soul.EnderSoulFilterScreen;
import com.enderio.enderio.client.content.filters.item.ClientEnderItemFilterTooltip;
import com.enderio.enderio.client.content.filters.item.ClientExistingItemFilterTooltip;
import com.enderio.enderio.client.content.filters.item.ClientLimitedItemFilterTooltip;
import com.enderio.enderio.client.content.filters.redstone.RedstoneCountFilterScreen;
import com.enderio.enderio.client.content.filters.redstone.RedstoneDoubleChannelFilterScreen;
import com.enderio.enderio.client.content.filters.redstone.RedstoneTimerFilterScreen;
import com.enderio.enderio.client.content.filters.soul.ClientEnderSoulFilterTooltip;
import com.enderio.enderio.client.content.glass.GlassIconDecorator;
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
import com.enderio.enderio.client.content.tools.ActiveGliderRenderLayer;
import com.enderio.enderio.client.content.tools.CoordinateMenuScreen;
import com.enderio.enderio.client.content.travel.TravelAnchorHud;
import com.enderio.enderio.client.content.travel.TravelAnchorRenderer;
import com.enderio.enderio.client.content.travel.TravelTargetRendering;
import com.enderio.enderio.client.foundation.particle.RangeParticle;
import com.enderio.enderio.client.foundation.particle.RangeParticleGroup;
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
import com.enderio.enderio.init.EIOItems;
import com.enderio.enderio.init.EIOFluids;
import com.enderio.enderio.init.EIOMenus;
import com.enderio.enderio.init.EIOParticles;
import com.enderio.enderio.init.EIOTravelTargets;
import com.enderio.enderio.client.content.conduits.model.ConduitItemModel;
import com.enderio.enderio.client.content.conduits.model.bundle.ConduitBundleModel;
import com.enderio.enderio.client.content.conduits.model.facades.FacadeItemModel;
import com.enderio.enderio.client.content.fluid_tank.FluidTankContentsRenderer;
import com.enderio.enderio.client.content.machines.IOOverlayBlockStateModel;
import com.enderio.enderio.client.content.paint.model.PaintedBlockModel;
import com.enderio.enderio.client.content.paint.model.PaintedItemModel;
import com.enderio.enderio.client.content.tools.GliderModels;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderState;
import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderer;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleGroupsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;


@EventBusSubscriber(value = Dist.CLIENT)
@Mod(value = EnderIO.MOD_ID, dist = Dist.CLIENT)
public class EnderIOClient {


    public EnderIOClient(ModContainer modContainer) {
        // TODO: Re-enable after config rework.
//        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        TravelTargetRendering.init();
        ConduitScreenTypes.init();

    }

    @SubscribeEvent
    public static void registerClientTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(EnderItemFilter.class, ClientEnderItemFilterTooltip::new);
        event.register(ExistingItemFilter.class, ClientExistingItemFilterTooltip::new);
        event.register(LimitedItemFilter.class, ClientLimitedItemFilterTooltip::new);
        event.register(EnderSoulFilter.class, ClientEnderSoulFilterTooltip::new);
        event.register(EnderFluidFilter.class, ClientEnderFluidFilterTooltip::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        // Filter screens
        event.register(EIOMenus.BASIC_ITEM_FILTER.get(), EnderItemFilterScreen::new);
        event.register(EIOMenus.ADVANCED_ITEM_FILTER.get(), EnderItemFilterScreen::new);
        event.register(EIOMenus.BIG_ITEM_FILTER.get(), EnderItemFilterScreen::new);
        event.register(EIOMenus.BIG_ADVANCED_ITEM_FILTER.get(), EnderItemFilterScreen::new);
        event.register(EIOMenus.LIMITED_ITEM_FILTER.get(), LimitedItemFilterScreen::new);
        event.register(EIOMenus.BASIC_FLUID_FILTER.get(), EnderFluidFilterScreen::new);
        event.register(EIOMenus.BASIC_SOUL_FILTER.get(), EnderSoulFilterScreen::new);
        event.register(EIOMenus.REDSTONE_DOUBLE_CHANNEL_FILTER.get(), RedstoneDoubleChannelFilterScreen::new);
        event.register(EIOMenus.REDSTONE_TIMER_FILTER.get(), RedstoneTimerFilterScreen::new);
        event.register(EIOMenus.REDSTONE_COUNT_FILTER.get(), RedstoneCountFilterScreen::new);

        // Machines
        event.register(EIOMenus.ALLOY_SMELTER.get(), AlloySmelterScreen::new);
        event.register(EIOMenus.SAG_MILL.get(), SagMillScreen::new);
        event.register(EIOMenus.STIRLING_GENERATOR.get(), StirlingGeneratorScreen::new);
        event.register(EIOMenus.SLICE_N_SPLICE.get(), SlicerScreen::new);
        event.register(EIOMenus.IMPULSE_HOPPER.get(), ImpulseHopperScreen::new);
        event.register(EIOMenus.SOUL_BINDER.get(), SoulBinderScreen::new);
        event.register(EIOMenus.POWERED_SPAWNER.get(), PoweredSpawnerScreen::new);
        event.register(EIOMenus.VACUUM_CHEST.get(), VacuumChestScreen::new);
        event.register(EIOMenus.XP_VACUUM.get(), XPVacuumScreen::new);
        event.register(EIOMenus.CRAFTER.get(), CrafterScreen::new);
        event.register(EIOMenus.DRAIN.get(), DrainScreen::new);
        event.register(EIOMenus.NIARD.get(), NiardScreen::new);
        event.register(EIOMenus.WIRED_CHARGER.get(), WiredChargerScreen::new);
        event.register(EIOMenus.WIRELESS_CHARGER.get(), WirelessChargerScreen::new);
        event.register(EIOMenus.PAINTING_MACHINE.get(), PaintingMachineScreen::new);
        event.register(EIOMenus.SOUL_ENGINE.get(), SoulEngineScreen::new);
        event.register(EIOMenus.TRAVEL_ANCHOR.get(), TravelAnchorScreen::new);
        event.register(EIOMenus.XP_OBELISK.get(), XPObeliskScreen::new);
        event.register(EIOMenus.FARMING_STATION.get(), FarmingStationScreen::new);
        event.register(EIOMenus.INHIBITOR_OBELISK.get(), InhibitorObeliskScreen::new);
        event.register(EIOMenus.AVERSION_OBELISK.get(), AversionObeliskScreen::new);
        event.register(EIOMenus.RELOCATOR_OBELISK.get(), RelocatorObeliskScreen::new);
        event.register(EIOMenus.ATTRACTOR_OBELISK.get(), AttractorObeliskScreen::new);
        event.register(EIOMenus.WEATHER_OBELISK.get(), WeatherObeliskScreen::new);
        event.register(EIOMenus.VAT.get(), VatScreen::new);

        // Storage
        event.register(EIOMenus.CAPACITOR_BANK.get(), CapacitorBankScreen::new);
        event.register(EIOMenus.FLUID_TANK.get(), FluidTankScreen::new);

        // Misc screens
        event.register(EIOMenus.COORDINATE.get(), CoordinateMenuScreen::new);
        event.register(EIOMenus.CONDUIT_MENU.get(), ConduitScreen::new);
        event.register(EIOMenus.ENCHANTER.get(), EnchanterScreen::new);
    }

    @SubscribeEvent
    public static void modelRenderer(EntityRenderersEvent.RegisterRenderers event) {
        for (var capBank : EIOBlockEntities.CAPACITOR_BANKS.values()) {
            event.registerBlockEntityRenderer(capBank.get(), CapacitorBankBER::new);
        }

        event.registerBlockEntityRenderer(EIOBlockEntities.NIARD.get(), NiardBER::new);
        event.registerBlockEntityRenderer(EIOBlockEntities.XP_OBELISK.get(), c -> new ObeliskBER(c, EIOItems.EXPERIENCE_ROD::get));
        event.registerBlockEntityRenderer(EIOBlockEntities.INHIBITOR_OBELISK.get(), c -> new ObeliskBER(c, () -> Items.ENDER_PEARL));
        event.registerBlockEntityRenderer(EIOBlockEntities.AVERSION_OBELISK.get(), c -> new ObeliskBER(c, EIOBlocks.ENDERMAN_HEAD::asItem));
        event.registerBlockEntityRenderer(EIOBlockEntities.RELOCATOR_OBELISK.get(), c -> new ObeliskBER(c, () -> Items.PRISMARINE));
        event.registerBlockEntityRenderer(EIOBlockEntities.ATTRACTOR_OBELISK.get(), c -> new ObeliskBER(c, EIOItems.ELECTROMAGNET::get));
        event.registerBlockEntityRenderer(EIOBlockEntities.WEATHER_OBELISK.get(), c -> new ObeliskBER(c, () -> Items.FIREWORK_ROCKET));

        // TODO:  Custom model and BER for mind killer maybe?
        event.registerBlockEntityRenderer(EIOBlockEntities.MIND_KILLER.get(), c -> new ObeliskBER(c, () -> Items.ZOMBIE_HEAD));

        event.registerBlockEntityRenderer(EIOBlockEntities.FLUID_TANK.get(), FluidTankBER::new);
        event.registerBlockEntityRenderer(EIOBlockEntities.PRESSURIZED_FLUID_TANK.get(), FluidTankBER::new);

        event.registerBlockEntityRenderer(EIOBlockEntities.ENDER_SKULL.get(), EnderSkullRenderer::new);

        event.registerEntityRenderer(EIOEntities.PAINTED_SAND.get(), PaintedSandRenderer::new);
    }

    @SubscribeEvent
    public static void registerBlockTints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(ConduitFacadeColor.tintSources(), EIOBlocks.CONDUIT_BUNDLE.get());

        event.register(PaintedBlockColor.tintSources(),
            EIOBlocks.PAINTED_FENCE.get(),
            EIOBlocks.PAINTED_FENCE_GATE.get(),
            EIOBlocks.PAINTED_SAND.get(),
            EIOBlocks.PAINTED_STAIRS.get(),
            EIOBlocks.PAINTED_CRAFTING_TABLE.get(),
            EIOBlocks.PAINTED_REDSTONE_BLOCK.get(),
            EIOBlocks.PAINTED_TRAPDOOR.get(),
            EIOBlocks.PAINTED_WOODEN_PRESSURE_PLATE.get(),
            EIOBlocks.PAINTED_SLAB.get(),
            EIOBlocks.PAINTED_GLOWSTONE.get(),
            EIOBlocks.PAINTED_WALL.get());

        for (var glassBlocks : EIOBlocks.GLASS_BLOCKS.values()) {
            for (var entry : glassBlocks.COLORS.entrySet()) {
                // Block tint colours are ARGB in 26.x; without an alpha byte the glass is invisible.
                int color = ARGB.opaque(entry.getKey().getMapColor().col);
                event.register(List.of(state -> color), entry.getValue().get());
            }
        }
        // Item tints are data driven since 26.x (glass items: "minecraft:constant" tints, painted items and facades
        // are tinted by their item models).
    }

    @SubscribeEvent
    public static void registerStandaloneModels(ModelEvent.RegisterStandalone event) {
        GliderModels.register(event);
        event.register(TravelAnchorRenderer.BACKDROP_MODEL,
            SimpleUnbakedStandaloneModel.simpleModelWrapper(TravelAnchorRenderer.BACKDROP_MODEL_ID));
    }

    @SubscribeEvent
    public static void itemDecorators(RegisterItemDecorationsEvent event) {
        // Register tools
        event.register(EIOItems.LEVITATION_STAFF.get(), FluidBarDecorator.INSTANCE);

        // Register all glass blocks
        EIOBlocks.GLASS_BLOCKS.values()
                .forEach(blocks -> blocks.getAllBlocks()
                        .forEach(block -> event.register(block.get(), GlassIconDecorator.INSTANCE)));
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType skin : PlayerModelType.values()) {
            var playerRenderer = event.getPlayerRenderer(skin);
            if (playerRenderer != null) {
                playerRenderer.addLayer(new ActiveGliderRenderLayer(playerRenderer));
            }
        }
    }

    @SubscribeEvent
    public static void registerRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState renderState) {
                if (avatar instanceof Player player) {
                    ActiveGliderRenderLayer.extract(player, renderState);
                }
            }
        });
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(EIOParticles.RANGE_PARTICLE.get(), RangeParticle.Provider::new);
    }

    @SubscribeEvent
    public static void registerParticleGroups(RegisterParticleGroupsEvent event) {
        event.register(RangeParticleGroup.RENDER_TYPE, RangeParticleGroup::new);
    }

    @SubscribeEvent
    public static void registerBlockStateModels(RegisterBlockStateModels event) {
        event.registerModel(PaintedBlockModel.ID, PaintedBlockModel.Unbaked.MAP_CODEC);
        event.registerModel(IOOverlayBlockStateModel.ID, IOOverlayBlockStateModel.Unbaked.MAP_CODEC);
        event.registerModel(ConduitBundleModel.ID, ConduitBundleModel.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    public static void registerPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(BlockSceneRenderState.class, BlockSceneRenderer::new);
    }

    @SubscribeEvent
    public static void registerItemModels(RegisterItemModelsEvent event) {
        event.register(PaintedItemModel.ID, PaintedItemModel.Unbaked.MAP_CODEC);
        event.register(ConduitItemModel.ID, ConduitItemModel.Unbaked.MAP_CODEC);
        event.register(FacadeItemModel.ID, FacadeItemModel.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        // Fluids need a client FluidModel (textures, tint) in 26.x, or they render with the missing model.
        FluidModelRegistration.register(event, EIOFluids.FLUIDS);
    }

    @SubscribeEvent
    public static void registerSpecialModelRenderers(RegisterSpecialModelRendererEvent event) {
        event.register(EnderIO.rl("fluid_tank_contents"), FluidTankContentsRenderer.Unbaked.MAP_CODEC);
    }

    @SubscribeEvent
    public static void registerModelLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(EnderSkullRenderer.ENDER_SKULL,
                EnderSkullRenderer.EnderSkullModel::createMobHeadLayer);
    }

    @SubscribeEvent
    public static void registerEnderSkulls(EntityRenderersEvent.CreateSkullModels event) {
        event.registerSkullModel(EnderSkullBlock.EIOSkulls.ENDERMAN, EnderSkullRenderer.ENDER_SKULL,
                EnderSkullRenderer.EnderSkullModel::new, EnderSkullRenderer.TEXTURE);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, EnderIO.rl("anchor_hud"), TravelAnchorHud.INSTANCE);
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(ConduitBundleExtension.INSTANCE, EIOBlocks.CONDUIT_BUNDLE);
    }

    @SubscribeEvent
    public static void registerTravelRenderers(RegisterTravelRenderersEvent event) {
        event.register(EIOTravelTargets.TRAVEL_ANCHOR_TYPE.get(), TravelAnchorRenderer::new);
        event.register(EIOTravelTargets.ENDERFACE_TYPE.get(), EnderfaceRenderer::new);
    }

    // region Conduits

    @SubscribeEvent
    public static void registerConduitCoreModelModifiers(RegisterConduitModelModifiersEvent event) {
        event.register(EIOConduitTypes.REDSTONE.get(), RedstoneConduitModelModifier::new);
    }

    @SubscribeEvent
    public static void registerConduitScreenTypes(RegisterConduitScreenTypesEvent event) {
        event.register(EIOConduitTypes.ENERGY.get(), new EnergyConduitScreenType());
        event.register(EIOConduitTypes.FLUID.get(), new FluidConduitScreenType());
        event.register(EIOConduitTypes.REDSTONE.get(), new RedstoneConduitScreenType());
        event.register(EIOConduitTypes.ITEM.get(), new ItemConduitScreenType());
    }

    // endregion
}
