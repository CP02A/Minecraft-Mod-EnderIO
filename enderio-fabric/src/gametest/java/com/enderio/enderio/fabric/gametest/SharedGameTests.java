package com.enderio.enderio.fabric.gametest;

import com.enderio.enderio.fabric.gametest.testframework.DynamicTest;
import com.enderio.enderio.fabric.gametest.testframework.annotation.RegisterStructureTemplate;
import com.enderio.enderio.fabric.gametest.testframework.gametest.GameTest;
import com.enderio.enderio.fabric.gametest.testframework.gametest.StructureTemplateBuilder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs Ender IO's shared (NeoForge) game test methods as Fabric game tests.
 * <p>
 * The Fabric build copies {@code enderio/src/gametest/java}, rewrites NeoForge's testframework to
 * {@code fabric.gametest.testframework} and generates one Fabric test class per shared test class
 * ({@code fabric.gametest.shared}, task {@code generateSharedGameTestBridges}): each Fabric {@code @GameTest} method
 * names a structure {@code enderio_fabric_gametest:shared/...} and calls {@link #run}. A shared test method is either
 * {@code static void name(DynamicTest test)} (it registers its structure and body on the test) or
 * {@code static void name(SomeHelper helper)} with {@code @GameTest(template = ...)} (the structure comes from a
 * {@code @RegisterStructureTemplate} field or from a structure file).
 * <p>
 * {@code StructureTemplateManagerMixin} asks {@link #template} for the structures.
 */
public final class SharedGameTests {
    public static final String STRUCTURE_PREFIX = "shared/";

    private static final Map<Identifier, Entry> BY_STRUCTURE = new ConcurrentHashMap<>();
    private static final Map<Method, Recorded> RECORDED = new ConcurrentHashMap<>();
    private static final Field TEST_INFO;

    static {
        try {
            TEST_INFO = GameTestHelper.class.getDeclaredField("testInfo");
            TEST_INFO.setAccessible(true);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Entry(Class<?> owner, String method) {
    }

    private record Recorded(@Nullable Supplier<StructureTemplateBuilder> template, Class<? extends GameTestHelper> helperType,
        Consumer<GameTestHelper> body) {
    }

    private SharedGameTests() {
    }

    /** Called by the generated test classes (static initialiser). */
    public static void register(String structure, Class<?> owner, String method) {
        BY_STRUCTURE.put(Identifier.fromNamespaceAndPath(EnderIOFabricGameTestMod.MOD_ID, structure),
            new Entry(owner, method));
    }

    /** The structure of a shared test, or empty if {@code id} is not one. */
    public static Optional<StructureTemplate> template(Identifier id, StructureTemplateManager manager) {
        Entry entry = BY_STRUCTURE.get(id);
        if (entry == null) {
            return Optional.empty();
        }

        Method method = method(entry);
        GameTest gameTest = method.getAnnotation(GameTest.class);
        String template = gameTest != null ? gameTest.template() : "";
        if (!template.isBlank()) {
            Supplier<StructureTemplate> registered = registeredTemplate(entry.owner(), template);
            if (registered != null) {
                return Optional.of(registered.get());
            }

            // Structure files (template = "namespace:path") are named by the generated test directly.
            throw new IllegalStateException("No @RegisterStructureTemplate(\"" + template + "\") in " + entry.owner());
        }

        Recorded recorded = record(method);
        return Optional.of(recorded.template() != null ? recorded.template().get().build()
            : StructureTemplateBuilder.empty(3, 3, 3));
    }

    /** Runs the shared test {@code owner#method} with the helper its body asks for. */
    public static void run(Class<?> owner, String methodName, GameTestHelper vanilla) {
        Method method = method(new Entry(owner, methodName));
        Class<?> parameter = method.getParameterTypes()[0];
        if (parameter == DynamicTest.class) {
            Recorded recorded = record(method);
            recorded.body().accept(helper(recorded.helperType(), vanilla));
            return;
        }

        invoke(method, helper(parameter.asSubclass(GameTestHelper.class), vanilla));
    }

    private static Method method(Entry entry) {
        for (Method method : entry.owner().getDeclaredMethods()) {
            if (method.getName().equals(entry.method()) && Modifier.isStatic(method.getModifiers())
                && method.getParameterCount() == 1) {
                method.setAccessible(true);
                return method;
            }
        }

        throw new IllegalStateException("No test method " + entry.owner().getName() + "#" + entry.method());
    }

    private static Recorded record(Method method) {
        return RECORDED.computeIfAbsent(method, m -> {
            Recorder recorder = new Recorder();
            invoke(m, recorder);
            if (recorder.body == null) {
                throw new IllegalStateException(m + " registered no game test body");
            }

            return new Recorded(recorder.template, recorder.helperType, recorder.body);
        });
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Supplier<StructureTemplate> registeredTemplate(Class<?> owner, String name) {
        for (Field field : owner.getDeclaredFields()) {
            RegisterStructureTemplate annotation = field.getAnnotation(RegisterStructureTemplate.class);
            if (annotation != null && annotation.value().equals(name)) {
                try {
                    field.setAccessible(true);
                    return (Supplier<StructureTemplate>) field.get(null);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }

        return null;
    }

    private static GameTestHelper helper(Class<? extends GameTestHelper> type, GameTestHelper vanilla) {
        if (type == GameTestHelper.class) {
            return vanilla;
        }

        try {
            GameTestInfo info = (GameTestInfo) TEST_INFO.get(vanilla);
            Constructor<? extends GameTestHelper> constructor = type.getDeclaredConstructor(GameTestInfo.class);
            constructor.setAccessible(true);
            return constructor.newInstance(info);
        } catch (InvocationTargetException e) {
            throw rethrow(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create the test helper " + type.getName(), e);
        }
    }

    private static void invoke(Method method, Object argument) {
        try {
            method.invoke(null, argument);
        } catch (InvocationTargetException e) {
            throw rethrow(e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static RuntimeException rethrow(Throwable throwable) {
        if (throwable instanceof RuntimeException runtime) {
            throw runtime;
        }

        if (throwable instanceof Error error) {
            throw error;
        }

        throw new IllegalStateException(throwable);
    }

    /** Records what a {@code DynamicTest} method registers. */
    private static final class Recorder implements DynamicTest {
        private @Nullable Supplier<StructureTemplateBuilder> template;
        private Class<? extends GameTestHelper> helperType = GameTestHelper.class;
        private @Nullable Consumer<GameTestHelper> body;

        @Override
        public void registerGameTestTemplate(Supplier<StructureTemplateBuilder> builder) {
            this.template = builder;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends GameTestHelper> void onGameTest(Class<T> helperType, Consumer<T> consumer) {
            this.helperType = helperType;
            this.body = helper -> consumer.accept((T) helper);
        }
    }
}
