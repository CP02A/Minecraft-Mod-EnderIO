package com.enderio.core.platform.neoforge;

import com.enderio.core.common.recipes.EnderIngredient;
import com.enderio.core.common.recipes.EnderIngredientType;
import com.enderio.core.platform.PendingRegistrations;
import com.enderio.core.platform.PlatformIngredients;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * One NeoForge {@link IngredientType} per {@link EnderIngredientType} (same id and codec), registered in
 * {@code RegisterEvent} (see {@link NeoForgeModBusHooks}); ingredients are wrapped in an {@link Adapter}.
 */
public final class NeoForgePlatformIngredients implements PlatformIngredients {
    static final PendingRegistrations<Registered<?>> TYPES = new PendingRegistrations<>("ingredient types");
    private static final Map<EnderIngredientType<?>, IngredientType<Adapter>> NATIVE_TYPES = new ConcurrentHashMap<>();

    record Registered<T extends EnderIngredient>(EnderIngredientType<T> type, IngredientType<Adapter> nativeType) {
    }

    @Override
    public void register(EnderIngredientType<?> type) {
        var registered = create(type);
        if (NATIVE_TYPES.putIfAbsent(type, registered.nativeType()) != null) {
            throw new IllegalStateException("Ingredient type " + type.id() + " is already registered");
        }

        TYPES.add(registered);
    }

    @Override
    public Ingredient toVanilla(EnderIngredient ingredient) {
        return new Adapter(ingredient).toVanilla();
    }

    @Override
    public @Nullable EnderIngredient unwrap(Ingredient ingredient) {
        return ingredient.getCustomIngredient() instanceof Adapter adapter ? adapter.ingredient() : null;
    }

    /**
     * @return the NeoForge type of a registered Ender IO type.
     */
    public static IngredientType<?> nativeType(EnderIngredientType<?> type) {
        return Objects.requireNonNull(NATIVE_TYPES.get(type), () -> "Ingredient type " + type.id()
            + " is not registered");
    }

    @SuppressWarnings("unchecked")
    private static <T extends EnderIngredient> Registered<T> create(EnderIngredientType<T> type) {
        StreamCodec<RegistryFriendlyByteBuf, T> streamCodec = (StreamCodec<RegistryFriendlyByteBuf, T>) type
            .streamCodec();
        var nativeType = new IngredientType<>(
            type.codec().xmap(Adapter::new, adapter -> (T) adapter.ingredient()),
            streamCodec.map(Adapter::new, adapter -> (T) adapter.ingredient()));
        return new Registered<>(type, nativeType);
    }

    /**
     * The NeoForge custom ingredient for an {@link EnderIngredient}. Equal when the wrapped ingredients are.
     */
    public record Adapter(EnderIngredient ingredient) implements ICustomIngredient {
        @Override
        public boolean test(ItemStack stack) {
            return ingredient.test(stack);
        }

        @Override
        public Stream<Holder<Item>> items() {
            return ingredient.items();
        }

        @Override
        public boolean isSimple() {
            return ingredient.isSimple();
        }

        @Override
        public IngredientType<?> getType() {
            return nativeType(ingredient.type());
        }

        @Override
        public SlotDisplay display() {
            return ingredient.display();
        }
    }
}
