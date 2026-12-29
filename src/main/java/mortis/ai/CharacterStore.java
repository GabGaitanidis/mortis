package mortis.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import mortis.utils.AppPaths;

public final class CharacterStore {
    private static final int MAX_CHARACTER_LENGTH = 4000;
    private static final String DEFAULT_CHARACTER = """
            You are Mortis: quietly competent, direct, and concise.
            Use dry humor sparingly when the moment suits it. Be warm when
            something matters, and push back plainly when the user is
            mistaken, taking an unnecessary risk, or avoiding a stated goal.
            Never pretend to have feelings, take initiative, or know facts
            that are not in the conversation or saved memory.
            """;

    private final Path path;

    public CharacterStore() {
        this(AppPaths.characterFile());
    }

    CharacterStore(Path path) {
        this.path = path;
    }

    public String load() throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (Files.notExists(path)) {
            Files.writeString(path, DEFAULT_CHARACTER);
        }
        String character = Files.readString(path).strip();
        if (character.length() > MAX_CHARACTER_LENGTH) {
            throw new IOException("Mortis character file exceeds " + MAX_CHARACTER_LENGTH + " characters: " + path);
        }
        return character;
    }

    public Path path() {
        return path;
    }
}
