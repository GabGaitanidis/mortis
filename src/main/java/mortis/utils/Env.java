package mortis.utils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class Env {
    private static final Map<String, String> dotenv = loadDotenv();

    private Env() {
    }

    public static String get(String key, String defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            value = dotenv.get(key);
        }
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value;
    }

    public static Path getPath(String key, Path defaultValue) {
        return Path.of(get(key, defaultValue.toString())).toAbsolutePath().normalize();
    }

    private static Map<String, String> loadDotenv() {
        Map<String, String> map = new HashMap<>();
        loadDotenvFile(map, AppPaths.configDirectory().resolve(".env"));
        loadDotenvFile(map, Path.of(".env"));
        return map;
    }

    private static void loadDotenvFile(Map<String, String> map, Path envPath) {
        if (!Files.isRegularFile(envPath)) {
            return;
        }
        try {
            for (String rawLine : Files.readAllLines(envPath)) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int separator = line.indexOf('=');
                if (separator < 0) {
                    continue;
                }
                String key = line.substring(0, separator).trim();
                String value = line.substring(separator + 1).trim();
                if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                map.put(key, value);
            }
        } catch (IOException e) {
            System.err.println("Failed to load " + envPath + ": " + e.getMessage());
        }
    }
}