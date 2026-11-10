package com.enderio.enderio.foundation.network.packets;

import com.enderio.enderio.EnderIO;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public class ServerboundEnderfaceInteractPacket implements CustomPacketPayload {
    public static final Type<ServerboundEnderfaceInteractPacket> TYPE = new Type<>(EnderIO.rl("enderface_interact"));
    public static final StreamCodec<FriendlyByteBuf, ServerboundEnderfaceInteractPacket> STREAM_CODEC = StreamCodec
            .ofMember(ServerboundEnderfaceInteractPacket::write, ServerboundEnderfaceInteractPacket::new);

    private final BlockHitResult blockHit;

    public ServerboundEnderfaceInteractPacket(BlockHitResult blockHit) {
        this.blockHit = blockHit;
    }

    private ServerboundEnderfaceInteractPacket(FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        Direction direction = buffer.readEnum(Direction.class);
        Vec3 location = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        this.blockHit = new BlockHitResult(location, direction, pos, buffer.readBoolean());
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(blockHit.getBlockPos());
        buffer.writeEnum(blockHit.getDirection());
        buffer.writeDouble(blockHit.getLocation().x);
        buffer.writeDouble(blockHit.getLocation().y);
        buffer.writeDouble(blockHit.getLocation().z);
        buffer.writeBoolean(blockHit.isInside());
    }

    public BlockHitResult getHitResult() {
        return blockHit;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
