package com.enderio.enderio.client.content.conduits.model.facades;

import com.enderio.core.annotations.UseOnly;
import com.enderio.core.platform.PlatformEvents;
import com.enderio.core.platform.Services;
import com.enderio.enderio.content.conduits.bundle.ConduitBundleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;

// TODO: In future, support hiding specific conduit types too.
public class ClientFacadeVisibility {

    private static boolean FACADES_VISIBLE = true;

    @UseOnly(LogicalSide.CLIENT)
    public static boolean areFacadesVisible() {
        return FACADES_VISIBLE;
    }

    public static void register() {
        Services.EVENTS.onPlayerTick(PlatformEvents.TickPhase.START, ClientFacadeVisibility::onTick);
    }

    private static void onTick(Player player) {
        // Update every tick on the client.

        if (Minecraft.getInstance() == null || Minecraft.getInstance().level == null) {
            return;
        }

        if (player != Minecraft.getInstance().player) {
            return;
        }

        setFacadesVisible(FacadeUtil.areFacadesVisible(player));
    }

    private static void setFacadesVisible(boolean visible) {
        if (visible != FACADES_VISIBLE) {
            Minecraft.getInstance().execute(() -> {
                var level = Minecraft.getInstance().level;
                if (level != null) {
                    var chunkFacadesForDim = ConduitBundleBlockEntity.CHUNK_FACADES.get(level.dimension());
                    if (chunkFacadesForDim != null) {
                        chunkFacadesForDim.keySet().forEach((section) -> {
                            level.setSectionDirtyWithNeighbors(
                                SectionPos.x(section), 
                                SectionPos.y(section),
                                SectionPos.z(section));
                        });
                    }
                }
            });
        }

        FACADES_VISIBLE = visible;
    }
}
