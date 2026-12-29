package mortis.modules.diary;

import java.sql.SQLException;
import java.util.List;

import mortis.ai.DiaryEntry;
import mortis.ai.DiaryStore;
import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public final class DiaryModule implements Module {
    private final DiaryStore store;

    public DiaryModule(DiaryStore store) {
        this.store = store;
    }

    @Override
    public String getName() {
        return "diary";
    }

    @Override
    public String getDescription() {
        return """
                - remember(content, expires_after_days?): Save a concise, dated,
                  non-sensitive personal fact, experience, or recurring pattern.
                  Use expiry only for explicitly temporary facts.
                - forget(query): Remove the closest matching diary entry.
                - recent: List recent diary entries when asked.
                """;
    }

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws SQLException {
        return switch (command.getAction()) {
            case "remember" -> remember(command);
            case "forget" -> forget(command);
            case "recent" -> formatRecent(store.recent(20));
            default -> "I don't know how to do that with the diary.";
        };
    }

    private String remember(Command command) throws SQLException {
        Object rawContent = command.get("content");
        if (rawContent == null) {
            throw new IllegalArgumentException("A diary entry needs content.");
        }
        Integer expiryDays = null;
        Object rawExpiry = command.get("expires_after_days");
        if (rawExpiry instanceof Number number) {
            expiryDays = number.intValue();
        } else if (rawExpiry != null && !rawExpiry.toString().isBlank()) {
            expiryDays = Integer.parseInt(rawExpiry.toString());
        }
        boolean added = store.add(rawContent.toString(), expiryDays);
        return added ? "I'll remember that." : "I already have that in the diary.";
    }

    private String forget(Command command) throws SQLException {
        Object query = command.get("query");
        if (query == null || query.toString().isBlank()) {
            throw new IllegalArgumentException("Tell me what diary entry to forget.");
        }
        return store.forgetMostRelevant(query.toString())
                ? "I've forgotten the closest matching diary entry."
                : "I couldn't find a matching diary entry.";
    }

    private String formatRecent(List<DiaryEntry> entries) {
        if (entries.isEmpty()) {
            return "The diary is empty.";
        }
        StringBuilder result = new StringBuilder("Recent diary entries:\n");
        for (DiaryEntry entry : entries) {
            result.append("- ").append(entry.content())
                    .append(" (").append(entry.createdAt()).append(")\n");
        }
        return result.toString().stripTrailing();
    }
}
