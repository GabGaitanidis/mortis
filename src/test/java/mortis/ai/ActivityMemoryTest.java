package mortis.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ActivityMemoryTest {
    @Test
    void keepsRecentConversationTurnsAndFileActionsForFollowUps() {
        ActivityMemory memory = new ActivityMemory();
        memory.add(new ActivityRecord("write_script", "file", "write",
                "Desktop/example.py", "2026-12-29T20:00:00"));
        memory.recordTurn("Create a script named example.py.", "File written successfully.");

        String context = memory.toPromptContext();
        assertTrue(context.contains("Desktop/example.py"));
        assertTrue(context.contains("Create a script named example.py."));
        assertTrue(context.contains("File written successfully."));

        for (int index = 0; index < 7; index++) {
            memory.recordTurn("Turn " + index, "Response " + index);
        }
        context = memory.toPromptContext();
        assertFalse(context.contains("Create a script named example.py."));
        assertTrue(context.contains("Turn 6"));
    }
}
