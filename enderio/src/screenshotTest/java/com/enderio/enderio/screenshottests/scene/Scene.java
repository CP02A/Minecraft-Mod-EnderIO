package com.enderio.enderio.screenshottests.scene;

import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.content.paint.block.entity.DoublePaintedBlockEntity;
import com.enderio.enderio.content.paint.block.entity.SinglePaintedBlockEntity;
import com.enderio.enderio.foundation.block.entity.MachineBlockEntity;
import com.enderio.enderio.init.EIOBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Server-side scene building for screenshot scenarios. Uses only vanilla and Ender IO common code, so it is shared by
 * every loader. Coordinates are relative to {@link #origin()}, the first air block above the ground at world (0, 0).
 * <p>
 * Must be used on the server thread ({@code context.runOnServer(server -> { var scene = Scene.of(server); ... })}).
 */
public final class Scene {

    /** Area every scenario owns: x and z in [-RADIUS, RADIUS], y in [0, HEIGHT). */
    public static final int RADIUS = 16;
    public static final int HEIGHT = 16;

    private static final int FLAGS = Block.UPDATE_ALL;

    private final ServerLevel level;
    private final BlockPos origin;
    private final ServerPlayer player;

    private Scene(ServerLevel level, BlockPos origin, ServerPlayer player) {
        this.level = level;
        this.origin = origin;
        this.player = player;
    }

    public static Scene of(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        return new Scene(level, new BlockPos(0, groundY, 0), player);
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos origin() {
        return origin;
    }

    public ServerPlayer player() {
        return player;
    }

    public BlockPos pos(int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    /** World position of the centre of a scene block (fractions allowed), for the camera. */
    public Vec3 center(double x, double y, double z) {
        return new Vec3(origin.getX() + x + 0.5, origin.getY() + y + 0.5, origin.getZ() + z + 0.5);
    }

    /** Removes the previous scenario: air above, a neutral smooth stone floor below. */
    public void reset() {
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                level.setBlock(pos(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), FLAGS);
                for (int y = 0; y < HEIGHT; y++) {
                    if (!level.getBlockState(pos(x, y, z)).isAir()) {
                        level.setBlock(pos(x, y, z), Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                }
            }
        }
    }

    public BlockState block(int x, int y, int z, Block block) {
        return block(x, y, z, block, null);
    }

    /** Places a block, turning it to {@code facing} if it has a {@code facing} property that allows it. */
    public BlockState block(int x, int y, int z, Block block, @Nullable Direction facing) {
        BlockState state = block.defaultBlockState();
        if (facing != null) {
            state = withFacing(state, facing);
        }

        level.setBlock(pos(x, y, z), state, FLAGS);
        return state;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState withFacing(BlockState state, Direction facing) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("facing") && property.getValueClass() == Direction.class
                && property.getPossibleValues().contains(facing)) {
                return state.setValue((Property) property, facing);
            }
        }

        return state;
    }

    /** Places a painted block with one (or two, for slabs) paints. */
    public void painted(int x, int y, int z, Block paintedBlock, Block paint, @Nullable Block secondaryPaint) {
        block(x, y, z, paintedBlock);
        var blockEntity = level.getBlockEntity(pos(x, y, z));
        if (!(blockEntity instanceof SinglePaintedBlockEntity painted)) {
            throw new IllegalStateException(paintedBlock + " has no painted block entity");
        }

        painted.setPrimaryPaint(paint);
        if (secondaryPaint != null && painted instanceof DoublePaintedBlockEntity doublePainted) {
            doublePainted.setSecondaryPaint(secondaryPaint);
        }

        BlockState state = level.getBlockState(pos(x, y, z));
        level.sendBlockUpdated(pos(x, y, z), state, state, FLAGS);
    }

    /**
     * Adds conduits to the bundle at the position the way a player does: the first one through the conduit item's
     * placement, every further one by using the item on the bundle.
     */
    @SafeVarargs
    public final void conduits(int x, int y, int z, ResourceKey<Conduit<?, ?>>... conduits) {
        var registry = level.registryAccess().lookupOrThrow(EnderIORegistries.Keys.CONDUIT);
        BlockPos pos = pos(x, y, z);
        for (var key : conduits) {
            ItemStack stack = ConduitBlockItem.getStackFor(registry.getOrThrow(key), 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            BlockState existing = level.getBlockState(pos);
            if (existing.is(EIOBlocks.CONDUIT_BUNDLE.get())) {
                existing.useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
            } else if (stack.getItem() instanceof BlockItem blockItem) {
                blockItem.place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit));
            }
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!level.getBlockState(pos).is(EIOBlocks.CONDUIT_BUNDLE.get())) {
            throw new IllegalStateException("No conduit bundle was placed at " + pos);
        }
    }

    /** Puts items into a machine's inventory (first slots that accept them). */
    public void insert(int x, int y, int z, ItemStack stack) {
        if (!(level.getBlockEntity(pos(x, y, z)) instanceof MachineBlockEntity machine)) {
            throw new IllegalStateException("No machine at " + pos(x, y, z));
        }

        var inventory = machine.getInventory();
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < inventory.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = inventory.insertItem(slot, remaining, false);
        }

        if (!remaining.isEmpty()) {
            throw new IllegalStateException("Machine at " + pos(x, y, z) + " did not accept " + stack);
        }
    }
}
