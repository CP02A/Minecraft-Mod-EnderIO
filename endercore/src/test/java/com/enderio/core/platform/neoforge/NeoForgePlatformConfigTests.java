package com.enderio.core.platform.neoforge;

import com.enderio.core.platform.PlatformConfig;
import net.neoforged.fml.config.ModConfig;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class NeoForgePlatformConfigTests {

    @Test
    public void everyConfigTypeMapsToItsNeoForgeNamesake() {
        for (var type : PlatformConfig.ConfigType.values()) {
            assertEquals(type.name(), NeoForgePlatformConfig.toNeoForge(type).name());
        }

        var mapped = Arrays.stream(PlatformConfig.ConfigType.values())
            .map(NeoForgePlatformConfig::toNeoForge)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(ModConfig.Type.class)));
        assertEquals(EnumSet.allOf(ModConfig.Type.class), mapped);
    }
}
