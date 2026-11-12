package com.enderio.modded_conduits.common.modules.appeng;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.BlockLookup;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.AECapabilities;
import appeng.api.ids.AEItemIds;
import appeng.api.util.AEColor;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.EnderIOCapabilities;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitApi;
import com.enderio.enderio.api.conduits.ConduitType;
import com.enderio.enderio.api.conduits.connection.config.ConnectionConfigType;
import com.enderio.enderio.api.conduits.network.node.NodeDataType;
import com.enderio.enderio.api.conduits.network.node.legacy.ConduitDataType;
import com.enderio.enderio.content.conduits.ConduitBlockItem;
import com.enderio.enderio.init.EIOItems;
import com.enderio.modded_conduits.common.modules.ConduitCommonModule;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class AE2ConduitsModule implements ConduitCommonModule {

    public static final AE2ConduitsModule INSTANCE = new AE2ConduitsModule();

    private static final ModLoadedCondition CONDITION = new ModLoadedCondition("ae2");

    /**
     * AE2's {@code AECapabilities.IN_WORLD_GRID_NODE_HOST} as a lookup (same id, type and context, so on NeoForge it is
     * the same capability).
     */
    public static final BlockLookup<IInWorldGridNodeHost, @Nullable Void> IN_WORLD_GRID_NODE_HOST = Services.LOOKUPS
        .block(AECapabilities.IN_WORLD_GRID_NODE_HOST.name(), IInWorldGridNodeHost.class);

    public static final DeferredRegister<ConduitType<?, ?>> CONDUIT_TYPES = DeferredRegister
            .create(EnderIORegistries.CONDUIT_TYPE, EnderIO.MOD_ID);

    public static final DeferredRegister<ConnectionConfigType<?>> CONDUIT_CONNECTION_CONFIG_TYPES = DeferredRegister
            .create(EnderIORegistries.CONDUIT_CONNECTION_CONFIG_TYPE, EnderIO.MOD_ID);

    public static final DeferredRegister<ConduitDataType<?>> CONDUIT_DATA_TYPES = DeferredRegister
            .create(EnderIORegistries.CONDUIT_DATA_TYPE, EnderIO.MOD_ID);

    public static final DeferredRegister<NodeDataType<?>> CONDUIT_NODE_DATA_TYPES = DeferredRegister
            .create(EnderIORegistries.CONDUIT_NODE_DATA_TYPE, EnderIO.MOD_ID);

    public static final DeferredHolder<ConduitType<?, ?>, ConduitType<MEConduit, MEConduitConnectionConfig>> AE2_CONDUIT = CONDUIT_TYPES.register(
            "me",
            () -> ConduitType.builder(MEConduit.CODEC, MEConduitConnectionConfig.TYPE)
                    .exposeCapability(IN_WORLD_GRID_NODE_HOST)
                    .build());

    public static Supplier<ConnectionConfigType<MEConduitConnectionConfig>> CONNECTION_CONFIG = CONDUIT_CONNECTION_CONFIG_TYPES
        .register("me", () -> MEConduitConnectionConfig.TYPE);

    public static final Supplier<ConduitDataType<ConduitInWorldGridNodeHost>> DATA = CONDUIT_DATA_TYPES.register("me",
            () -> new ConduitDataType<>(ConduitInWorldGridNodeHost.CODEC, ConduitInWorldGridNodeHost.STREAM_CODEC,
                    ConduitInWorldGridNodeHost::new));

    public static final Supplier<NodeDataType<MEConduitNodeData>> ME_NODE_DATA = CONDUIT_NODE_DATA_TYPES.register("me",
            () -> MEConduitNodeData.TYPE);

    public static final ResourceKey<Conduit<?, ?>> NORMAL = ResourceKey.create(EnderIORegistries.Keys.CONDUIT,
            EnderIO.rl("me"));
    public static final ResourceKey<Conduit<?, ?>> DENSE = ResourceKey.create(EnderIORegistries.Keys.CONDUIT,
            EnderIO.rl("dense_me"));

    private static final TagKey<Item> COVERED_DENSE_CABLE = ItemTags
            .create(Identifier.fromNamespaceAndPath("ae2", "covered_dense_cable"));
    private static final TagKey<Item> COVERED_CABLE = ItemTags
            .create(Identifier.fromNamespaceAndPath("ae2", "covered_cable"));
    private static final TagKey<Item> GLASS_CABLE = ItemTags
            .create(Identifier.fromNamespaceAndPath("ae2", "glass_cable"));

    static {
        // TODO: 1.22 - remove backward compatibility.
        CONDUIT_TYPES.addAlias(EnderIO.rl("ae2"), AE2_CONDUIT.getId());
    }

    @Override
    public void initialize(IEventBus modEventBus) {
        CONDUIT_TYPES.register(modEventBus);
        CONDUIT_CONNECTION_CONFIG_TYPES.register(modEventBus);
        CONDUIT_DATA_TYPES.register(modEventBus);
        CONDUIT_NODE_DATA_TYPES.register(modEventBus);

        // The facade item is resolved when the lookups are registered (AE2's items are registered by then).
        EnderIOCapabilities.CONDUIT_FACADE_PROVIDER.registerItems(AE2ConduitFacadeProvider.PROVIDER,
            List.of(() -> BuiltInRegistries.ITEM.getValue(AEItemIds.FACADE)));
    }

    @Override
    public void bootstrapConduits(BootstrapContext<Conduit<?, ?>> context) {
        context.register(NORMAL,
                new MEConduit(EnderIO.rl("block/conduit/me"), Component.translatable(ConduitApi.INSTANCE.makeDescriptionId(NORMAL)),
                    AEColor.TRANSPARENT, false), CONDITION);
        context.register(DENSE,
                new MEConduit(EnderIO.rl("block/conduit/dense_me"), Component.translatable(ConduitApi.INSTANCE.makeDescriptionId(DENSE)),
                    AEColor.TRANSPARENT, true), CONDITION);

        // TODO: Colored ME conduit.
    }

    @Override
    public void buildRecipes(RecipeOutput recipeOutput) {
        var items = recipeOutput.lookup(Registries.ITEM);
        var conduits = recipeOutput.lookup(EnderIORegistries.Keys.CONDUIT);

        var normalConduit = conduits.getOrThrow(NORMAL);
        var denseConduit = conduits.getOrThrow(DENSE);

        ShapedRecipeBuilder.shaped(items, RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(normalConduit, 3))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', COVERED_CABLE)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput.withConditions(CONDITION), recipeKey("ae_covered_cable"));

        ShapedRecipeBuilder.shaped(items, RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(normalConduit, 3))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', GLASS_CABLE)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput.withConditions(CONDITION), recipeKey("ae_glass_cable"));

        ShapedRecipeBuilder.shaped(items, RecipeCategory.BUILDING_BLOCKS, ConduitBlockItem.templateFor(denseConduit, 3))
                .pattern("BBB")
                .pattern("III")
                .pattern("BBB")
                .define('B', EIOItems.CONDUIT_BINDER)
                .define('I', COVERED_DENSE_CABLE)
                .unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(EIOItems.CONDUIT_BINDER))
                .save(recipeOutput.withConditions(CONDITION), recipeKey("ae_covered_dense_cable"));
    }

    private static ResourceKey<Recipe<?>> recipeKey(String path) {
        return ResourceKey.create(Registries.RECIPE, EnderIO.rl(path));
    }
}
