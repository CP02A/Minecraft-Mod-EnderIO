package com.enderio.core.platform.fabric.mixin;

import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Sets the required feature flags of a menu type after construction: Fabric's {@code ExtendedMenuType} has no flags
 * parameter (always vanilla flags), see {@code FabricPlatformMenus}. Prefixed per isolation rule 4.
 */
@Mixin(MenuType.class)
public interface MenuTypeAccessor {
    @Mutable
    @Accessor("requiredFeatures")
    void endercore$setRequiredFeatures(FeatureFlagSet requiredFeatures);
}
