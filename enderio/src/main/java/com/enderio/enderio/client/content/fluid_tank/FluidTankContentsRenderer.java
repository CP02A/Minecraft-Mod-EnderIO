package com.enderio.enderio.client.content.fluid_tank;

import com.enderio.core.client.FluidRendererUtil;
import com.enderio.core.common.transfer.IFluidHandlerItem;
import com.enderio.core.common.transfer.ItemTransfer;
import com.enderio.enderio.client.foundation.renderer.EIORenderTypes;
import com.enderio.enderio.content.storage.fluid_tank.FluidTankBlockEntity;
import com.enderio.enderio.content.storage.fluid_tank.FluidTankBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Special item model renderer drawing the fluid inside a fluid tank item. Replaces the 1.21 BEWLR.
 * <p>
 * Used from the item model definition as a {@code minecraft:special} model with type {@code enderio:fluid_tank_contents},
 * composed with the normal tank block model, e.g.:
 * <pre>{@code
 * {"model": {"type": "minecraft:composite", "models": [
 *     {"type": "minecraft:model", "model": "enderio:block/fluid_tank"},
 *     {"type": "minecraft:special", "base": "enderio:block/fluid_tank", "model": {"type": "enderio:fluid_tank_contents"}}
 * ]}}
 * }</pre>
 */
public class FluidTankContentsRenderer implements SpecialModelRenderer<FluidTankContentsRenderer.Contents> {

    public record Contents(FluidStack fluid, float fillRatio) {
    }

    @Override
    public void submit(@Nullable Contents argument, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
            int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
        if (argument == null || argument.fluid().isEmpty()) {
            return;
        }

        submitNodeCollector.submitCustomGeometry(poseStack, EIORenderTypes.blockTranslucent(),
                (pose, buffer) -> FluidRendererUtil.renderFluid(pose, buffer, argument.fluid(), argument.fillRatio(),
                        lightCoords));
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(1 / 16f, 1 / 16f, 1 / 16f));
        output.accept(new Vector3f(15 / 16f, 15 / 16f, 15 / 16f));
    }

    @Override
    @Nullable
    public Contents extractArgument(ItemStack stack) {
        IFluidHandlerItem fluidHandler = ItemTransfer.fluid(stack);
        if (fluidHandler == null) {
            return null;
        }

        FluidStack fluid = fluidHandler.getFluidInTank(0); // Only one tank present
        if (fluid.isEmpty()) {
            return null;
        }

        int capacity = FluidTankBlockEntity.Standard.CAPACITY;
        if (stack.getItem() instanceof FluidTankBlockItem tank) {
            capacity = tank.getCapacity();
        }

        return new Contents(fluid.copy(), Math.min(1f, fluid.getAmount() / (float) capacity));
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Contents> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<Contents> bake(SpecialModelRenderer.BakingContext context) {
            return new FluidTankContentsRenderer();
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
