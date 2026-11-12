package com.enderio.core.platform.fabric.mixin;

import com.enderio.core.platform.fabric.FabricPlatformIngredients;
import com.mojang.serialization.Codec;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets {@code Ingredient.CODEC} read (and write) Ender IO's custom ingredient types in NeoForge's format
 * ({@code "neoforge:ingredient_type"}), see {@link FabricPlatformIngredients#wrapCodec}. Wraps whatever codec is
 * there at the end of the static initializer (Fabric API wraps it the same way for {@code "fabric:type"}), so the
 * order of the two wrappers does not matter for reading. Prefixed per isolation rule 4.
 */
@Mixin(value = Ingredient.class, priority = 1100)
public abstract class IngredientCodecMixin {
    @Shadow
    @Final
    @Mutable
    public static Codec<Ingredient> CODEC;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void endercore$readNeoForgeIngredientTypes(CallbackInfo ci) {
        CODEC = FabricPlatformIngredients.wrapCodec(CODEC);
    }
}
