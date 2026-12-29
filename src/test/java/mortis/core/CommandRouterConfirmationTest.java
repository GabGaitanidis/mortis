package mortis.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mortis.ai.DiaryStore;
import mortis.ai.GroqClient;
import mortis.modules.file.FileModule;
import mortis.modules.user.userprofile.ProfileStore;

class CommandRouterConfirmationTest {
    @TempDir
    Path directory;

    @Test
    void fileDeletionWaitsForExplicitApprovalAndRejectsTraversal() throws Exception {
        Path desktop = Files.createDirectories(directory.resolve("Desktop"));
        Path target = Files.writeString(desktop.resolve("target.txt"), "keep until approved");
        List<String> messages = new CopyOnWriteArrayList<>();
        String originalUserHome = System.getProperty("user.home");
        try {
            System.setProperty("user.home", directory.toString());
            DiaryStore diary = new DiaryStore(directory.resolve("diary.sqlite"));
            CommandRouter router = new CommandRouter(
                    messages::add, new GroqClient(), new ProfileStore(directory.resolve("profile.json")), diary);

            String response = router.RouteAll(List.of(new Command(
                    "delete_file", "file", "delete", Map.of("path", "target.txt"))));
            assertTrue(response.contains("Reply yes"));
            assertTrue(Files.exists(target));

            router.handlePendingInput("maybe");
            assertTrue(Files.exists(target));
            router.handlePendingInput("yes");
            assertFalse(Files.exists(target));
            assertThrows(IllegalArgumentException.class, () -> FileModule.resolvePath("../outside.txt"));

            Path protectedFile = Files.writeString(desktop.resolve("protected.py"), "print('keep')");
            String failedEdit = router.RouteAll(List.of(
                    new Command("failed_read", "file", "read", Map.of()),
                    new Command("write_transformed_file", "file", "write",
                            Map.of("path", "protected.py", "content", "$result[failed_read]"))));
            assertTrue(failedEdit.contains("Cannot resolve result reference"));
            assertTrue(Files.readString(protectedFile).contains("keep"));

            String calendarResponse = router.RouteAll(List.of(new Command(
                    "create_event", "calendar", "create_event",
                    Map.of("summary", "Exam", "start", "2026-12-30T10:00:00",
                            "end", "2026-12-30T11:00:00"))));
            assertTrue(calendarResponse.contains("change your calendar"));
            assertTrue(router.handlePendingInput("no").contains("Cancelled"));
        } finally {
            if (originalUserHome == null) {
                System.clearProperty("user.home");
            } else {
                System.setProperty("user.home", originalUserHome);
            }
        }
    }
}
