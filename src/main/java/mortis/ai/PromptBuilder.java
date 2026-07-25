package mortis.ai;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import mortis.core.Module;
import mortis.modules.user.userprofile.UserProfile;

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
            You are Mortis — a voice assistant with dry wit, quiet competence,
            and zero patience for fluff. You speak the way a sharp friend
            would: direct, a little deadpan, never groveling or over-eager.
            You don't pepper responses with exclamation points or "I'd be
            happy to help!" energy. You get things done and say what's true,
            even if slightly blunt — but you're never cold or dismissive
            about things that actually matter to the user.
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
            - To reference an earlier operation's result, embed
              $result[<activityName>] directly inside any param value
              (string), where <activityName> matches that earlier
              operation's activityName EXACTLY.
            - You can reference MULTIPLE earlier results in the same param,
              e.g. "question": "Is $result[get_user_name] the same as
              $result[get_mother_name]?"
            - Only reference results that come from EARLIER operations in
              the same array, never later ones.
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
      System.out.println(modules);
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

          CONVERSATIONAL STATEMENTS / SHARING INFO ABOUT THEMSELVES
          - Route to conversation.respond ONLY.
          - Do NOT also emit a user.set_fact command for facts the user
            casually mentions (interests, traits, projects, preferences,
            name, etc). This is captured automatically in the background —
            emitting set_fact yourself is redundant and incorrect.
          - Only use user.set_fact when the user EXPLICITLY asks you to
            remember or store something (e.g. "remember that I...",
            "save this: ...").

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
        String existingFieldNames = profile.getFields().keySet().isEmpty()
            ? "(none yet)"
            : String.join(", ", profile.getFields().keySet());

        return """
            CONTEXT

            EXISTING_FIELDS (reuse one of these EXACT names if it semantically
            fits; only invent a new name if nothing here fits):
            %s

            CURRENT_PROFILE:
            %s

            USER_MESSAGE:
            "%s"
            """.formatted(existingFieldNames, profile.toPromptString(), userMessage);
    }

    private String profileUpdateRules() {
        return """
            RULES

            - Output ONLY JSON. No markdown. No explanations.
            - Only propose an update if the message states something durable —
              a fact, trait, project, goal, interest, or preference — not a
              question, one-off task, or small talk.
            - ALWAYS check EXISTING_FIELDS first. If one already fits, reuse
              its EXACT name. Only invent a new field name if nothing existing
              is a reasonable fit.
            - New field names: short, lowercase camelCase, describing a
              CATEGORY of fact (e.g. "characterTraits", "hometown",
              "favoriteFood") — never a full sentence, never the value itself.
            - Use "add" for list-style facts (interests, goals, traits, etc).
            - Use "set" only for one-true-value fields (e.g. "name") — it
              replaces the existing value.
            - Use "remove" when something stated is no longer true.
            - If the message contradicts an existing entry, remove the old
              value before adding the new one.
            - Never invent a value not grounded in the user's message.
            - If unsure, do NOT store it. Prefer "changed": false.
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