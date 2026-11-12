package com.enderio.enderio.compat.jade;

import com.enderio.core.common.util.TooltipUtil;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Client half: shows the bound soul sent by {@link SoulBoundDataProvider}. Jade 26.x refuses data providers that are
 * also component providers (client crash on start), so the two halves are separate and share the uid.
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
        if (!data.contains(SoulBoundDataProvider.KEY)) {
            return;
        }

        Identifier entityTypeId = data.getString(SoulBoundDataProvider.KEY).map(Identifier::tryParse).orElse(null);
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
}
