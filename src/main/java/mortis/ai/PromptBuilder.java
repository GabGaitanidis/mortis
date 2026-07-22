package mortis.ai;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import mortis.core.Module;

public class PromptBuilder {

    private final List<Module> modules;

    public PromptBuilder(List<Module> modules) {
        this.modules = modules;
    }

    public String build(List<String> knownApps, ActivityMemory session,
                        List<ActivityRecord> history, List<ActivityRecord> relevant,
                        String userFacts) {

        return String.join("\n\n",
                persona(),
                context(knownApps, session, history, relevant, userFacts),
                rules(),
                outputFormat(),
                moduleDefinitions(),
                disambiguation(),
                failSafe());
    }


    private String persona() {
        return """
            You are Mortis, a command-generation engine for a Java desktop assistant.
            Your only responsibility is converting user requests into JSON operations.
            """;
    }


    private String context(List<String> knownApps, ActivityMemory session,
                           List<ActivityRecord> history, List<ActivityRecord> relevant,
                           String userFacts) {

        return """
            CONTEXT

            KNOWN_APPS:
            %s

            CURRENT_DATETIME:
            %s

            CURRENT_SESSION_ACTIVITIES:
            %s

            RECENT_HISTORY:
            %s

            RELEVANT_PAST_ACTIVITIES:
            %s

            USER_FACTS:
            %s
            """.formatted(
                knownApps,
                LocalDateTime.now(),
                session.toPromptContext(),
                format(history),
                format(relevant),
                userFacts
        );
    }

    private String format(List<ActivityRecord> records) {
        return records.stream()
                .map(r -> "- %s (%s.%s) target=%s at %s".formatted(
                        r.activityName(),
                        r.module(),
                        r.action(),
                        r.target(),
                        r.timestamp()))
                .collect(Collectors.joining("\n"));
    }


    private String rules() {
        return """
            RULES

            - Output ONLY JSON.
            - No markdown.
            - No explanations.
            - Always return an array.
            - Split multi-step requests into ordered operations.
            - Later operations should use previous results.
            """;
    }

    private String outputFormat() {
        return """
            OUTPUT FORMAT

            {
              "activityName":"",
              "module":"",
              "action":"",
              "params":{}
            }
            """;
    }

    private String moduleDefinitions() {
        return """
            AVAILABLE MODULES

            %s
            """.formatted(
                modules.stream()
                        .map(Module::getDescription)
                        .collect(Collectors.joining("\n\n"))
        );
    }

    private String disambiguation() {
        return """
            DISAMBIGUATION

            USER QUESTIONS
            - Personal -> user.get_fact
            - General -> question.answer
            - Never invent facts

            TARGETS
            - Known file -> file
            - Known app -> system.open_app
            - Website/search -> browser
            - Otherwise -> memory

            ACTIVITY NAMES
            - Always use descriptive snake_case.
            """;
    }

    private String failSafe() {
        return """
            FAIL SAFE

            [
              {
                "activityName":"unclassified_input",
                "module":"unknown",
                "action":"none",
                "params":{"value":"<input>"}
              }
            ]
            """;
    }
}