package mortis.modules.user.userprofile;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProfileInterviewTest {
    @TempDir
    Path directory;

    @Test
    void interviewPersistsAnswersAndCanBeCompleted() throws Exception {
        ProfileStore store = new ProfileStore(directory.resolve("profile.json"));
        assertTrue(store.startInterview().contains("call you"));
        assertTrue(store.interviewIsActive());

        store.answerInterview("Mortis user");
        store.answerInterview("skip");
        store.answerInterview("Build a useful assistant");
        store.answerInterview("skip");
        store.answerInterview("skip");
        String finalPrompt = store.answerInterview("Keep replies concise.");

        assertTrue(finalPrompt.contains("profile is saved"));
        assertFalse(store.interviewIsActive());
        UserProfile profile = store.load();
        assertTrue(profile.getField("name").contains("Mortis user"));
        assertTrue(profile.getField("goals").contains("Build a useful assistant"));
        assertTrue(profile.getField("preferences").contains("Keep replies concise."));
    }
}
