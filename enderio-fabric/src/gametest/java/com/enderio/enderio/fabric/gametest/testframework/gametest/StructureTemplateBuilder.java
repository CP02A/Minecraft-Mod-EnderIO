package com.enderio.enderio.fabric.gametest.testframework.gametest;

import com.google.common.base.Suppliers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * NeoForge testframework's {@code StructureTemplateBuilder}: a structure built in code. NeoForge sets the template's
 * private fields by reflection; this version writes the structure NBT format and loads it with
 * {@link StructureTemplate#load}, which needs the block registry, so {@link #build()} is called when the structure is
 * first loaded ({@code StructureTemplateManagerMixin}).
 */
public class StructureTemplateBuilder {
    private final Vec3i size;
    private final Map<BlockPos, Entry> blocks = new LinkedHashMap<>();

    private record Entry(BlockState state, @Nullable CompoundTag nbt) {
    }

    private StructureTemplateBuilder(Vec3i size) {
        this.size = size;
    }

    public static StructureTemplateBuilder withSize(int length, int height, int width) {
        return new StructureTemplateBuilder(new Vec3i(length, height, width))
            .fill(0, 0, 0, length - 1, height - 1, width - 1, Blocks.AIR.defaultBlockState());
    }

    public static StructureTemplate empty(int length, int height, int width) {
        return withSize(length, height, width).build();
    }

    public static Supplier<StructureTemplate> lazy(int length, int height, int width,
        UnaryOperator<StructureTemplateBuilder> consumer) {
        return Suppliers.memoize(() -> consumer.apply(withSize(length, height, width)).build());
    }

    public StructureTemplateBuilder set(int x, int y, int z, BlockState state, @Nullable CompoundTag nbt) {
        if (x < 0 || y < 0 || z < 0 || x >= size.getX() || y >= size.getY() || z >= size.getZ()) {
            throw new IllegalArgumentException("Block position is out of template bounds");
        }

        blocks.put(new BlockPos(x, y, z), new Entry(state, nbt));
        return this;
    }

    public StructureTemplateBuilder set(int x, int y, int z, BlockState state) {
        return set(x, y, z, state, null);
    }

    public StructureTemplateBuilder fill(int x, int y, int z, int toX, int toY, int toZ, BlockState state) {
        for (int x1 = x; x1 <= toX; x1++) {
            for (int y1 = y; y1 <= toY; y1++) {
                for (int z1 = z; z1 <= toZ; z1++) {
                    set(x1, y1, z1, state, null);
                }
            }
        }

        return this;
    }

    public StructureTemplateBuilder fill(int x, int y, int z, int toX, int toY, int toZ,
        net.minecraft.world.level.block.Block block) {
        return fill(x, y, z, toX, toY, toZ, block.defaultBlockState());
    }

    /** The structure as NBT (the {@code .nbt} structure file format). */
    public CompoundTag toTag() {
        List<BlockState> palette = new ArrayList<>();
        ListTag blockList = new ListTag();
        blocks.entrySet().stream()
            .sorted((a, b) -> {
                BlockPos p = a.getKey();
                BlockPos q = b.getKey();
                int c = Integer.compare(p.getY(), q.getY());
                if (c == 0) {
                    c = Integer.compare(p.getX(), q.getX());
                }

                return c == 0 ? Integer.compare(p.getZ(), q.getZ()) : c;
            })
            .forEach(entry -> {
                int index = palette.indexOf(entry.getValue().state());
                if (index < 0) {
                    index = palette.size();
                    palette.add(entry.getValue().state());
                }

                CompoundTag block = new CompoundTag();
                block.put("pos", intList(entry.getKey().getX(), entry.getKey().getY(), entry.getKey().getZ()));
                block.putInt("state", index);
                if (entry.getValue().nbt() != null) {
                    block.put("nbt", entry.getValue().nbt().copy());
                }

                blockList.add(block);
            });

        ListTag paletteList = new ListTag();
        palette.forEach(state -> paletteList.add(NbtUtils.writeBlockState(state)));

        CompoundTag tag = new CompoundTag();
        tag.put("size", intList(size.getX(), size.getY(), size.getZ()));
        tag.put("palette", paletteList);
        tag.put("blocks", blockList);
        tag.put("entities", new ListTag());
        return NbtUtils.addCurrentDataVersion(tag);
    }

    public StructureTemplate build() {
        StructureTemplate template = new StructureTemplate();
        template.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK, toTag());
        return template;
    }

    private static ListTag intList(int... values) {
        ListTag list = new ListTag();
        for (int value : values) {
            list.add(IntTag.valueOf(value));
        }

        return list;
    }
}
