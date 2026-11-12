package com.enderio.enderio.fabric.gametest.mixin;

import com.enderio.enderio.fabric.gametest.SharedGameTests;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Structures of the shared game tests, built in code (NeoForge testframework: {@code DynamicStructureTemplates}).
 * Test mod only.
 */
@Mixin(StructureTemplateManager.class)
public abstract class StructureTemplateManagerMixin {
    @Inject(method = "tryLoad", at = @At("HEAD"), cancellable = true)
    private void enderio_fabric_gametest$sharedTestStructure(Identifier id,
        CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        Optional<StructureTemplate> template = SharedGameTests.template(id, (StructureTemplateManager) (Object) this);
        if (template.isPresent()) {
            cir.setReturnValue(template);
        }
    }
}
