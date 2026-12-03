package edu.project.cardgame;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Launches the distributable via its manifest, without production classes on the test classpath. */
public final class PackagedJarSmoke {
    private PackagedJarSmoke() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: PackagedJarSmoke path/to/game.jar");
        }
        Path jar = Path.of(args[0]).toAbsolutePath();
        if (!Files.isRegularFile(jar)) {
            throw new IllegalArgumentException("Missing packaged game: " + jar);
        }
        Path temporary = Files.createTempDirectory("javadungeon jar smoke ");
        try {
            launch(jar, temporary, "history", List.of("--history"), "", 0,
                    "RUN HISTORY", "No completed runs available.");
            launch(jar, temporary, "quit", List.of("--console", "--seed", "42"), "q\n", 0,
                    "Choose a card:", "Run ended. Goodbye!", "No completed runs available.");
            launch(jar, temporary, "eof", List.of("--console", "--seed", "42"), "", 0,
                    "Choose a card:", "Run ended. Goodbye!", "No completed runs available.");
            launch(jar, temporary, "invalid-seed", List.of("--console", "--seed", "invalid"), "", 2,
                    "Seed must be a whole number");
            launch(jar, temporary, "missing-seed", List.of("--console", "--seed"), "", 2,
                    "Usage: java -jar");
            launch(jar, temporary, "unknown-option", List.of("--unknown"), "", 2,
                    "Usage: java -jar");
            System.out.println("PASS: 6 packaged JAR launch tests.");
        } finally {
            try (var paths = Files.walk(temporary)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    private static void launch(Path jar, Path temporary, String name, List<String> arguments,
                               String input, int expectedExit, String... expectedOutput) throws Exception {
        Path directory = Files.createDirectory(temporary.resolve(name));
        Path home = Files.createDirectory(directory.resolve("isolated home"));
        Path output = directory.resolve("output.txt");
        String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-Duser.home=" + home, "-Djava.awt.headless=true", "-jar", jar.toString()));
        command.addAll(arguments);
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        try {
            try (var stdin = process.getOutputStream()) {
                stdin.write(input.getBytes(StandardCharsets.UTF_8));
            }
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                throw new AssertionError(name + ": packaged game did not exit within 20 seconds");
            }
            String text = Files.readString(output, StandardCharsets.UTF_8);
            if (process.exitValue() != expectedExit) {
                throw new AssertionError(name + ": expected exit " + expectedExit
                        + ", got " + process.exitValue() + "\n" + text);
            }
            for (String expected : expectedOutput) {
                if (!text.contains(expected)) {
                    throw new AssertionError(name + ": missing output '" + expected + "'\n" + text);
                }
            }
            if (Files.exists(home.resolve(".javadungeon/run-history.tsv"))) {
                throw new AssertionError(name + ": reading history or abandoning a run created a record");
            }
            System.out.println("PASS packaged JAR: " + name);
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    throw new AssertionError(name + ": could not stop the packaged game");
                }
            }
        }
    }
}
