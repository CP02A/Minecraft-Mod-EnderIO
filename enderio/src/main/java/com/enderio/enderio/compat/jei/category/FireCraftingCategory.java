package com.enderio.enderio.compat.jei.category;

import com.enderio.core.common.util.TooltipUtil;
import com.enderio.core.platform.client.ClientServices;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.compat.jei.JEILang;
import com.enderio.enderio.compat.jei.JEIUtils;
import com.enderio.enderio.compat.jei.util.BackgroundRecipeCategory;
import com.enderio.enderio.content.fire_crafting.FireCraftingRecipe;
import com.enderio.enderio.init.EIOFluids;
import mezz.jei.api.gui.ITickTimer;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import com.enderio.enderio.client.foundation.renderer.BlockSceneRenderState;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * @author TagnumElite
 */
public class FireCraftingCategory extends BackgroundRecipeCategory<RecipeHolder<FireCraftingRecipe>> {

    public static final IRecipeHolderType<FireCraftingRecipe> TYPE = JEIUtils.createRecipeType(EnderIO.MOD_ID,
            "fire_crafting", FireCraftingRecipe.class);

    private static final Identifier BG_LOCATION = EnderIO.rl("textures/gui/jei_infinity.png");

    // The black scene box in the background texture, and how the block is shown in it (like the 1.21 Patchouli-style
    // scene: 20 px per block, seen from 30 degrees above at 45 degrees).
    private static final int SCENE_X0 = 5;
    private static final int SCENE_Y0 = 5;
    private static final int SCENE_X1 = 57;
    private static final int SCENE_Y1 = 58;
    private static final float SCENE_SCALE = 20f;
    // Rotate 180 degrees around Z first: GUI y points down, world y up.
    private static final Quaternionf SCENE_ROTATION = Axis.ZP.rotation((float) Math.PI)
            .mul(Axis.XN.rotationDegrees(30f))
            .mul(Axis.YP.rotationDegrees(45f));
    private static final int[] NO_TINTS = new int[0];

    private final IDrawable background;
    private final IDrawable icon;
    private final ITickTimer timer;

    public FireCraftingCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createDrawable(BG_LOCATION, 0, 0, 109, 62);
        this.icon = guiHelper.createDrawable(BG_LOCATION, 109, 0, 16, 16);

        // Cycles through the base blocks of a recipe.
        this.timer = guiHelper.createTickTimer(40, Integer.MAX_VALUE, false);
    }

    @Override
    public IRecipeHolderType<FireCraftingRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return JEILang.FIRE_CRAFTING_TITLE;
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    protected List<Component> getTooltipStrings(RecipeHolder<FireCraftingRecipe> recipe,
            IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        // Middle Right, above the tooltip icon
        if (mouseX >= 87 && mouseX <= 105 && mouseY >= 25 && mouseY <= 38) {
            List<ResourceKey<Level>> validDimensions = recipe.value().dimensions();
            List<Component> tooltip = new ArrayList<>(validDimensions.size() + 1);
            tooltip.add(JEILang.FIRE_CRAFTING_VALID_DIMENSIONS);

            for (ResourceKey<Level> dim : validDimensions) {
                tooltip.add(Component.literal("- " + dim.identifier()));
            }

            return tooltip;
        }
        // Block tool tip
        if (mouseX >= 17 && mouseX <= 47 && mouseY >= 31 && mouseY <= 57) {
            List<Block> bases = recipe.value().getAllBaseBlocks();
            List<Component> tooltip = new ArrayList<>(bases.size() + 1);
            tooltip.add(JEILang.FIRE_CRAFTING_VALID_BLOCKS);

            for (Block block : bases) {
                tooltip.add(Component.literal("- ").append(block.getName()));
            }

            return tooltip;
        }

        return List.of();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<FireCraftingRecipe> recipe, IFocusGroup focuses) {
        IIngredientAcceptor<?> block = builder.addInvisibleIngredients(RecipeIngredientRole.CRAFTING_STATION);
        block.add(Ingredient.of(recipe.value().getAllBaseBlocks().stream()));

        IRecipeSlotBuilder output = builder.addSlot(RecipeIngredientRole.OUTPUT, 88, 39)
                .addRichTooltipCallback((slotView, tooltip) -> {
                    slotView.getDisplayedItemStack().ifPresent(stack -> {
                        // Gross way of getting the index.
                        int index = slotView.getItemStacks().toList().indexOf(stack);
                        if (index < 0) {
                            return;
                        }

                        var result = recipe.value().results().get(index);

                        tooltip.add(TooltipUtil.withArgs(JEILang.FIRE_CRAFTING_CHANCE,
                                Math.round(result.chance() * 100)));

                        if (result.minCount() != result.maxCount()) {
                            tooltip.add(TooltipUtil.withArgs(JEILang.FIRE_CRAFTING_DROPS,
                                    result.minCount() + "-" + result.maxCount()));
                        } else {
                            tooltip.add(TooltipUtil.withArgs(JEILang.FIRE_CRAFTING_DROPS, result.minCount()));
                        }
                    });
                });

        for (var result : recipe.value().results()) {
            output.addItemStack(result.result().copyWithCount(1));
        }

        IRecipeSlotBuilder catalyst = builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, 88, 8)
                .setSlotName("catalyst");
        catalyst.add(Ingredient.of(Items.FLINT_AND_STEEL, EIOFluids.FIRE_WATER.bucket()));
    }

    @Override
    protected void drawExtras(RecipeHolder<FireCraftingRecipe> recipe, IRecipeSlotsView recipeSlotsView,
            GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        List<Block> blocks = recipe.value().getAllBaseBlocks();
        if (blocks.isEmpty()) {
            return;
        }

        Block block = blocks.get(timer.getValue() % blocks.size());

        // The base block with fire on top, as a small 3D scene in the black box of the background. GUI block rendering
        // goes through a picture-in-picture render state since 26.x; its corners are absolute screen positions.
        List<BlockSceneRenderState.Element> elements = new ArrayList<>(2);
        addBlock(elements, block.defaultBlockState(), new Vector3f(-0.5f, -1f, -0.5f));
        addBlock(elements, Blocks.FIRE.defaultBlockState(), new Vector3f(-0.5f, 0f, -0.5f));

        Vector2f topLeft = guiGraphics.pose().transformPosition(SCENE_X0, SCENE_Y0, new Vector2f());
        Vector2f bottomRight = guiGraphics.pose().transformPosition(SCENE_X1, SCENE_Y1, new Vector2f());
        ClientServices.CLIENT.submitPictureInPicture(guiGraphics, new BlockSceneRenderState(elements, new Quaternionf(SCENE_ROTATION),
                Math.round(topLeft.x), Math.round(topLeft.y), Math.round(bottomRight.x), Math.round(bottomRight.y),
                SCENE_SCALE, ClientServices.CLIENT.currentScissor(guiGraphics)));
    }

    private static void addBlock(List<BlockSceneRenderState.Element> output, BlockState state, Vector3f offset) {
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        if (parts.isEmpty()) {
            return;
        }

        output.add((poseStack, collector, camera) -> {
            poseStack.pushPose();
            poseStack.translate(offset.x(), offset.y(), offset.z());
            ClientServices.CLIENT.submitMultiLayerBlockModel(collector, poseStack, parts, false, NO_TINTS, LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        });
    }
}
