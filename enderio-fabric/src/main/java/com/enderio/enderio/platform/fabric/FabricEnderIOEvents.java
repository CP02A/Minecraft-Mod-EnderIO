package com.enderio.enderio.platform.fabric;

import com.enderio.core.platform.fabric.FabricPlatformEvents;
import com.enderio.enderio.content.capacitors.CapacitorItem;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlock;
import com.enderio.enderio.content.conduits.bundle.ConduitSpectatorOpenScreenEvent;
import com.enderio.enderio.content.conduits.network.ConduitNetworkSavedData;
import com.enderio.enderio.content.conduits.probe.ConduitProbeItem;
import com.enderio.enderio.content.machines.capacitor_bank.CapacitorBankBlock;
import com.enderio.enderio.content.machines.obelisks.inhibitor.InhibitorObeliskManager;
import com.enderio.enderio.content.machines.slicer.SlicerRecipeManager;
import com.enderio.enderio.content.tools.ExperienceRodItem;
import com.enderio.enderio.content.tools.YetaWrenchItem;
import com.enderio.enderio.content.tools.vials.SoulVialItem;
import com.enderio.enderio.content.travel.TravelTargetSavedData;
import com.enderio.enderio.foundation.block.WrenchableBlockHandler;
import com.enderio.enderio.foundation.integrations.WrenchCompat;
import com.enderio.enderio.foundation.migration.LegacySavedDataMigration;
import com.enderio.enderio.foundation.recipe.MachineRecipeCaches;
import com.enderio.enderio.init.EIOCreativeTabs;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.PlayerPickItemEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Fabric counterpart of {@code platform.neoforge.NeoForgeEnderIOEvents}: each listener adapts a Fabric API event (or
 * an Ender IO mixin in {@code platform.fabric.mixin}) to the same shared hook method. Events Fabric API has no
 * equivalent for are mixins:
 * <ul>
 *     <li>{@code BlockEvent.NeighborNotifyEvent} (fire crafting), {@code EntityTickEvent.Pre} (no-AI spawner mobs),
 *     {@code FinalizeSpawnEvent} (aversion/relocator obelisks): {@code ServerLevelMixin}, {@code MobMixin}</li>
 *     <li>{@code PlayerXpEvent.PickupXp} (void vial): {@code ExperienceOrbMixin}</li>
 *     <li>{@code AdvancementEvent.AdvancementEarnEvent} (glider): {@code PlayerAdvancementsMixin}</li>
 * </ul>
 * Position-aware block hooks (pick block, breaking one conduit, light, neighbour changes) are in
 * {@link FabricExtensions} and its mixins.
 */
final class FabricEnderIOEvents {
    private FabricEnderIOEvents() {
    }

    static void register() {
        // Creative tabs (NeoForge: BuildCreativeModeTabContentsEvent).
        CreativeModeTabEvents.MODIFY_OUTPUT_ALL.register((tab, output) ->
            BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(tab)
                .ifPresent(key -> EIOCreativeTabs.addToExistingTabs(key, output)));

        // Server lifecycle and data.
        ServerLifecycleEvents.SERVER_STARTING.register(LegacySavedDataMigration::onServerAboutToStart);
        // NeoForge: AddServerReloadListenersEvent, fired whenever data (re)loads. On Fabric the first load happens
        // before the server exists, so the caches are also reset when the server starts (before any use).
        ServerLifecycleEvents.SERVER_STARTING.register(server -> onDataReloadStarting());
        ServerLifecycleEvents.START_DATA_PACK_RELOAD.register((server, resourceManager) -> onDataReloadStarting());
        ServerChunkEvents.CHUNK_UNLOAD.register(ConduitNetworkSavedData::onChunkUnloaded);

        // Players.
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(
            (player, origin, destination) -> TravelTargetSavedData.syncToPlayer(player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            InteractionResult result = SoulVialItem.onEntityInteract(player, hand, player.getItemInHand(hand), entity);
            return result != null ? result : InteractionResult.PASS;
        });

        // Block interaction (NeoForge: RightClickBlock, UseItemOnBlockEvent and IItemExtension#onItemUseFirst, in
        // that order).
        UseBlockCallback.EVENT.register(FabricEnderIOEvents::onUseBlock);

        // Blocks: pick block (NeoForge: the player-aware IBlockExtension#getCloneItemStack, which the conduit bundle
        // and painted blocks override) and cancelled breaks (NeoForge: BreakBlockEvent; the conduit bundle resends
        // its block entity so the client shows the conduits again).
        PlayerPickItemEvents.BLOCK.register((player, pos, state, includeData) ->
            FabricExtensions.hasPlayerCloneItemStack(state.getBlock())
                ? FabricExtensions.cloneItemStack(state, player.level(), pos, includeData, player)
                : null);
        PlayerBlockBreakEvents.CANCELED.register((level, player, pos, state, blockEntity) ->
            ConduitBundleBlock.handleCancelledBlockBreak(player, pos, state));

        // Entities (NeoForge: EntityTeleportEvent). Ender IO's own teleports fire this through
        // Services.EVENTS.fireEntityTeleport, vanilla's (the ones NeoForge reports: player ender pearls, chorus
        // fruit, endermen, shulkers, /tp, /spreadplayers) through endercore-fabric's teleport mixins. The inhibitor
        // ignores command teleports (/tp and /spreadplayers), as on NeoForge.
        FabricPlatformEvents.ENTITY_TELEPORT.register((entity, level, target, cause) ->
            InhibitorObeliskManager.shouldCancelTeleport(entity, cause.isCommand(), entity.getX(), entity.getY(),
                entity.getZ(), target.x, target.y, target.z) ? null : target);
    }

    private static void onDataReloadStarting() {
        SlicerRecipeManager.onDataReloadStarting();
        MachineRecipeCaches.onDataReloadStarting();
    }

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        // RightClickBlock listeners.
        if (CapacitorBankBlock.rightClickBlock(player, level, hit)) {
            // NeoForge cancels the event with its default result; the interaction stops there.
            return InteractionResult.SUCCESS;
        }

        if (WrenchCompat.onRightClickBlock(player, hand, level, hit.getBlockPos())) {
            // NeoForge: use the block, never the item (another mod's wrench on an Ender IO block).
            BlockState state = level.getBlockState(hit.getBlockPos());
            InteractionResult result = state.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            if (result.consumesAction()) {
                return result;
            }

            InteractionResult withoutItem = state.useWithoutItem(level, player, hit);
            return withoutItem.consumesAction() ? withoutItem : InteractionResult.FAIL;
        }

        if (ConduitSpectatorOpenScreenEvent.onRightClick(player, level, hit.getBlockPos(), hit, false)) {
            return InteractionResult.SUCCESS;
        }

        // UseItemOnBlockEvent listener.
        ItemStack stack = player.getItemInHand(hand);
        UseOnContext context = new UseOnContext(player, hand, hit);
        InteractionResult wrenched = WrenchableBlockHandler.onItemUse(stack, context);
        if (wrenched != null) {
            return wrenched;
        }

        // IItemExtension#onItemUseFirst of Ender IO's items.
        InteractionResult first = onItemUseFirst(stack, context);
        return first != null ? first : InteractionResult.PASS;
    }

    private static @Nullable InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        InteractionResult result = switch (stack.getItem()) {
            case YetaWrenchItem item -> item.onItemUseFirst(stack, context);
            case ConduitProbeItem item -> item.onItemUseFirst(stack, context);
            case CapacitorItem item -> item.onItemUseFirst(stack, context);
            case ExperienceRodItem item -> item.onItemUseFirst(stack, context);
            default -> InteractionResult.PASS;
        };
        return result == InteractionResult.PASS ? null : result;
    }
}
