package com.enderio.core.platform.fabric.client;

import com.enderio.core.platform.client.PlatformClient;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Level renderers and block outline renderers on Fabric's level render events:
 * <ul>
 *     <li>{@code registerLevelRenderer}: extracted at {@link LevelExtractionEvents#END_EXTRACTION} into the level
 *     render state's Fabric data (NeoForge: {@code ExtractLevelRenderStateEvent}, into its render data), submitted at
 *     {@link LevelRenderEvents#COLLECT_SUBMITS} (NeoForge: {@code SubmitCustomGeometryEvent}).</li>
 *     <li>{@code registerBlockOutlineRenderer}: extracted at
 *     {@link LevelExtractionEvents#AFTER_BLOCK_OUTLINE_EXTRACTION} into the outline render state's data, submitted
 *     at {@link LevelRenderEvents#BEFORE_BLOCK_OUTLINE}, which skips the vanilla outline when a renderer returns
 *     true (NeoForge: {@code ExtractBlockOutlineRenderStateEvent#addCustomRenderer}).</li>
 * </ul>
 */
final class FabricLevelRendering {
    private static final RenderStateDataKey<List<PlatformClient.BlockOutlineSubmitter>> OUTLINE_RENDERERS =
        RenderStateDataKey.create(() -> "endercore:block_outline_renderers");
    private static final List<PlatformClient.BlockOutlineExtractor> OUTLINE_EXTRACTORS = new CopyOnWriteArrayList<>();
    private static boolean outlineHooked;

    private FabricLevelRendering() {
    }

    static <T> void registerLevelRenderer(Identifier id, PlatformClient.LevelRenderExtractor<T> extractor,
        PlatformClient.LevelRenderSubmitter<T> submitter) {
        RenderStateDataKey<T> key = RenderStateDataKey.create(id::toString);
        LevelExtractionEvents.END_EXTRACTION.register(context -> context.levelState()
            .setData(key, extractor.extract(context.level(), context.camera(), context.deltaTracker())));
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            T data = context.levelState().getData(key);
            if (data != null) {
                submitter.submit(data, context.poseStack(), context.submitNodeCollector(), context.levelState());
            }
        });
    }

    static synchronized void registerBlockOutlineRenderer(PlatformClient.BlockOutlineExtractor extractor) {
        OUTLINE_EXTRACTORS.add(extractor);
        if (outlineHooked) {
            return;
        }
        outlineHooked = true;

        LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hitResult) -> {
            BlockOutlineRenderState outline = context.levelState().blockOutlineRenderState;
            if (outline == null || hitResult == null || hitResult.getType() != HitResult.Type.BLOCK
                || !(hitResult instanceof BlockHitResult blockHit)) {
                return;
            }

            List<PlatformClient.BlockOutlineSubmitter> submitters = null;
            for (PlatformClient.BlockOutlineExtractor outlineExtractor : OUTLINE_EXTRACTORS) {
                PlatformClient.BlockOutlineSubmitter submitter =
                    outlineExtractor.extract(context.level(), blockHit.getBlockPos(), blockHit);
                if (submitter != null) {
                    if (submitters == null) {
                        submitters = new ArrayList<>();
                    }
                    submitters.add(submitter);
                }
            }
            outline.setData(OUTLINE_RENDERERS, submitters);
        });

        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            List<PlatformClient.BlockOutlineSubmitter> submitters = outline.getData(OUTLINE_RENDERERS);
            if (submitters == null) {
                return true;
            }

            boolean cancelVanilla = false;
            for (PlatformClient.BlockOutlineSubmitter submitter : submitters) {
                cancelVanilla |= submitter.submit(outline, context.submitNodeCollector(), context.poseStack(),
                    context.levelState());
            }
            // true: draw the vanilla outline.
            return !cancelVanilla;
        });
    }
}
