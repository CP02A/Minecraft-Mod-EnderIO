package com.enderio.core.platform;

/**
 * Registers data maps (values attached to registry entries by data packs).
 * <p>
 * The file format and location are NeoForge's, so the same generated data works on both loaders:
 * {@code data/<id namespace>/data_maps/<registry path>/<id path>.json}, e.g.
 * {@code data/enderio/data_maps/item/grinding_ball.json}, containing
 * {@code {"replace": bool?, "values": {"<entry id or #tag>": value | {"value": value, "replace": bool?}}, "remove":
 * ["<entry id or #tag>"] | {"<entry id or #tag>": remover}?}}. Values from later packs override earlier ones unless
 * merged by the loader. Nothing in these files uses a {@code neoforge:} id.
 * <p>
 * NeoForge: {@code DataMapType}/{@code AdvancedDataMapType} registered in {@code RegisterDataMapTypesEvent}.
 * Fabric: an Ender IO reload listener reading the same folder (pack order, tags, {@code replace} and {@code remove}
 * as on NeoForge), plus an Ender IO payload that syncs maps with a network codec to clients after login and reload.
 */
public interface PlatformDataMaps {
    /**
     * Register during mod construction.
     */
    <R, T> EnderDataMap<R, T> register(DataMapSpec<R, T> spec);
}
