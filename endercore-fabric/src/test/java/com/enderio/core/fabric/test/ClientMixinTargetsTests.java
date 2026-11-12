package com.enderio.core.fabric.test;

import com.enderio.core.platform.fabric.client.ScreenLayers;
import com.enderio.core.platform.fabric.mixin.client.SkullBlockRendererAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loads (without initialising) the targets of endercore's client mixins, so Mixin applies them: with
 * {@code defaultRequire = 1} a missing injection point (e.g. after a Minecraft update) fails here, without starting a
 * client. Runs only where Fabric Loader runs the tests as a client.
 */
public class ClientMixinTargetsTests {

    private static void assumeClient() {
        Assumptions.assumeTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT,
            "client mixins are only applied in a client environment");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "net.minecraft.client.gui.Gui",
        "net.minecraft.client.MouseHandler",
        "net.minecraft.client.player.LocalPlayer",
        "net.minecraft.client.renderer.entity.player.AvatarRenderer",
        "net.minecraft.client.renderer.blockentity.SkullBlockRenderer",
        "net.minecraft.client.gui.screens.inventory.AbstractContainerScreen",
        "net.minecraft.client.resources.model.BlockStateModelLoader",
        "net.minecraft.client.multiplayer.ClientPacketListener",
        "net.minecraft.world.level.chunk.LevelChunk",
    })
    public void mixinTargetLoads(String target) throws ClassNotFoundException {
        assumeClient();
        Class.forName(target, false, ClientMixinTargetsTests.class.getClassLoader());
    }

    @Test
    public void screenLayersAreAddedToGui() throws ClassNotFoundException {
        assumeClient();
        Class<?> gui = Class.forName("net.minecraft.client.gui.Gui", false, ClientMixinTargetsTests.class.getClassLoader());
        assertTrue(ScreenLayers.class.isAssignableFrom(gui));
        Class<?> skulls = Class.forName("net.minecraft.client.renderer.blockentity.SkullBlockRenderer", false,
            ClientMixinTargetsTests.class.getClassLoader());
        assertTrue(SkullBlockRendererAccessor.class.isAssignableFrom(skulls));
    }
}
