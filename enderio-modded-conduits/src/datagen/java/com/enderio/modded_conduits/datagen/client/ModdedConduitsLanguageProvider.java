package com.enderio.modded_conduits.datagen.client;

import com.enderio.enderio.EnderIO;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitApi;
import com.enderio.modded_conduits.common.modules.appeng.AE2ConduitsModule;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModdedConduitsLanguageProvider extends LanguageProvider {

    public ModdedConduitsLanguageProvider(PackOutput output) {
        super(output, EnderIO.MOD_ID, "en_us");
    }

    @Override
    protected void addTranslations() {
        // TODO(26.3): Restore with the Mekanism and Refined Storage modules (their sources are excluded):
        //  addMekanismTranslations():
        //      add(MekanismModule.BASIC_CHEMICAL_FILTER.get(), "Basic Chemical Filter");
        //      add(MekanismModule.HEAT, "Heat Conduit");
        //      add(MekanismModule.CHEMICAL, "Chemical Conduit");
        //      add(MekanismModule.PRESSURIZED_CHEMICAL, "Pressurized Chemical Conduit");
        //      add(MekanismModule.ENDER_CHEMICAL, "Ender Chemical Conduit");
        //      add(MekanismModule.CHEMICAL_CONDUIT_CHANGE_FLUID1, "Locked Chemical:");   // Component keys
        //      add(MekanismModule.CHEMICAL_CONDUIT_CHANGE_FLUID2, "Click to reset!");
        //      add(MekanismModule.CHEMICAL_CONDUIT_CHANGE_FLUID3, "Chemical: %s");
        //  addRefinedStorageTranslations():
        //      add(RefinedStorageCommonModule.ConduitKeys.RS, "Refined Storage Conduit");
        addAE2Translations();
    }

    private void addAE2Translations() {
        // Conduits
        add(AE2ConduitsModule.NORMAL, "ME Conduit");
        add(AE2ConduitsModule.DENSE, "Dense ME Conduit");
    }

    private void add(ResourceKey<Conduit<?, ?>> key, String translation) {
        add(ConduitApi.INSTANCE.makeDescriptionId(key), translation);
    }
}
