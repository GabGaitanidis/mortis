package mortis.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiaryStoreTest {
    @TempDir
    Path directory;

    @Test
    void deduplicatesSearchesAndForgetsRelevantDatedEntries() throws Exception {
        DiaryStore store = new DiaryStore(directory.resolve("diary.sqlite"));

        assertTrue(store.add("User is preparing for an exam this Friday.", null));
        assertFalse(store.add("user is preparing for an exam this friday.", null));
        assertEquals(1, store.searchRelevant("exam Friday", 5).size());

        DiaryEntry entry = store.searchRelevant("exam Friday", 1).get(0);
        assertFalse(entry.createdAt().isBlank());
        assertEquals(2, entry.mentionCount());
        assertTrue(store.forgetMostRelevant("exam Friday"));
        assertTrue(store.searchRelevant("exam Friday", 5).isEmpty());
    }
}
