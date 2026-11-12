package com.enderio.core.fabric.test;

import com.enderio.core.shim.neoforged.neoforge.common.Tags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalFluidTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Isolation rule 6: the {@code Tags} shim uses the shared {@code c:} convention tags, the same ids as Fabric API's
 * {@code Conventional*Tags}, so Ender IO and other Fabric mods see the same tag contents.
 */
public class TagsShimTests {

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    public void sameIdsAsFabricConventionTags() {
        assertEquals(ConventionalItemTags.IRON_INGOTS, Tags.Items.INGOTS_IRON);
        assertEquals(ConventionalItemTags.REDSTONE_DUSTS, Tags.Items.DUSTS_REDSTONE);
        assertEquals(ConventionalItemTags.BLACK_DYES, Tags.Items.DYES_BLACK);
        assertEquals(ConventionalItemTags.ORES, Tags.Items.ORES);
        assertEquals(ConventionalBlockTags.ORES, Tags.Blocks.ORES);
        assertEquals(ConventionalFluidTags.WATER, Tags.Fluids.WATER);
        assertEquals(ConventionalFluidTags.EXPERIENCE, Tags.Fluids.EXPERIENCE);
        assertEquals(ConventionalEntityTypeTags.BOSSES, Tags.EntityTypes.BOSSES);
    }

    /**
     * Most of Fabric's convention item tags exist in the shim under the same id (the two lists are maintained
     * separately, so a few differ in either direction).
     */
    @Test
    public void mostFabricItemTagsAreCovered() throws IllegalAccessException {
        Set<Identifier> shim = ids(Tags.Items.class);
        Set<Identifier> fabric = ids(ConventionalItemTags.class);
        Set<Identifier> common = new HashSet<>(fabric);
        common.retainAll(shim);
        assertTrue(common.size() * 10 >= fabric.size() * 8,
            "only " + common.size() + " of " + fabric.size() + " Fabric convention item tags are in the shim");
    }

    @Test
    public void onlyConventionAndNeoForgeNamespaces() throws IllegalAccessException {
        for (Class<?> nested : Tags.class.getDeclaredClasses()) {
            for (Identifier id : ids(nested)) {
                assertTrue(id.getNamespace().equals("c") || id.getNamespace().equals("neoforge"), id::toString);
            }
        }
    }

    @Test
    public void translationKey() {
        assertEquals("tag.item.c.ingots.iron", Tags.getTagTranslationKey(Tags.Items.INGOTS_IRON));
    }

    private static Set<Identifier> ids(Class<?> holder) throws IllegalAccessException {
        Set<Identifier> ids = new HashSet<>();
        for (Field field : holder.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == TagKey.class) {
                field.setAccessible(true);
                ids.add(((TagKey<?>) field.get(null)).location());
            }
        }

        return ids;
    }
}
