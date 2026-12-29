package mortis.ai;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.ArrayList;

public class ActivityMemory {
    private static final int MAX_ACTIVITY_SIZE = 15;
    private static final int MAX_TURN_SIZE = 6;
    private static final int MAX_USER_TEXT_LENGTH = 1600;
    private static final int MAX_RESPONSE_LENGTH = 600;
    private final Deque<ActivityRecord> activities = new ArrayDeque<>();
    private final Deque<SessionTurn> turns = new ArrayDeque<>();

    public synchronized void add(ActivityRecord record) {
        if (activities.size() >= MAX_ACTIVITY_SIZE) {
            activities.removeLast(); 
        }
        activities.addFirst(record);
    }

    public synchronized void recordTurn(String userText, String response) {
        if (turns.size() >= MAX_TURN_SIZE) {
            turns.removeFirst();
        }
        turns.addLast(new SessionTurn(
                limit(userText, MAX_USER_TEXT_LENGTH),
                limit(response, MAX_RESPONSE_LENGTH)));
    }

    public synchronized List<ActivityRecord> recent() {
        return new ArrayList<>(activities);
    }

    public synchronized String toPromptContext() {
        StringBuilder sb = new StringBuilder();
        if (!activities.isEmpty()) {
            sb.append("Recent actions:\n");
        }
        for (ActivityRecord r : activities) {
            sb.append(String.format("- %s (%s.%s): %s%n", r.activityName(), r.module(), r.action(), r.target()));
        }
        if (!turns.isEmpty()) {
            sb.append("Recent conversation, oldest first:\n");
            for (SessionTurn turn : turns) {
                sb.append("User: ").append(turn.userText()).append('\n');
                sb.append("Mortis: ").append(turn.response()).append('\n');
            }
        }
        if (sb.isEmpty()) {
            return "(no recent session context)";
        }
        return sb.toString();
    }

    private static String limit(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + " [long text omitted]";
    }

    private record SessionTurn(String userText, String response) {
    }
}