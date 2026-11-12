package com.enderio.core.platform;

/**
 * Key of a value in {@link EnderModelData}. Compared by identity, so keep one instance per property in a constant.
 * <p>
 * Loader-neutral replacement for NeoForge's {@code ModelProperty}.
 *
 * @param <T> the value type.
 */
public final class EnderModelProperty<T> {
    private final String name;

    /**
     * @param name a name for debugging only; it need not be unique.
     */
    public EnderModelProperty(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return "EnderModelProperty[" + name + "]";
    }
}
