package com.enderio.enderio.fabric.clientgametest.mixin;

import net.minecraft.client.sounds.SoundEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client game tests only (never in the released jar): the sound engine never loads its OpenAL library, so the whole
 * run is silent, title screen included. With the library unloaded every {@code play} call is a no-op (vanilla's
 * "no sound device" path).
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Unique
    private static final Logger enderio$LOGGER = LoggerFactory.getLogger("enderio_fabric_client_gametest");

    @Inject(method = "loadLibrary", at = @At("HEAD"), cancellable = true)
    private void enderio$keepSoundOff(CallbackInfo ci) {
        enderio$LOGGER.info("Client game tests: sound engine kept off");
        ci.cancel();
    }
}
