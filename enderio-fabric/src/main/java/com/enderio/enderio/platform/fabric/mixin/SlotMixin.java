package com.enderio.enderio.platform.fabric.mixin;

import com.enderio.enderio.platform.fabric.FabricExtensions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge's {@code Slot#setBackground}: the icon of an empty slot (capacitor slot, wired charger shield slot). Set
 * through {@code EnderIOServices.EXTENSIONS.setSlotBackground}; read by the screen through {@code getNoItemIcon}.
 */
@Mixin(Slot.class)
public abstract class SlotMixin implements FabricExtensions.SlotBackground {
    @Unique
    private @Nullable Identifier enderio$background;

    @Override
    public void enderio$setBackground(Identifier icon) {
        this.enderio$background = icon;
    }

    @Inject(method = "getNoItemIcon", at = @At("HEAD"), cancellable = true)
    private void enderio$background(CallbackInfoReturnable<Identifier> cir) {
        if (enderio$background != null) {
            cir.setReturnValue(enderio$background);
        }
    }
}
