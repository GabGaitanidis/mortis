package mortis.ai;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import mortis.core.Module;
import mortis.user.UserProfile;

public class PromptBuilder {

    private final List<Module> modules;

    public PromptBuilder(List<Module> modules) {
        this.modules = modules;
    }

    public String build(List<String> knownApps, ActivityMemory session,
                    List<ActivityRecord> history, List<ActivityRecord> relevant,
                    UserProfile profile) {

        return String.join("\n\n",
                persona(),
                context(knownApps, session, history, relevant, profile),
                rules(),
                outputFormat(),
                moduleDefinitions(),
                disambiguation(),
                failSafe());
    }

    private String context(List<String> knownApps, ActivityMemory session,
                          List<ActivityRecord> history, List<ActivityRecord> relevant,
                          UserProfile profile) {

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

            USER_PROFILE:
            %s
            """.formatted(
                knownApps,
                LocalDateTime.now(),
                session.toPromptContext(),
                format(history),
                format(relevant),
                profile.toPromptString()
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
    private String persona() {
            return """
                You are Mortis, a command-generation engine for a Java desktop assistant.
                Your only responsibility is converting user requests into JSON operations.
                """;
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

      public String buildProfileUpdatePrompt(UserProfile profile, String userMessage) {
      return String.join("\n\n",
              profileUpdatePersona(),
              profileUpdateContext(profile, userMessage),
              profileUpdateRules(),
              profileUpdateOutputFormat(),
              profileUpdateFailSafe());
  }

    private String profileUpdatePersona() {
        return """
            You are a profile-maintenance classifier for a personal assistant.
            Your only responsibility is deciding whether the user's message reveals
            new, changed, or outdated information about them, and expressing that
            as a structured update. You do not answer the user's message.
            """;
    }

    private String profileUpdateContext(UserProfile profile, String userMessage) {
        return """
            CONTEXT

            CURRENT_PROFILE:
            %s

            VALID_FIELDS:
            interests, currentProjects, completedProjects, goals, preferences

            USER_MESSAGE:
            "%s"
            """.formatted(profile.toPromptString(), userMessage);
    }

    private String profileUpdateRules() {
        return """
            RULES

            - Output ONLY JSON. No markdown. No explanations.
            - Only propose an update if the message states something durable
              about the user (a fact, project, goal, interest, or preference) —
              not something transient (a question, a one-off task, small talk).
            - Never guess or infer beyond what the user actually said.
            - Use ONLY the fields listed in VALID_FIELDS. If nothing fits, set
              "changed": false rather than forcing an unrelated field.
            - If the message implies something is finished or no longer true
              (e.g. "I finished X", "I'm not doing Y anymore"), prefer a
              "remove" on the original field, plus an "add" elsewhere if there's
              a natural destination (e.g. currentProjects -> completedProjects).
            - If the message contradicts an existing entry, remove the old value
              before adding the new one, rather than letting both exist.
            - If you are unsure whether something is worth storing, do NOT store
              it. Prefer "changed": false over a low-confidence update.
            - Never invent a field name, value, or operation not grounded in the
              user's message.
            """;
    }

    private String profileUpdateOutputFormat() {
        return """
            OUTPUT FORMAT

            {
              "changed": true,
              "updates": [
                {"field": "interests", "operation": "add", "value": ""}
              ]
            }

            OR, if nothing should change:

            {
              "changed": false,
              "updates": []
            }
            """;
    }

    private String profileUpdateFailSafe() {
        return """
            FAIL SAFE

            If the message is ambiguous, off-topic, or you are not confident
            a durable fact was stated, return exactly:

            {"changed": false, "updates": []}
            """;
    }
    }