package edu.project.cardgame.audio;

import javax.sound.sampled.*;
import java.net.URL;

public final class AudioManager {

    private static Clip music;
    private static String currentTrack;
    private static final float VOLUME = -12.0f;

    private AudioManager() { }

    // Play title screen music.
    public static void playTitle() {
        playMusic("title.wav");
    }

    // Play normal battle music.
    public static void playBattle() {
        playMusic("battle.wav");
    }

    // Play boss battle music.
    public static void playBoss() {
        playMusic("boss.wav");
    }

    // Play and loop background music.
    public static synchronized void playMusic(String filename) {

        if (filename.equals(currentTrack) && music != null) {
            return;
        }

        stopMusic();

        try {
            URL url = AudioManager.class.getResource(
                    "/audio/" + filename);

            if (url == null) {
                System.err.println("Audio file not found: " + filename);
                return;
            }

            try (AudioInputStream audio =
                    AudioSystem.getAudioInputStream(url)) {

                music = AudioSystem.getClip();
                music.open(audio);

                // Adjust background music volume.
                if (music.isControlSupported(
                        FloatControl.Type.MASTER_GAIN)) {

                    FloatControl volume = (FloatControl)
                            music.getControl(
                                    FloatControl.Type.MASTER_GAIN);

                    volume.setValue(Math.max(volume.getMinimum(),
                            Math.min(volume.getMaximum(), VOLUME)));
                }

                currentTrack = filename;
                music.loop(Clip.LOOP_CONTINUOUSLY);
            }

        } catch (Exception e) {
            stopMusic();
            System.err.println("Audio error: " + e.getMessage());
        }
    }

    // Stop music and release audio resources.
    public static synchronized void stopMusic() {
        if (music != null) {
            music.stop();
            music.close();
            music = null;
        }

        currentTrack = null;
    }
}
