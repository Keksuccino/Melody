package de.keksuccino.melody.resources.audio.openal;

import de.keksuccino.melody.resources.audio.MinecraftSoundSettingsObserver;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ALAudioClipTest {

    @ParameterizedTest
    @EnumSource(SoundSource.class)
    void masterVolumeChangesRefreshEveryChannelExactlyOnce(SoundSource channel) {
        try (TrackingAudioClip clip = new TrackingAudioClip()) {
            clip.setSoundChannel(channel);
            int previousUpdates = clip.volumeUpdates;

            notifyVolumeChange(SoundSource.MASTER, 0.0F);
            assertEquals(previousUpdates + 1, clip.volumeUpdates);

            notifyVolumeChange(SoundSource.MASTER, 1.0F);
            assertEquals(previousUpdates + 2, clip.volumeUpdates);
        }
    }

    @ParameterizedTest
    @EnumSource(SoundSource.class)
    void matchingCategoryChangesRefreshTheClip(SoundSource channel) {
        try (TrackingAudioClip clip = new TrackingAudioClip()) {
            clip.setSoundChannel(channel);
            int previousUpdates = clip.volumeUpdates;

            notifyVolumeChange(channel, 0.5F);

            assertEquals(previousUpdates + 1, clip.volumeUpdates);
        }
    }

    @ParameterizedTest
    @EnumSource(SoundSource.class)
    void unrelatedCategoryChangesDoNotRefreshTheClip(SoundSource channel) {
        try (TrackingAudioClip clip = new TrackingAudioClip()) {
            clip.setSoundChannel(channel);
            int previousUpdates = clip.volumeUpdates;
            SoundSource unrelatedChannel = channel == SoundSource.MUSIC ? SoundSource.RECORDS : SoundSource.MUSIC;

            notifyVolumeChange(unrelatedChannel, 0.5F);

            assertEquals(previousUpdates, clip.volumeUpdates);
        }
    }

    @Test
    void switchingChannelsUpdatesWhichCategoryTheClipObserves() {
        try (TrackingAudioClip clip = new TrackingAudioClip()) {
            clip.setSoundChannel(SoundSource.MUSIC);
            clip.setSoundChannel(SoundSource.RECORDS);
            int previousUpdates = clip.volumeUpdates;

            notifyVolumeChange(SoundSource.MUSIC, 0.0F);
            assertEquals(previousUpdates, clip.volumeUpdates);

            notifyVolumeChange(SoundSource.RECORDS, 0.5F);
            notifyVolumeChange(SoundSource.MASTER, 0.5F);
            assertEquals(previousUpdates + 2, clip.volumeUpdates);
        }
    }

    @Test
    void closingTheClipUnregistersItsVolumeListener() {
        int previousListeners = MinecraftSoundSettingsObserver.getVolumeListeners().size();
        TrackingAudioClip clip = new TrackingAudioClip();
        try {
            assertEquals(previousListeners + 1, MinecraftSoundSettingsObserver.getVolumeListeners().size());
        } finally {
            clip.close();
        }

        clip.close();
        assertEquals(previousListeners, MinecraftSoundSettingsObserver.getVolumeListeners().size());
        int previousUpdates = clip.volumeUpdates;
        notifyVolumeChange(SoundSource.MASTER, 0.0F);
        assertEquals(previousUpdates, clip.volumeUpdates);
    }

    private static void notifyVolumeChange(SoundSource source, float volume) {
        MinecraftSoundSettingsObserver.getVolumeListeners().forEach(listener -> listener.accept(source, volume));
    }

    // Exercise the real listener registration and lifecycle without a Minecraft instance or native OpenAL context.
    private static final class TrackingAudioClip extends ALAudioClip {

        private int volumeUpdates;

        private TrackingAudioClip() {
            super(0);
        }

        @Override
        public void tryUpdateVolume() {
            this.volumeUpdates++;
        }

        @Override
        public boolean isValidOpenAlSource() {
            return false;
        }

    }

}
