package com.enderio.enderio.content.glass;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import com.enderio.enderio.config.base.BaseConfig;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FusedQuartzBlock extends TransparentBlock {
    // TODO: Connected textures
    private final GlassIdentifier glassIdentifier;

    public FusedQuartzBlock(Properties props, GlassIdentifier glassIdentifier, @Nullable DyeColor color) {
        // All colors of a glass share one translation.
        super(props.overrideDescription(descriptionId(glassIdentifier, color)));
        this.glassIdentifier = glassIdentifier;
    }

    private static String descriptionId(GlassIdentifier glassIdentifier, @Nullable DyeColor color) {
        String baseName = glassIdentifier.explosionResistance() ? "fused_quartz" : "clear_glass";
        String lightingName = glassIdentifier.lighting() != GlassLighting.NONE ? "_" + glassIdentifier.lighting().shortName() : "";
        String colorName = color != null ? "_" + color.getName() : "";
        return "block.enderio." + baseName + lightingName + colorName;
    }

    /**
     * Called by {@link FusedQuartzBlockItem}, as blocks no longer provide item tooltips.
     */
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        if (glassIdentifier.explosionResistance()) {
            tooltip.accept(EIOCommonLang.BLOCK_BLAST_RESISTANT);
        }

        if (glassIdentifier.lighting() == GlassLighting.EMITTING) {
            tooltip.accept(GlassLang.EMITS_LIGHT);
        }

        if (glassIdentifier.lighting() == GlassLighting.BLOCKING) {
            tooltip.accept(GlassLang.BLOCKS_LIGHT);
        }

        Component collisionTooltip = glassIdentifier.collisionPredicate().getComponent();
        if (collisionTooltip != null) {
            tooltip.accept(collisionTooltip);
        }
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter world, BlockPos pos) {
        return glassIdentifier.lighting() == GlassLighting.EMITTING ? 15 : 0;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return glassIdentifier.lighting() == GlassLighting.BLOCKING ? 15 : 0;
    }

    @Override
    public float getExplosionResistance() {
        return glassIdentifier.explosionResistance() ? BaseConfig.COMMON.BLOCKS.EXPLOSION_RESISTANCE.get().floatValue() : super.getExplosionResistance();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityCollisionContext && entityCollisionContext != CollisionContext.empty()) {
            if (glassIdentifier.collisionPredicate().canPass(entityCollisionContext)) {
                return Shapes.empty();
            }
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    public GlassIdentifier glassIdentifier() {
        return glassIdentifier;
    }

    public GlassLighting getGlassLighting() {
        return glassIdentifier.lighting();
    }

    public GlassCollisionPredicate getCollisionPredicate() {
        return glassIdentifier.collisionPredicate();
    }
}
