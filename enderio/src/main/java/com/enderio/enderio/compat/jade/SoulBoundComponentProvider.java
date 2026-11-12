package com.enderio.enderio.compat.jade;

import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Client part of the soul-bound tooltip: shows the soul the server sent ({@link Data}). Jade 26.x refuses a data
 * provider that is also a component provider (since Minecraft 1.21.6), so the two parts are separate providers with
 * the same uid.
 */
public enum SoulBoundComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(
        ITooltip tooltip,
        BlockAccessor accessor,
        IPluginConfig config
    ) {
        var data = accessor.getServerData();
        if (!data.contains("enderio_soulbound")) {
            return;
        }

        Identifier entityTypeId = data.getString("enderio_soulbound").map(Identifier::tryParse).orElse(null);
        if (entityTypeId == null) {
            return;
        }

        var entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(entityTypeId);
        if (entityType.isEmpty()) {
            return;
        }

        tooltip.add(TooltipUtil.withArgs(EIOCommonLang.BOUND_SOUL, entityType.get().getDescription()));
    }

    @Override
    public Identifier getUid() {
        return EIOJadePlugin.SOUL_BOUND_COMPONENT;
    }

    /** Server part: the bound soul of a soul-bindable block. */
    public enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return EIOJadePlugin.SOUL_BOUND_COMPONENT;
        }

        @Override
        public void appendServerData(CompoundTag compoundTag, BlockAccessor blockAccessor) {
            var soulBindable = EnderIOCapabilities.SOUL_BINDABLE_BLOCK.find(blockAccessor.getLevel(), blockAccessor.getPosition(), null);
            if (soulBindable != null && soulBindable.hasSoul()) {
                compoundTag.putString("enderio_soulbound", soulBindable.getBoundSoul().entityTypeId().toString());
            }
        }
    }
}
