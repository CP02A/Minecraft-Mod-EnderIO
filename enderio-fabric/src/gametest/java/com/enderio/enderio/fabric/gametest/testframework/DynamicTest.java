package com.enderio.enderio.fabric.gametest.testframework;

import com.enderio.enderio.fabric.gametest.testframework.gametest.ExtendedGameTestHelper;
import com.enderio.enderio.fabric.gametest.testframework.gametest.StructureTemplateBuilder;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The part of NeoForge's testframework {@code DynamicTest} that Ender IO's shared game tests use (the Fabric build
 * rewrites {@code net.neoforged.testframework} to this package). A test method registers its structure and its body;
 * {@link com.enderio.enderio.fabric.gametest.SharedGameTests} records both and runs the body as a Fabric game test.
 */
public interface DynamicTest {
    void registerGameTestTemplate(Supplier<StructureTemplateBuilder> builder);

    default void registerGameTestTemplate(StructureTemplateBuilder builder) {
        registerGameTestTemplate(() -> builder);
    }

    <T extends GameTestHelper> void onGameTest(Class<T> helperType, Consumer<T> consumer);

    default void onGameTest(Consumer<ExtendedGameTestHelper> consumer) {
        onGameTest(ExtendedGameTestHelper.class, consumer);
    }
}
