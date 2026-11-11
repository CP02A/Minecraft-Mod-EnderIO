package com.enderio.enderio.datagen.client;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.datagen.client.models.EIOModelProvider;
import com.enderio.enderio.datagen.client.models.block.AthenaProvider;
import com.enderio.enderio.datagen.client.sounds.EIOSoundDefinitionProvider;
import com.enderio.enderio.foundation.lang.EIOCommonLang;
import net.minecraft.DetectedVersion;
import net.minecraft.data.PackOutput;
import net.minecraft.data.metadata.PackMetadataGenerator;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * Client asset providers. Kept out of {@code EnderIODataGen} so the server data run never links client-only classes
 * such as {@code ModelProvider}.
 */
public final class EnderIOClientDataGen {
    private EnderIOClientDataGen() {
    }

    public static void gather(GatherDataEvent.Client event) {
        event.createProvider(EIOModelProvider::new);
        event.createProvider(EIOLanguageProvider::new);
        event.createProvider(EIOSoundDefinitionProvider::new);

        // Optional Athena (connected textures) resource pack.
        // TODO(26.3): The capacitor bank Athena blockstates (AthenaCapacitorBankBlockStateProvider) were dropped with the
        //  NeoForge model generators; restore once Athena has a 26.x build and a known blockstate format.
        var athenaPack = event.getPackGenerator(event.getGenerator().getPackOutput(EnderIO.ATHENA_RESOURCE_PACK_PATH));
        athenaPack.createProvider((PackOutput output) -> new AthenaProvider(output));
        athenaPack.createProvider((PackOutput output) -> new PackMetadataGenerator(output).add(PackMetadataSection.CLIENT_TYPE,
            new PackMetadataSection(EIOCommonLang.RESOURCE_PACK_ATHENA,
                DetectedVersion.BUILT_IN.packVersion(PackType.CLIENT_RESOURCES).minorRange())));
    }
}
