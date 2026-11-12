package com.enderio.enderio.fabric.gametest;

import com.enderio.core.platform.fabric.FabricFeatureFlags;
import com.enderio.enderio.EnderIO;
import com.enderio.enderio.init.EIOBlocks;
import com.enderio.enderio.init.EIOFeatureFlags;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.validation.DirectoryValidator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Ender IO's experimental content is behind real feature flags on Fabric (endercore-fabric's
 * {@code FabricFeatureFlags}), off by default as on NeoForge, and the feature packs that enable them are registered.
 */
public class FeatureFlagGameTests {

    @GameTest
    public void customFlagsAreRegisteredUnderNeoForgeIds(GameTestHelper helper) {
        checkFlag(helper, EIOFeatureFlags.ENDERFACE, "enderface");
        checkFlag(helper, EIOFeatureFlags.NIARD, "niard");
        helper.succeed();
    }

    private static void checkFlag(GameTestHelper helper, FeatureFlag flag, String name) {
        helper.assertFalse(flag == FeatureFlags.VANILLA, name + " is a flag of its own");
        helper.assertTrue(FeatureFlags.REGISTRY.allFlags().contains(flag), name + " is in the registry");
        // The world's enabled_features store flags by id; the same ids as NeoForge keep a moved world's experiments.
        helper.assertValueEqual(FeatureFlags.REGISTRY.toNames(FeatureFlagSet.of(flag)), Set.of(EnderIO.rl(name)),
            name + " flag id");
    }

    /**
     * A fresh server pack repository, as a new world or a dedicated server sees it (the game test server itself
     * enables every pack and every flag).
     */
    private static PackRepository freshRepository() {
        try {
            Path dir = Files.createTempDirectory("enderio-feature-packs");
            return ServerPacksSource.createPackRepository(dir, new DirectoryValidator(path -> true));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GameTest
    public void experimentalContentIsOffInANewWorld(GameTestHelper helper) {
        PackRepository packs = freshRepository();
        WorldDataConfiguration config = MinecraftServer.configurePackRepository(packs, WorldDataConfiguration.DEFAULT,
            true, false);
        FeatureFlagSet enabled = config.enabledFeatures();
        helper.assertFalse(enabled.contains(EIOFeatureFlags.ENDERFACE), "enderface enabled in a new world");
        helper.assertFalse(enabled.contains(EIOFeatureFlags.NIARD), "niard enabled in a new world");
        helper.assertFalse(EIOBlocks.ENDERFACE.get().isEnabled(enabled), "the enderface block is enabled");
        helper.assertFalse(EIOBlocks.NIARD.get().isEnabled(enabled), "the niard block is enabled");
        // The block items carry their block's flag, as vanilla's do.
        helper.assertFalse(EIOBlocks.ENDERFACE.asItem().isEnabled(enabled), "the enderface item is enabled");
        helper.assertFalse(EIOBlocks.NIARD.asItem().isEnabled(enabled), "the niard item is enabled");
        helper.assertTrue(EIOBlocks.PAINTED_FENCE.get().isEnabled(enabled), "unflagged blocks stay enabled");
        // The farming station needs no experiment: it has no flag and no pack (it was never tied to them).
        helper.assertTrue(packs.getPack(EnderIO.rl("farming_station").toString()) == null, "farming station pack registered");
        helper.assertFalse(FeatureFlags.REGISTRY.toNames(FeatureFlags.REGISTRY.allFlags()).contains(EnderIO.rl("farming_station")),
            "enderio:farming_station is a feature flag");
        helper.assertTrue(EIOBlocks.FARMING_STATION.get().isEnabled(enabled), "the farming station block is enabled");
        helper.assertTrue(EIOBlocks.FARMING_STATION.asItem().isEnabled(enabled), "the farming station item is enabled");
        for (String name : List.of("enderface", "niard")) {
            String id = EnderIO.rl(name).toString();
            Pack pack = packs.getPack(id);
            helper.assertTrue(pack != null, "feature pack " + id + " registered (ids: " + packs.getAvailableIds() + ")");
            helper.assertValueEqual(pack.getRequestedFeatures(), FeatureFlagSet.of(FabricFeatureFlags.get(
                EnderIO.rl(name))), id + " requested features");
            helper.assertFalse(config.dataPacks().getEnabled().contains(id), id + " is enabled in a new world");
        }

        helper.succeed();
    }

    @GameTest
    public void selectingAFeaturePackEnablesItsFlag(GameTestHelper helper) {
        // What a dedicated server does with initial-enabled-packs=vanilla,enderio:enderface on its first start.
        PackRepository packs = freshRepository();
        var initial = new WorldDataConfiguration(new DataPackConfig(List.of("vanilla", "enderio:enderface"), List.of()),
            FeatureFlags.DEFAULT_FLAGS);
        FeatureFlagSet enabled = MinecraftServer.configurePackRepository(packs, initial, true, false)
            .enabledFeatures();
        helper.assertTrue(enabled.contains(EIOFeatureFlags.ENDERFACE), "enderface enabled by its pack");
        helper.assertFalse(enabled.contains(EIOFeatureFlags.NIARD), "niard enabled by the enderface pack");
        helper.assertTrue(EIOBlocks.ENDERFACE.get().isEnabled(enabled), "the enderface block is enabled");
        helper.assertTrue(EIOBlocks.ENDERFACE.asItem().isEnabled(enabled), "the enderface item is enabled");
        helper.succeed();
    }

    @GameTest
    public void aMovedWorldKeepsItsExperiments(GameTestHelper helper) {
        // A world created on NeoForge with the niard experiment: level.dat names NeoForge's pack id and the flag id.
        CompoundTag stored = new CompoundTag();
        CompoundTag dataPacks = new CompoundTag();
        ListTag enabledPacks = new ListTag();
        enabledPacks.add(StringTag.valueOf("vanilla"));
        enabledPacks.add(StringTag.valueOf("mod/enderio:data/enderio/datapacks/niard"));
        dataPacks.put("Enabled", enabledPacks);
        dataPacks.put("Disabled", new ListTag());
        stored.put("DataPacks", dataPacks);
        ListTag features = new ListTag();
        features.add(StringTag.valueOf("minecraft:vanilla"));
        features.add(StringTag.valueOf("enderio:niard"));
        stored.put(WorldDataConfiguration.ENABLED_FEATURES_ID, features);

        WorldDataConfiguration loaded = WorldDataConfiguration.MAP_CODEC.codec()
            .parse(NbtOps.INSTANCE, stored).getOrThrow();
        helper.assertTrue(loaded.enabledFeatures().contains(EIOFeatureFlags.NIARD), "niard read from level.dat");

        // Loading the world (not init mode): the flag stays although Fabric's pack has another id.
        FeatureFlagSet enabled = MinecraftServer.configurePackRepository(freshRepository(), loaded, false, false)
            .enabledFeatures();
        helper.assertTrue(enabled.contains(EIOFeatureFlags.NIARD), "niard still enabled after loading");

        // And it is written back by id, for NeoForge to read.
        var written = WorldDataConfiguration.MAP_CODEC.codec().encodeStart(NbtOps.INSTANCE,
            new WorldDataConfiguration(loaded.dataPacks(), enabled)).getOrThrow();
        helper.assertTrue(written.toString().contains("enderio:niard"), "niard written back: " + written);
        helper.succeed();
    }
}
