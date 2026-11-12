package com.enderio.enderio.content.conduits.probe;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfig;
import com.enderio.enderio.content.conduits.ConduitLang;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import com.enderio.enderio.foundation.network.packets.ServerboundSyncProbeStatePacket;
import com.enderio.enderio.init.EIODataComponents;
import com.enderio.enderio.init.EIOItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class ConduitProbeItem extends Item {

    public static final Identifier PROBE_STATE_PREDICATE = EnderIO.rl("probe_state");

    public ConduitProbeItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        BlockEntity block = context.getLevel().getBlockEntity(context.getClickedPos());
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (context.getLevel().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(block instanceof ConduitBundleBlockEntity conduit)) {
            return InteractionResult.PASS;
        }

        var conduitConnection = conduit.getShape().getConnectionFromHit(context.getClickedPos(), context.getHitResult());
        if (conduitConnection == null) {
            return InteractionResult.FAIL;
        }

        Direction face = conduitConnection.getFirst();
        switch (getState(stack)) {
            case COPY_PASTE -> {
                if (context.isSecondaryUseActive()) {
                    handleCopy(conduit, face, stack, player);
                } else {
                    handlePaste(conduit, face, stack, player);
                }
            }
            case PROBE -> {
                player.sendSystemMessage(Component.literal("This feature isn't implemented yet.").withStyle(ChatFormatting.RED));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static final Set<String> SKIP_FIELDS = Set.of("DEFAULT", "CODEC", "STREAM_CODEC", "TYPE");

    private void handleCopy(ConduitBundleBlockEntity conduitBlock, Direction face, ItemStack itemStack, Player player) {
        ProbeConfigData configData = new ProbeConfigData(new LinkedHashMap<>());

        var conduits = conduitBlock.getConduits();
        conduits.forEach(conduit -> {
            ConnectionConfig connectionConfig = conduitBlock.getConnectionConfig(conduit, face);
            if (connectionConfig != null) {
                Identifier conduitKey = Identifier.parse(conduit.getRegisteredName());
                RegistryOps<Tag> ops = net.minecraft.resources.RegistryOps.create(
                    net.minecraft.nbt.NbtOps.INSTANCE,
                    conduitBlock.getLevel().registryAccess()
                );
                Optional<Tag> nbt = ConnectionConfig.GENERIC_CODEC
                    .encodeStart(ops, connectionConfig)
                    .result();
                nbt.flatMap(tag -> ConnectionConfig.GENERIC_CODEC
                        .parse(ops, tag)
                        .result()
                )
                .ifPresent(cloned -> configData.conduitData().put(conduitKey, cloned));
            }
        });
        itemStack.set(EIODataComponents.PROBE_CONFIG, configData);

        if (!configData.conduitData().isEmpty()) {
            // One line like the paste message: "Copied data: Item Conduit, Energy Conduit". Each conduit's settings are
            // in a hover text; written out, one line per setting, they made a message of 20+ lines, more than the chat
            // shows, so the "Copied data" line and the first conduits scrolled away at once.
            MutableComponent message = Component.empty();
            configData.conduitData().forEach((conduitKey, connectionConfig) -> {
                String conduitName = conduitKeyToDisplayName(conduitKey);
                MutableComponent details = Component.literal(conduitName).withStyle(ChatFormatting.UNDERLINE);
                for (Field field : connectionConfig.getClass().getDeclaredFields()) {
                    if (SKIP_FIELDS.contains(field.getName())) continue;
                    details.append(Component.literal("\n").withStyle(style -> style.withUnderlined(false)));
                    details.append(createFieldTextComponent(field, connectionConfig));
                }

                if (!message.getSiblings().isEmpty()) {
                    message.append(", ");
                }

                message.append(Component.literal(conduitName)
                    .withStyle(style -> style.withUnderlined(true).withHoverEvent(new HoverEvent.ShowText(details))));
            });
            player.sendSystemMessage(TooltipUtil.withArgs(ConduitLang.CONDUIT_PROBE_MESSAGE_COPIED, message));
        }
    }

    public void handlePaste(ConduitBundleBlockEntity conduitBlock, Direction face, ItemStack itemStack, Player player) {
        ProbeConfigData configData = itemStack.get(EIODataComponents.PROBE_CONFIG);
        if (configData == null) {
            return;
        }

        List<String> pastedConduits = new ArrayList<String>();
        var conduits = conduitBlock.getConduits();
        conduits.forEach(conduit -> {
            Identifier conduitKey = Identifier.parse(conduit.getRegisteredName());
            ConnectionConfig storedConfig = configData.conduitData().get(conduitKey);
            if (storedConfig != null) {
                conduitBlock.setConnectionConfig(conduit, face, storedConfig);
                pastedConduits.add(conduitKeyToDisplayName(conduitKey));
            }
        });

        if (!pastedConduits.isEmpty()) {
            String pastedConduitsString = String.join(", ", pastedConduits);
            player.sendSystemMessage(TooltipUtil.withArgs(ConduitLang.CONDUIT_PROBE_MESSAGE_PASTED, pastedConduitsString));
        }
        conduitBlock.setChanged();
        conduitBlock.updateShape();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);

        tooltipComponents.accept(TooltipUtil.styledWithArgs(ConduitLang.CONDUIT_PROBE_MODE_TOOLTIP, getState(stack).getStateText()));
        ProbeConfigData configData = stack.get(EIODataComponents.PROBE_CONFIG);
        if (configData != null && !configData.conduitData().isEmpty()) {
            
            tooltipComponents.accept(ConduitLang.CONDUIT_PROBE_CONTAINS_COPIED.withStyle(ChatFormatting.GRAY));
            configData.conduitData().keySet().forEach(conduitKey -> {
                tooltipComponents.accept(Component.literal("- " + conduitKeyToDisplayName(conduitKey)).withStyle(ChatFormatting.DARK_GRAY));
            });
        }
    }

    public static State getState(ItemStack stack) {
        return stack.getOrDefault(EIODataComponents.PROBE_STATE, State.PROBE);
    }
    
    public static void setState(Player player, ItemStack stack, State state) {
        if (!stack.is(EIOItems.CONDUIT_PROBE)) {
            throw new IllegalArgumentException("Invalid item passed to setState.");
        }

        stack.set(EIODataComponents.PROBE_STATE, state);

        if (player.level().isClientSide()) {
            ClientPacketDistributor.sendToServer(new ServerboundSyncProbeStatePacket(state));
        }
    }

    public static void switchState(Player player, ItemStack stack) {
        if (!stack.is(EIOItems.CONDUIT_PROBE)) {
            throw new IllegalArgumentException("Invalid item passed to switchState.");
        }

        State currentState = getState(stack);
        State newState = State.values()[(currentState.ordinal() + 1) % State.values().length];

        setState(player, stack, newState);
        player.sendOverlayMessage(TooltipUtil.withArgs(ConduitLang.CONDUIT_PROBE_MESSAGE_SWITCHED_MODE, newState.getStateText()));
    }

    private String conduitKeyToDisplayName(Identifier conduitKey) {
        // Conduit names are "conduit.<namespace>.<path>" (the conduit description); "item.<ns>.conduit.<path>" never existed.
        String translationKey = conduitKey.toLanguageKey("conduit");
        return Component.translatable(translationKey).getString();
    }

    private Component createFieldTextComponent(Field field, ConnectionConfig connectionConfig) {
        StringBuilder sb = new StringBuilder();
        sb.append(" - " + field.getName() + ": ");
        try {
            field.setAccessible(true);
            Object value = field.get(connectionConfig);
            sb.append(value);
        } catch (IllegalAccessException e) {
            sb.append(": <unable to access>");
        }
        return Component.literal(sb.toString()).withStyle(style -> style.withUnderlined(false).withColor(ChatFormatting.GRAY));
    }

    public enum State {
        PROBE,
        COPY_PASTE;

        public Component getStateText() {
            return switch (this) {
                case PROBE -> ConduitLang.CONDUIT_PROBE_STATE_PROBE;
                case COPY_PASTE -> ConduitLang.CONDUIT_PROBE_STATE_COPY_PASTE;
            };
        }

        public static final Codec<State> CODEC = Codec.STRING.xmap(
            State::valueOf,
            State::name
        );

        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = ByteBufCodecs.STRING_UTF8
            .map(State::valueOf, State::name)
            .cast();
    }

    public record ProbeConfigData(Map<Identifier, ConnectionConfig> conduitData) {
        public static final Codec<ProbeConfigData> CODEC = RecordCodecBuilder.create(
            componentInstance -> componentInstance
                .group(
                    Codec.unboundedMap(Identifier.CODEC, ConnectionConfig.GENERIC_CODEC)
                        .fieldOf("conduit_data")
                        .forGetter(ProbeConfigData::conduitData))
                .apply(componentInstance, ProbeConfigData::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, ProbeConfigData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ConnectionConfig.STREAM_CODEC),
            ProbeConfigData::conduitData,
            ProbeConfigData::new);
    }
}
