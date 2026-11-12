package com.enderio.enderio.platform.fabric;

import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * One NeoForge extension method (for example {@code IBlockExtension#getLightEmission(state, level, pos)}) as Ender IO's
 * shared classes override it. On Fabric those methods are plain methods (the build drops their {@code @Override}, see
 * {@code neoForgeExtensionOverrides} in {@code enderio-fabric/build.gradle.kts}) that vanilla never calls; the Fabric
 * glue calls them through this lookup instead, so no list of overriding classes has to be kept in sync.
 * <p>
 * Only methods declared by Ender IO classes ({@code com.enderio.}) count: another mod's method with the same name is
 * never called. The result is cached per class ({@link ClassValue}), so the check is cheap on hot paths (light
 * engine, neighbour updates).
 */
public final class ExtensionOverride {
    private static final String OWN_PACKAGE = "com.enderio.";

    private final String name;
    private final MethodType type;
    private final ClassValue<MethodHandle> handles = new ClassValue<>() {
        @Override
        protected @Nullable MethodHandle computeValue(Class<?> owner) {
            return find(owner);
        }
    };

    /**
     * @param name the extension method's name
     * @param returnType its return type
     * @param parameterTypes its parameter types (without the receiver)
     */
    public ExtensionOverride(String name, Class<?> returnType, Class<?>... parameterTypes) {
        this.name = name;
        this.type = MethodType.methodType(returnType, parameterTypes);
    }

    /** Whether {@code owner} (a block or item class) overrides the extension method. */
    public boolean isOverriddenBy(Object owner) {
        return handles.get(owner.getClass()) != null;
    }

    /**
     * The override for {@code owner}'s class, with the receiver as first parameter, or null if it has none.
     */
    public @Nullable MethodHandle handle(Object owner) {
        return handles.get(owner.getClass());
    }

    private @Nullable MethodHandle find(Class<?> owner) {
        // Most specific declaration first; stop at classes that are not Ender IO's (vanilla, Fabric API).
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            if (!c.getName().startsWith(OWN_PACKAGE)) {
                continue;
            }

            Method method;
            try {
                method = c.getDeclaredMethod(name, type.parameterArray());
            } catch (NoSuchMethodException e) {
                continue;
            }

            if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != type.returnType()) {
                continue;
            }

            try {
                method.setAccessible(true);
                return MethodHandles.lookup().unreflect(method);
            } catch (ReflectiveOperationException | RuntimeException e) {
                throw new IllegalStateException("Cannot access " + c.getName() + "#" + name, e);
            }
        }

        return null;
    }

    /** Rethrows what an override threw (they declare no checked exceptions). */
    static RuntimeException rethrow(Throwable throwable) {
        if (throwable instanceof RuntimeException runtime) {
            throw runtime;
        }

        if (throwable instanceof Error error) {
            throw error;
        }

        throw new IllegalStateException(throwable);
    }
}
