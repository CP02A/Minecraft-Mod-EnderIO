package com.enderio.enderio.fabric.test;

import com.enderio.core.platform.EnderModelDataProvider;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Applies every enderio client mixin without starting a client (as endercore-fabric's
 * {@code ClientMixinTargetsTests}): loading a target (without initialising it) makes Mixin apply the mixins, and with
 * {@code defaultRequire = 1} a missing injection point fails here. Covers the shared client mixins
 * ({@code enderio.mixins.json}: glider rotation, facade breaking overlay) and the Fabric client glue
 * ({@code enderio.fabric.client.mixins.json}). fabric-loader-junit runs the tests as a client.
 */
public class EnderIOClientMixinTests {
    private static final ClassLoader LOADER = EnderIOClientMixinTests.class.getClassLoader();

    private static void assumeClient() {
        Assumptions.assumeTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT,
            "client mixins are only applied in a client environment");
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name, false, LOADER);
    }

    private static boolean hasEnderIOMember(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods()).anyMatch(m -> m.getName().contains("enderio$"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // Shared client mixins.
        "net.minecraft.client.renderer.entity.LivingEntityRenderer",
        "net.minecraft.client.renderer.extract.LevelExtractor",
        // Fabric client glue.
        "net.minecraft.client.multiplayer.ClientLevel",
        "net.minecraft.client.renderer.LevelEventHandler",
        "net.minecraft.client.Minecraft",
    })
    public void mixinIsApplied(String target) throws ClassNotFoundException {
        assumeClient();
        assertTrue(hasEnderIOMember(load(target)), target + " has no enderio$ handler: mixin not applied");
    }

    /**
     * Every {@link EnderModelDataProvider} block entity gets its model data to Fabric's renderer: it inherits a
     * {@code getRenderData()} from one of the classes {@code ModelDataBlockEntityMixin} targets, not Fabric API's
     * injected interface default (which returns null). Finds the providers in the compiled mod classes.
     */
    @Test
    public void everyModelDataProviderReturnsItsRenderData() throws IOException, NoSuchMethodException {
        assumeClient();
        Path classesDir = Path.of(System.getProperty("enderio.test.classesDir"));
        List<Class<?>> providers = new ArrayList<>();
        try (Stream<Path> files = Files.walk(classesDir.resolve("com/enderio/enderio"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String name = classesDir.relativize(file).toString().replace('\\', '/').replace('/', '.');
                name = name.substring(0, name.length() - ".class".length());
                if (name.contains(".mixin.") || name.contains(".platform.")) {
                    continue;
                }

                Class<?> type;
                try {
                    type = load(name);
                } catch (Throwable t) {
                    // Classes that cannot load in a unit test (optional dependencies) are no block entities here.
                    continue;
                }

                if (BlockEntity.class.isAssignableFrom(type) && EnderModelDataProvider.class.isAssignableFrom(type)) {
                    providers.add(type);
                }
            }
        }

        List<String> names = providers.stream().map(Class::getSimpleName).toList();
        for (String expected : List.of("SinglePaintedBlockEntity", "DoublePaintedBlockEntity", "ConduitBundleBlockEntity",
            "CapacitorBankBlockEntity", "MachineBlockEntity", "LegacyMachineBlockEntity")) {
            assertTrue(names.contains(expected), "model data provider not found: " + expected + " in " + names);
        }

        for (Class<?> type : providers) {
            Class<?> declaring = type.getMethod("getRenderData").getDeclaringClass();
            assertFalse(declaring.isInterface(), type.getName() + " has no getRenderData override");
            assertTrue(EnderModelDataProvider.class.isAssignableFrom(declaring), type.getName());
        }
    }
}
