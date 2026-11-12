package com.enderio.core.shim.neoforged.neoforge.registries;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Fabric shim of NeoForge's {@code DeferredHolder}: a reference to a registry entry by key, usable before the entry is
 * registered. Written for Ender IO against the public NeoForge API shape (isolation rule 1); shared code compiles
 * against the real class on NeoForge and against this one on Fabric.
 * <p>
 * The holder resolves the entry lazily through {@link BuiltInRegistries#REGISTRY}. Like NeoForge's, it is a
 * {@link Holder.Reference} so it can be passed wherever vanilla expects a holder; every {@link Holder} method delegates
 * to the registry's own holder once bound.
 */
public class DeferredHolder<R, T extends R> extends Holder.Reference<R> implements Supplier<T> {
    private final ResourceKey<R> key;
    @Nullable
    private Holder<R> holder;

    public static <R, T extends R> DeferredHolder<R, T> create(ResourceKey<? extends Registry<R>> registryKey,
        Identifier valueName) {
        return create(ResourceKey.create(registryKey, valueName));
    }

    public static <R, T extends R> DeferredHolder<R, T> create(Identifier registryName, Identifier valueName) {
        return create(ResourceKey.createRegistryKey(registryName), valueName);
    }

    public static <R, T extends R> DeferredHolder<R, T> create(ResourceKey<R> key) {
        return new DeferredHolder<>(key);
    }

    protected DeferredHolder(ResourceKey<R> key) {
        super(Holder.Reference.Type.STAND_ALONE, owner(key), Objects.requireNonNull(key, "key"), null);
        this.key = key;
        bind(false);
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static <R> HolderOwner<R> owner(ResourceKey<R> key) {
        Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(key.registry());
        return registry instanceof HolderOwner<?> owner ? (HolderOwner<R>) owner : null;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private Registry<R> registry() {
        return (Registry<R>) BuiltInRegistries.REGISTRY.getValue(key.registry());
    }

    /**
     * Binds to the registry's holder if the entry exists.
     *
     * @param throwOnMissing throw if the registry or the entry does not exist (yet).
     */
    protected final void bind(boolean throwOnMissing) {
        if (holder != null) {
            return;
        }

        Registry<R> registry = registry();
        if (registry != null) {
            holder = registry.get(key).orElse(null);
        } else if (throwOnMissing) {
            throw new IllegalStateException("Registry not present for " + this + ": " + key.registry());
        }

        if (throwOnMissing && holder == null) {
            throw new IllegalStateException("Registry entry not present: " + key);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public T value() {
        bind(true);
        return (T) Objects.requireNonNull(holder, () -> "Trying to access unbound value: " + key).value();
    }

    @Override
    public T get() {
        return value();
    }

    public Optional<T> asOptional() {
        return isBound() ? Optional.of(value()) : Optional.empty();
    }

    @Override
    public ResourceKey<R> key() {
        return key;
    }

    public Identifier getId() {
        return key.identifier();
    }

    /**
     * @return the registry's holder this one delegates to; throws if the entry is not registered yet.
     */
    public Holder<R> getDelegate() {
        bind(true);
        return Objects.requireNonNull(holder);
    }

    @Override
    public boolean isBound() {
        bind(false);
        return holder != null && holder.isBound();
    }

    @Override
    public boolean areComponentsBound() {
        bind(false);
        return holder != null && holder.areComponentsBound();
    }

    @Override
    public DataComponentMap components() {
        return getDelegate().components();
    }

    @Override
    public boolean is(Identifier id) {
        return key.identifier().equals(id);
    }

    @Override
    public boolean is(ResourceKey<R> resourceKey) {
        return key.equals(resourceKey);
    }

    @Override
    public boolean is(Predicate<ResourceKey<R>> predicate) {
        return predicate.test(key);
    }

    @Override
    public boolean is(TagKey<R> tag) {
        bind(false);
        return holder != null && holder.is(tag);
    }

    @Override
    public boolean is(Holder<R> other) {
        bind(false);
        return holder != null && holder.is(other);
    }

    @Override
    public Stream<TagKey<R>> tags() {
        bind(false);
        return holder != null ? holder.tags() : Stream.empty();
    }

    @Override
    public Either<ResourceKey<R>, R> unwrap() {
        return Either.left(key);
    }

    @Override
    public Optional<ResourceKey<R>> unwrapKey() {
        return Optional.of(key);
    }

    @Override
    public Holder.Kind kind() {
        return Holder.Kind.REFERENCE;
    }

    @Override
    public boolean canSerializeIn(HolderOwner<R> owner) {
        bind(false);
        return holder != null && holder.canSerializeIn(owner);
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof Holder<?> other && other.kind() == Holder.Kind.REFERENCE
            && other.unwrapKey().map(key::equals).orElse(false);
    }

    @Override
    public int hashCode() {
        return key.hashCode();
    }

    @Override
    public String toString() {
        return "DeferredHolder{" + key + "}";
    }
}
