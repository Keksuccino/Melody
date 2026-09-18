package de.keksuccino.melody.mixin.mixins.common.client;

import de.keksuccino.melody.resources.audio.MinecraftSoundSettingsObserver;
import net.minecraft.client.Options;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
public class MixinSoundEngine {

    @Shadow private boolean loaded;
    @Shadow @Final private Options options;

    // Both option sliders and temporary category gains reach this method; sliders bypass updateCategoryVolume.
    @Inject(method = "refreshCategoryVolume", at = @At("RETURN"))
    private void after_refreshCategoryVolume_Melody(SoundSource source, CallbackInfo ci) {
        if (this.loaded) {
            //Notify all volume listeners of MinecraftSoundSettingsObserver
            MinecraftSoundSettingsObserver.getVolumeListeners().forEach(soundSourceFloatBiConsumer -> soundSourceFloatBiConsumer.accept(source, this.options.getFinalSoundSourceVolume(source)));
        }
    }

    @Inject(method = "reload", at = @At("RETURN"))
    private void after_reload_Melody(CallbackInfo info) {
        //Notify all reload listeners of MinecraftSoundSettingsObserver
        MinecraftSoundSettingsObserver.getSoundEngineReloadListeners().forEach(Runnable::run);
    }

}
