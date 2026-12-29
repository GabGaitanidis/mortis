package mortis.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CharacterStoreTest {
    @TempDir
    Path directory;

    @Test
    void createsAnEditableDefaultAndReadsSubsequentChanges() throws Exception {
        Path file = directory.resolve("character.md");
        CharacterStore store = new CharacterStore(file);

        String defaultCharacter = store.load();
        assertTrue(defaultCharacter.contains("Mortis"));
        assertTrue(Files.exists(file));

        Files.writeString(file, "Brief, kind, and direct.");
        assertEquals("Brief, kind, and direct.", store.load());
    }
}
