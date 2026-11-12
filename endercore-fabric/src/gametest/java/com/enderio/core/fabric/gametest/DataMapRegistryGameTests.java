package com.enderio.core.fabric.gametest;

import com.enderio.core.platform.DataMapSpec;
import com.enderio.core.platform.Services;
import com.enderio.core.platform.fabric.FabricPlatformDataMaps;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Fabric implementations of {@code Services.DATA_MAPS}, {@code REGISTRIES} and {@code GAMEPLAY}.
 */
public class DataMapRegistryGameTests {
    private static final DataMapSpec<Item, Integer> SPEC = DataMapSpec
        .of(Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "unregistered"), Registries.ITEM, Codec.INT)
        .withRemover();

    @GameTest
    public void dataMapLoadsFromDataPack(GameTestHelper helper) {
        var map = EnderCoreGameTestMod.TEST_VALUES;
        helper.assertValueEqual(map.get(Items.STONE.builtInRegistryHolder()), 5, "plain value");
        helper.assertValueEqual(map.get(Items.DIRT.builtInRegistryHolder()), 7, "{value, replace} value");
        helper.assertValueEqual(map.get(Items.BIRCH_LOG.builtInRegistryHolder()), 2, "value from #minecraft:logs");
        helper.assertTrue(map.get(Items.OAK_LOG.builtInRegistryHolder()) == null, "removed by a remover");
        helper.assertTrue(map.get(Items.DIAMOND.builtInRegistryHolder()) == null, "no value");
        helper.assertTrue(map.all(BuiltInRegistries.ITEM).containsKey(ResourceKey.create(Registries.ITEM,
            Identifier.withDefaultNamespace("stone"))), "all() contains stone");
        helper.assertValueEqual(FabricPlatformDataMaps.fileLocation(SPEC),
            Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "data_maps/item/unregistered.json"),
            "NeoForge file location");
        helper.succeed();
    }

    @GameTest
    public void dataMapFilesStackLikeNeoForge(GameTestHelper helper) {
        List<JsonElement> files = List.of(
            json("{\"values\": {\"minecraft:stone\": 1, \"minecraft:dirt\": 1, \"#minecraft:logs\": 3}}"),
            // Later pack: overrides one value, removes a tag and an id.
            json("{\"values\": {\"minecraft:stone\": {\"value\": 2}}, \"remove\": [\"#minecraft:logs\", \"minecraft:dirt\"]}"),
            // Broken file: skipped as a whole.
            json("{\"values\": {\"minecraft:gravel\": \"not a number\"}}"),
            json("{\"values\": {\"minecraft:birch_log\": 4}}"));
        var ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        Map<ResourceKey<Item>, Integer> values = FabricPlatformDataMaps.build(SPEC, files, BuiltInRegistries.ITEM, ops);
        helper.assertValueEqual(values, Map.of(key(Items.STONE), 2, key(Items.BIRCH_LOG), 4), "stacked values");

        // "replace": true drops everything earlier packs set.
        var replaced = FabricPlatformDataMaps.build(SPEC, List.of(
            json("{\"values\": {\"minecraft:stone\": 1}}"),
            json("{\"replace\": true, \"values\": {\"minecraft:dirt\": 6}}")), BuiltInRegistries.ITEM, ops);
        helper.assertValueEqual(replaced, Map.of(key(Items.DIRT), 6), "replaced values");

        // Removers need DataMapSpec#withRemover.
        var plain = DataMapSpec.of(SPEC.id(), Registries.ITEM, Codec.INT);
        var notRemovable = FabricPlatformDataMaps.build(plain, List.of(
            json("{\"values\": {\"minecraft:stone\": 1}}"),
            json("{\"remove\": {\"minecraft:stone\": {}}}")), BuiltInRegistries.ITEM, ops);
        helper.assertValueEqual(notRemovable, Map.of(key(Items.STONE), 1), "remover object rejected");
        helper.succeed();
    }

    @GameTest
    public void dataMapSyncPayloadRoundTrips(GameTestHelper helper) {
        var payload = new FabricPlatformDataMaps.SyncPayload(EnderCoreGameTestMod.TEST_VALUES.id(),
            Map.of(key(Items.STONE), 5, key(Items.DIRT), 7));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        FabricPlatformDataMaps.SyncPayload.STREAM_CODEC.encode(buf, payload);
        var decoded = FabricPlatformDataMaps.SyncPayload.STREAM_CODEC.decode(buf);
        helper.assertValueEqual(decoded, payload, "decoded payload");
        helper.succeed();
    }

    @GameTest
    public void customRegistriesAreCreated(GameTestHelper helper) {
        helper.assertValueEqual(BuiltInRegistries.REGISTRY.getValue(EnderCoreGameTestMod.SYNCED_REGISTRY_KEY.identifier()),
            EnderCoreGameTestMod.SYNCED_REGISTRY, "synced registry in the root registry");
        helper.assertValueEqual(BuiltInRegistries.REGISTRY.getValue(EnderCoreGameTestMod.LOCAL_REGISTRY_KEY.identifier()),
            EnderCoreGameTestMod.LOCAL_REGISTRY, "local registry in the root registry");
        helper.assertTrue(RegistryAttributeHolder.get(EnderCoreGameTestMod.SYNCED_REGISTRY).hasAttribute(RegistryAttribute.SYNCED),
            "synced registry is SYNCED");
        helper.assertFalse(RegistryAttributeHolder.get(EnderCoreGameTestMod.LOCAL_REGISTRY).hasAttribute(RegistryAttribute.SYNCED),
            "local registry is not SYNCED");
        helper.assertValueEqual(EnderCoreGameTestMod.SYNCED_REGISTRY.getValue(
                Identifier.fromNamespaceAndPath(EnderCoreGameTestMod.MOD_ID, "first")),
            EnderCoreGameTestMod.FIRST_ENTRY.get(), "entry registered through DeferredRegister");
        helper.succeed();
    }

    @GameTest
    public void gameplayHooks(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.fromString("41C82C87-7AfB-4024-BA57-13D2C99CAE77"), "[EnderCoreTest]");
        var player = Services.GAMEPLAY.createFakePlayer(level, profile);
        helper.assertTrue(player instanceof FakePlayer, "Fabric fake player");
        helper.assertValueEqual(player, Services.GAMEPLAY.createFakePlayer(level, profile), "cached per profile");
        helper.assertFalse(Services.GAMEPLAY.isSpecialPlantable(Items.WHEAT_SEEDS), "no special plantables");

        var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.SPAWNER);
        helper.assertTrue(zombie != null, "zombie created");
        helper.assertTrue(Services.GAMEPLAY.finalizeSpawnerSpawn(zombie, level,
            level.getCurrentDifficultyAt(helper.absolutePos(net.minecraft.core.BlockPos.ZERO)), EntitySpawnReason.SPAWNER,
            null, true), "spawn not cancelled");
        zombie.discard();

        // Fluid fire hooks: no event on Fabric, vanilla flammability.
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var fire = net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState();
        helper.assertValueEqual(Services.GAMEPLAY.onFluidPlaceBlock(level, pos.above(), pos, fire), fire,
            "placed block unchanged");
        helper.assertTrue(Services.GAMEPLAY.isIgnitedByLava(
            net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), level, pos,
            net.minecraft.core.Direction.UP), "planks catch fire from lava");
        helper.assertFalse(Services.GAMEPLAY.isIgnitedByLava(
            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), level, pos,
            net.minecraft.core.Direction.UP), "stone does not");

        // No queried-stack loot parameter on Fabric: the builder comes back unchanged and still builds.
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                net.minecraft.world.phys.Vec3.atCenterOf(pos));
        helper.assertTrue(Services.GAMEPLAY.withQueriedStack(params, new net.minecraft.world.item.ItemStack(
            Items.COAL)) == params, "same builder");
        params.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.COMMAND);
        helper.succeed();
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private static ResourceKey<Item> key(Item item) {
        return item.builtInRegistryHolder().key();
    }
}
