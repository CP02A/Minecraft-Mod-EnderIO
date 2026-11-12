package com.enderio.core.platform.fabric.mixin.client;

import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.SkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * The skull texture map (a mutable {@code HashMap}; public on NeoForge), for {@code PlatformClient#registerSkullModel}.
 * Client only.
 */
@Mixin(SkullBlockRenderer.class)
public interface SkullBlockRendererAccessor {
    @Accessor("SKIN_BY_TYPE")
    static Map<SkullBlock.Type, Identifier> endercore$skinByType() {
        throw new AssertionError();
    }
}
