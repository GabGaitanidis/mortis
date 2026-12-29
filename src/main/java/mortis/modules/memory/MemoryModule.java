package mortis.modules.memory;

import java.io.IOException;
import java.util.Map;

import mortis.ai.ActivityRecord;
import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class MemoryModule implements Module{
    private final MemoryHandler handler;
    public MemoryModule() {
        this.handler = new MemoryHandler();
    }
    private String recall(Map<String, Object> params) throws IOException {
        Object activityNameValue = params.get("activityName");
        if (activityNameValue == null || activityNameValue.toString().isBlank()) {
            return "I need to know what you're asking about.";
        }
        String activityName = activityNameValue.toString();

        String field = params.getOrDefault("field", "all").toString();
        ActivityRecord record = handler.searchActivity(activityName);
        if (record == null) {
            return "I don't have anything on that.";
        }
        return formatField(record, field);
    }

     private String formatField(ActivityRecord record, String field) {
        return switch (field) {
            case "target" -> record.target() != null ? record.target() : "There's no target stored for that.";
            case "timestamp" -> "That happened at " + formatTimestamp(record);
            case "action" -> "The action was " + record.action();
            case "all" -> String.format("%s: %s.%s targeting %s at %s",
                    record.activityName(), record.module(), record.action(), record.target(), formatTimestamp(record));
            default -> "I'm not sure what to tell you about that.";
        };
    }

    private String formatTimestamp(ActivityRecord record) {
        LocalDateTime dt = LocalDateTime.parse(record.timestamp());
        return DateTimeFormatter.ofPattern("MMMM d 'at' h:mm a").format(dt);
    }
    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws IOException {
        switch (command.getAction()) {
            case "recall":
                return recall(command.getParams());
            case "store":
                return "I will remember that";
                
            default:
                return "";
        }
    }


    @Override
    public String getName() {
        return "memory";
    }

    @Override
    public String getDescription() {
        return """
            - recall: Find a previously recorded activity.
              Params: {"activityName": "<activity>", "field": "all|target|timestamp|action"}.
            """;
    }
}
