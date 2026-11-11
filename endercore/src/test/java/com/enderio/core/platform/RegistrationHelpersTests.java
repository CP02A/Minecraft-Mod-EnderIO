package com.enderio.core.platform;

import com.enderio.core.EnderCore;
import com.enderio.core.common.transfer.ItemStackHandler;
import com.enderio.core.common.transfer.StateSnapshotter;
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loader-independent parts of the platform services.
 */
public class RegistrationHelpersTests {

    // region PendingRegistrations

    @Test
    public void pendingRegistrationsReplayInOrderAndRejectLateEntries() {
        var pending = new PendingRegistrations<String>("test entries");
        pending.add("a");
        pending.add("b");

        List<String> seen = new ArrayList<>();
        pending.replay(seen::add);
        assertEquals(List.of("a", "b"), seen);
        assertTrue(pending.isClosed());

        var e = assertThrows(IllegalStateException.class, () -> pending.add("c"));
        assertTrue(e.getMessage().contains("test entries"), e.getMessage());

        // Events that fire again (resource reload) see the same entries.
        seen.clear();
        pending.replay(seen::add);
        assertEquals(List.of("a", "b"), seen);
    }

    // endregion

    // region PayloadRegistrations

    private record TestPayload(int value) implements CustomPacketPayload {
        static final Type<TestPayload> TYPE = new Type<>(EnderCore.loc("platform_test"));
        static final StreamCodec<RegistryFriendlyByteBuf, TestPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().map(TestPayload::new, TestPayload::value);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private record OtherPayload() implements CustomPacketPayload {
        static final Type<OtherPayload> TYPE = new Type<>(EnderCore.loc("platform_test_other"));
        static final StreamCodec<RegistryFriendlyByteBuf, OtherPayload> STREAM_CODEC = StreamCodec.unit(new OtherPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @Test
    public void payloadRegistrationsRecordDirectionAndHandlers() {
        PayloadRegistrations.PayloadHandler<TestPayload> handler = (payload, context) -> { };
        var payloads = PayloadRegistrations.create("1.0")
            .toClient(TestPayload.TYPE, TestPayload.STREAM_CODEC, handler)
            .toServer(OtherPayload.TYPE, OtherPayload.STREAM_CODEC, (payload, context) -> { });

        assertEquals("1.0", payloads.version());
        assertEquals(2, payloads.entries().size());

        var toClient = payloads.entries().get(0);
        assertEquals(PayloadRegistrations.Direction.TO_CLIENT, toClient.direction());
        assertSame(TestPayload.TYPE, toClient.type());
        assertSame(handler, toClient.clientHandler());
        assertNull(toClient.serverHandler());

        var toServer = payloads.entries().get(1);
        assertEquals(PayloadRegistrations.Direction.TO_SERVER, toServer.direction());
        assertNull(toServer.clientHandler());
    }

    @Test
    public void payloadRegistrationsRejectDuplicateIds() {
        var payloads = PayloadRegistrations.create("1")
            .toClient(TestPayload.TYPE, TestPayload.STREAM_CODEC, (payload, context) -> { });
        assertThrows(IllegalArgumentException.class,
            () -> payloads.toServer(TestPayload.TYPE, TestPayload.STREAM_CODEC, (payload, context) -> { }));
        assertThrows(UnsupportedOperationException.class, () -> payloads.entries().clear());
    }

    // endregion

    // region Exposed

    @Test
    public void exposedNeedsExactlyOneStateSource() {
        var inventory = new ItemStackHandler(1);

        var items = Exposed.items(inventory);
        assertSame(inventory, items.backing());
        assertNull(items.state());

        var stateful = Exposed.of(inventory, StateSnapshotter.STATELESS);
        assertSame(StateSnapshotter.STATELESS, stateful.state());
        assertNull(Exposed.ofNullable(null, StateSnapshotter.STATELESS));

        assertThrows(IllegalArgumentException.class, () -> new Exposed<>(inventory, null, null));
        assertThrows(IllegalArgumentException.class, () -> new Exposed<>(inventory, StateSnapshotter.STATELESS, inventory));
    }

    // endregion

    // region AttachmentSpec

    @Test
    public void attachmentSpecBuilder() {
        var spec = AttachmentSpec.builder(EnderCore.loc("counter"), () -> 0)
            .serialize(Codec.INT.fieldOf("value"))
            .copyOnDeath()
            .sync(ByteBufCodecs.VAR_INT)
            .build();

        assertEquals(EnderCore.loc("counter"), spec.id());
        assertEquals(0, spec.defaultValue().get());
        assertTrue(spec.copyOnDeath());
        assertSame(ByteBufCodecs.VAR_INT, spec.syncCodec());
    }

    @Test
    public void attachmentSpecCopyOnDeathNeedsSerializer() {
        assertThrows(IllegalArgumentException.class,
            () -> AttachmentSpec.builder(EnderCore.loc("transient"), () -> 0).copyOnDeath().build());
    }

    // endregion
}
