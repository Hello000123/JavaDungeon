package edu.project.cardgame;

import java.io.BufferedInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarFile;
import javax.sound.sampled.AudioSystem;

/** Validates the distributable's audio without requiring a speaker or sound device. */
public final class PackagedResourceTests {
    private static final String AUDIO = "edu/project/cardgame/audio/";
    private static final List<String> TRACKS = List.of(
            "title.wav", "battle.wav", "boss.wav", "attack.wav", "hurt.wav");

    private PackagedResourceTests() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: PackagedResourceTests game.jar src/main");
        }
        Path source = Path.of(args[1]);
        if (!Files.isDirectory(source)) { throw new IllegalArgumentException("Missing source directory: " + source); }
        try (JarFile jar = new JarFile(args[0])) {
            boolean audioInSource;
            try (var files = Files.walk(source)) {
                audioInSource = files.anyMatch(path -> Files.isRegularFile(path)
                        && (path.getFileName().toString().equals("AudioManager.java")
                            || path.getFileName().toString().endsWith(".wav")));
            }
            boolean audioInJar = jar.stream().anyMatch(entry -> entry.getName().startsWith(AUDIO));
            if (!audioInSource && !audioInJar) {
                System.out.println("SKIP packaged audio: this revision has no audio feature.");
                return;
            }
            for (String name : TRACKS) {
                var entry = jar.getJarEntry(AUDIO + name);
                if (entry == null || entry.isDirectory()) {
                    throw new AssertionError("Packaged JAR is missing required audio resource: " + AUDIO + name);
                }
                try (var bytes = new BufferedInputStream(jar.getInputStream(entry));
                     var audio = AudioSystem.getAudioInputStream(bytes)) {
                    if (audio.getFormat().getFrameSize() <= 0 || audio.getFormat().getFrameRate() <= 0
                            || audio.read(new byte[8192]) <= 0) {
                        throw new AssertionError("Audio resource has no readable frames: " + name);
                    }
                }
                System.out.println("PASS packaged audio: " + name);
            }
        }
    }
}
