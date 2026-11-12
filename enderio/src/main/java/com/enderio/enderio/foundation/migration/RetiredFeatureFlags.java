package com.enderio.enderio.foundation.migration;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import net.minecraft.world.level.WorldDataConfiguration;
import org.slf4j.Logger;

import java.util.List;
import java.util.Set;

/**
 * Feature flags Ender IO declared once and no longer does, removed from a world's {@code level.dat} before it is read.
 * <p>
 * Vanilla reads {@code enabled_features} leniently: one unknown id makes it fall back to the default flags, so a world
 * that had {@code enderio:farming_station} enabled would also lose every other experiment it had (e.g.
 * {@code enderio:niard}), and the feature packs of those would be disabled on load. Dropping the retired ids keeps the
 * others. The retired feature pack itself is just missing: vanilla logs "Missing data pack".
 * <p>
 * Applied by {@code LevelStorageSourceMixin} to {@code LevelStorageSource#readDataConfig} (singleplayer and dedicated
 * servers, both loaders).
 */
public final class RetiredFeatureFlags {
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * {@code enderio:farming_station}: an experiment the farming station block was never tied to (also on 1.21.1). The
     * farming station is always available.
     */
    public static final Set<String> RETIRED = Set.of("enderio:farming_station");

    private RetiredFeatureFlags() {
    }

    /**
     * @param levelData the {@code Data} compound of {@code level.dat}
     * @return the same data without retired ids in {@code enabled_features}
     */
    public static <T> Dynamic<T> strip(Dynamic<T> levelData) {
        var features = levelData.get(WorldDataConfiguration.ENABLED_FEATURES_ID).asListOpt(feature -> feature).result();
        if (features.isEmpty()) {
            return levelData;
        }

        List<Dynamic<T>> kept = features.get().stream()
            .filter(feature -> !RETIRED.contains(feature.asString("")))
            .toList();
        if (kept.size() == features.get().size()) {
            return levelData;
        }

        LOGGER.info("Ignoring retired Ender IO feature flags in this world: {}", features.get().stream()
            .map(feature -> feature.asString(""))
            .filter(RETIRED::contains)
            .toList());
        return levelData.set(WorldDataConfiguration.ENABLED_FEATURES_ID, levelData.createList(kept.stream()));
    }
}
