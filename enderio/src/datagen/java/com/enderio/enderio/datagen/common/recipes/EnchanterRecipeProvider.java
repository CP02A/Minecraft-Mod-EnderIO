package com.enderio.enderio.datagen.common.recipes;

import com.enderio.core.data.recipe.SubRecipeProvider;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.content.enchanter.EnchanterRecipe;
import com.enderio.enderio.foundation.tag.EIOTags;
import com.enderio.enderio.init.EIOItems;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

public class EnchanterRecipeProvider extends SubRecipeProvider {

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        // We know that the registries are now available.
        HolderGetter<Enchantment> enchantmentRegistry = lookup(Registries.ENCHANTMENT);

        // vanilla
        build(enchantmentRegistry, Enchantments.PROTECTION, sized(EIOTags.Items.INGOTS_DARK_STEEL, 16), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.FIRE_PROTECTION, sized(Items.MAGMA_CREAM, 16), 1,
                recipeOutput); // TODO
        build(enchantmentRegistry, Enchantments.FEATHER_FALLING, sized(Tags.Items.FEATHERS, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.BLAST_PROTECTION, sized(Items.GUNPOWDER, 16), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.PROJECTILE_PROTECTION, sized(Tags.Items.LEATHERS, 16), 1,
                recipeOutput);// change arrow->leather?
        build(enchantmentRegistry, Enchantments.RESPIRATION, sized(Items.GLASS_BOTTLE, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.AQUA_AFFINITY, sized(Items.LILY_PAD, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.DEPTH_STRIDER, sized(Items.PRISMARINE_SHARD, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.FROST_WALKER, sized(Items.ICE, 16), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.THORNS, sized(Items.ROSE_BUSH, 4), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.SHARPNESS, sized(Tags.Items.GEMS_QUARTZ, 12), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.SMITE, sized(Items.ROTTEN_FLESH, 12), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.BANE_OF_ARTHROPODS, sized(Items.SPIDER_EYE, 12), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.KNOCKBACK, sized(Items.PISTON, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.FIRE_ASPECT, sized(Items.BLAZE_ROD, 8), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.LOOTING, sized(Items.SKELETON_SKULL, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.EFFICIENCY, sized(Tags.Items.DUSTS_REDSTONE, 12), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.SILK_TOUCH, sized(Tags.Items.SLIME_BALLS, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.UNBREAKING, sized(Tags.Items.OBSIDIANS, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.MENDING, sized(EIOItems.VOID_VIAL.get(), 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.FORTUNE, sized(Tags.Items.GEMS_EMERALD, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.POWER, sized(Items.FLINT, 12), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.PUNCH, sized(Tags.Items.STRINGS, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.FLAME, sized(Tags.Items.NETHERRACKS, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.INFINITY, sized(EIOTags.Items.DUSTS_GRAINS_OF_INFINITY, 1),
                1, recipeOutput);
        build(enchantmentRegistry, Enchantments.LUCK_OF_THE_SEA, sized(Tags.Items.GEMS_LAPIS, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.LURE, sized(ItemTags.FISHES, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.SWEEPING_EDGE, sized(Tags.Items.INGOTS_IRON, 8), 1,
                recipeOutput);
        // new
        build(enchantmentRegistry, Enchantments.CHANNELING, sized(Items.LIGHTNING_ROD.weathering().unaffected(), 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.IMPALING, sized(Tags.Items.STORAGE_BLOCKS_IRON, 1), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.LOYALTY, sized(Items.LEAD, 1), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.MULTISHOT, sized(ItemTags.ARROWS, 16), 1, recipeOutput);// TODO
        build(enchantmentRegistry, Enchantments.PIERCING, sized(Tags.Items.GEMS_PRISMARINE, 8), 1,
                recipeOutput);
        build(enchantmentRegistry, Enchantments.QUICK_CHARGE, sized(Items.SUGAR, 16), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.RIPTIDE, sized(Items.FIREWORK_ROCKET, 8), 1, recipeOutput);
        build(enchantmentRegistry, Enchantments.SOUL_SPEED, sized(Items.SOUL_SOIL, 16), 1, recipeOutput);
    }

    protected void build(HolderGetter<Enchantment> enchantmentRegistry, ResourceKey<Enchantment> enchantment,
            SizedIngredient input, int levelModifier, RecipeOutput recipeOutput) {
        build(enchantmentRegistry.getOrThrow(enchantment), input, levelModifier, recipeOutput);
    }

    protected void build(Holder<Enchantment> enchantment, SizedIngredient input, int levelModifier,
            RecipeOutput recipeOutput) {
        recipeOutput.accept(recipeKey(EnderIO.rl("enchanting/" + enchantment.getKey().identifier().getPath())),
                new EnchanterRecipe(enchantment, levelModifier, input), null);
    }

}
