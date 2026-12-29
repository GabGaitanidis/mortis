package mortis.utils;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AppPaths {
    private AppPaths() {
    }

    public static Path dataDirectory() {
        String override = Env.get("MORTIS_DATA_DIR", null);
        if (override != null && !override.isBlank()) {
            return Path.of(override).toAbsolutePath().normalize();
        }

        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            return Path.of(System.getenv().getOrDefault(
                    "LOCALAPPDATA",
                    Path.of(System.getProperty("user.home"), "AppData", "Local").toString()),
                    "Mortis");
        }
        if (os.contains("mac")) {
            return Path.of(System.getProperty("user.home"), "Library", "Application Support", "Mortis");
        }

        String xdgDataHome = System.getenv("XDG_DATA_HOME");
        if (xdgDataHome != null && !xdgDataHome.isBlank()) {
            return Path.of(xdgDataHome, "mortis");
        }
        return Path.of(System.getProperty("user.home"), ".local", "share", "mortis");
    }

    public static Path configDirectory() {
        String override = System.getenv("MORTIS_CONFIG_DIR");
        if (override != null && !override.isBlank()) {
            return Path.of(override).toAbsolutePath().normalize();
        }

        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            return Path.of(System.getenv().getOrDefault(
                    "APPDATA",
                    Path.of(System.getProperty("user.home"), "AppData", "Roaming").toString()),
                    "Mortis");
        }
        if (os.contains("mac")) {
            return Path.of(System.getProperty("user.home"), "Library", "Application Support", "Mortis");
        }

        String xdgConfigHome = System.getenv("XDG_CONFIG_HOME");
        if (xdgConfigHome != null && !xdgConfigHome.isBlank()) {
            return Path.of(xdgConfigHome, "mortis");
        }
        return Path.of(System.getProperty("user.home"), ".config", "mortis");
    }

    public static Path memoryFile() {
        return Env.getPath("MEMORY_FILE", dataDirectory().resolve("memory.jsonl"));
    }

    public static Path profileFile() {
        return Env.getPath("PROFILE_PATH", dataDirectory().resolve("profile.json"));
    }

    public static Path diaryFile() {
        return Env.getPath("DIARY_DB_PATH", dataDirectory().resolve("diary.sqlite"));
    }

    public static Path characterFile() {
        return Env.getPath("MORTIS_CHARACTER_FILE", configDirectory().resolve("character.md"));
    }

    public static Path script(String scriptName) {
        Path workingDirectoryScript = Path.of(
                System.getProperty("user.dir"), "scripts", scriptName).toAbsolutePath().normalize();
        if (Files.isRegularFile(workingDirectoryScript)) {
            return workingDirectoryScript;
        }

        try {
            Path applicationLocation = Path.of(
                    AppPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path bundledScript = applicationLocation.getParent().resolve("scripts").resolve(scriptName);
            if (Files.isRegularFile(bundledScript)) {
                return bundledScript;
            }
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Could not locate the Mortis application files.", e);
        }
        return workingDirectoryScript;
    }
}
