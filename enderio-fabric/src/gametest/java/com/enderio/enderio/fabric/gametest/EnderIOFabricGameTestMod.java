package com.enderio.enderio.fabric.gametest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Test content of the Ender IO Fabric game tests ({@code enderio_fabric_gametest}, never part of the published jar):
 * a block that only speaks Team Reborn Energy, as the "other mod" for the energy interop tests (isolation rule 6).
 */
public final class EnderIOFabricGameTestMod implements ModInitializer {
    public static final String MOD_ID = "enderio_fabric_gametest";

    public static Block trSinkBlock;
    public static BlockEntityType<TrSinkBlockEntity> trSink;

    @Override
    public void onInitialize() {
        com.enderio.enderio.gametests.EnderIOTests.register();

        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id("tr_sink"));
        trSinkBlock = Registry.register(BuiltInRegistries.BLOCK, blockKey,
            new TrSinkBlock(BlockBehaviour.Properties.of().setId(blockKey)));
        trSink = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("tr_sink"),
            FabricBlockEntityTypeBuilder.create(TrSinkBlockEntity::new, trSinkBlock).build());
        EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.storage, trSink);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final class TrSinkBlock extends Block implements EntityBlock {
        public TrSinkBlock(BlockBehaviour.Properties properties) {
            super(properties);
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new TrSinkBlockEntity(pos, state);
        }
    }

    public static final class TrSinkBlockEntity extends BlockEntity {
        public final SimpleEnergyStorage storage = new SimpleEnergyStorage(100_000, 100_000, 100_000);

        public TrSinkBlockEntity(BlockPos pos, BlockState state) {
            super(trSink, pos, state);
        }
    }
}
