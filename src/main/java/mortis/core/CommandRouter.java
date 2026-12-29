package mortis.core;

import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import mortis.ai.DiaryStore;
import mortis.ai.GroqClient;
import mortis.modules.agent.AgentModule;
import mortis.modules.browser.*;
import mortis.modules.calendar.CalendarModule;
import mortis.modules.conversation.ConversationModule;
import mortis.modules.diary.DiaryModule;
import mortis.modules.file.*;
import mortis.modules.memory.MemoryModule;
import mortis.modules.question.QuestionModule;
import mortis.modules.system.SystemModule;
import mortis.modules.unknown.UnknownModule;
import mortis.modules.user.UserFactsModule;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.speech.SpeechOutput;

public class CommandRouter {
    private static final Pattern RESULT_REF = Pattern.compile("\\$result\\[([^\\]]+)\\]");

    private Map<String, Module> modules = new HashMap<>();
    private SpeechOutput speechOutput;
    private final ProfileStore profileStore;
    private Command pendingConfirmation;

   public CommandRouter(SpeechOutput speechOutput, GroqClient client, ProfileStore profileStore,
                        DiaryStore diaryStore) throws IOException {
    modules.put("file", new FileModule());
    modules.put("browser", new BroswerModule());
    modules.put("agent", new AgentModule(client));
    modules.put("question", new QuestionModule(client));
    modules.put("unknown", new UnknownModule());
    modules.put("memory", new MemoryModule());
    modules.put("calendar", new CalendarModule());
    modules.put("user", new UserFactsModule(profileStore, diaryStore));
    modules.put("diary", new DiaryModule(diaryStore));
    modules.put("system", new SystemModule());
    modules.put("conversation", new ConversationModule());
    this.speechOutput = speechOutput;
    this.profileStore = profileStore;
}

    public String RouteAll(List<Command> commands) throws Exception {
        long agentActions = commands.stream()
                .filter(command -> "agent".equals(command.getModule()))
                .count();
        if (agentActions > 0 && (agentActions != 1 || commands.size() != 1)) {
            String response = "A bounded file edit must be the only action in its request.";
            speechOutput.speak(response);
            return response;
        }

        Map<String, String> resultsByActivity = new HashMap<>();
        Map<String, String> resultsByKey = new HashMap<>();
        List<String> responses = new ArrayList<>();

        for (int index = 0; index < commands.size(); index++) {
            Command command = commands.get(index);
            try {
                resolveReferences(command, resultsByActivity, resultsByKey);

                Module module = modules.get(command.getModule());
                if (module == null) {
                    responses.add("Unknown module: " + command.getModule());
                    continue;
                }

                if (requiresConfirmation(command)) {
                    pendingConfirmation = command;
                    String message = confirmationPrompt(command);
                    responses.add(message);
                    speechOutput.speak(message);
                    break;
                }

                String result = module.execute(command, speechOutput);
                resultsByActivity.put(command.getActivityName(), result);
                boolean usedByLaterCommand = isReferencedLater(command, commands, index);
                if (!usedByLaterCommand && result != null && !result.isBlank()) {
                    responses.add(result);
                }

                Object keyParam = command.getParams().get("key");
                if (keyParam != null) {
                    resultsByKey.put(keyParam.toString(), result);
                }

                boolean hasMore = index < commands.size() - 1;
                if (!usedByLaterCommand && result != null && !result.isBlank()) {
                    speechOutput.speak(hasMore ? result + " and" : result);
                }

            } catch (Exception e) {
                String message = "Command failed: " + command.getActivityName() + " - " + e.getMessage();
                System.err.println(message);
                responses.add(message);
            }
        }
        return String.join(System.lineSeparator(), responses);
    }

    private boolean isReferencedLater(Command command, List<Command> commands, int commandIndex) {
        for (int index = commandIndex + 1; index < commands.size(); index++) {
            for (Object value : commands.get(index).getParams().values()) {
                if (!(value instanceof String text)) {
                    continue;
                }
                Matcher matcher = RESULT_REF.matcher(text);
                while (matcher.find()) {
                    if (command.getActivityName().equals(matcher.group(1))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public String handlePendingInput(String input) throws Exception {
        if (pendingConfirmation != null) {
            if (isAffirmative(input)) {
                Command approved = pendingConfirmation;
                pendingConfirmation = null;
                Module module = modules.get(approved.getModule());
                String result = module.execute(approved, speechOutput);
                String response = result == null || result.isBlank()
                        ? "The approved action finished without a response."
                        : result;
                speechOutput.speak(response);
                return response;
            }
            if (isNegative(input)) {
                pendingConfirmation = null;
                String response = "Cancelled. I didn't make that change.";
                speechOutput.speak(response);
                return response;
            }
            String response = "I still need a clear yes or no before I make that change.";
            speechOutput.speak(response);
            return response;
        }

        if (profileStore.interviewIsActive()) {
            if (input.strip().equalsIgnoreCase("cancel interview")
                    || input.strip().equalsIgnoreCase("stop interview")) {
                profileStore.cancelInterview();
                String response = "Interview stopped. Your answers so far are saved.";
                speechOutput.speak(response);
                return response;
            }
            String response = profileStore.answerInterview(input);
            speechOutput.speak(response);
            return response;
        }
        return null;
    }

    private boolean requiresConfirmation(Command command) {
        return ("file".equals(command.getModule()) && "delete".equals(command.getAction()))
                || ("calendar".equals(command.getModule())
                    && !"get_today_events".equals(command.getAction()));
    }

    private String confirmationPrompt(Command command) throws IOException {
        if ("file".equals(command.getModule())) {
            return "I'm about to delete " + mortis.modules.file.FileModule.resolvePath(command.get("path"))
                    + ". Reply yes to proceed or no to cancel.";
        }
        return "I'm about to change your calendar: "
                + command.getParams().getOrDefault("summary", "calendar event")
                + " (" + command.getParams().getOrDefault("start", "time not specified")
                + " to " + command.getParams().getOrDefault("end", "time not specified")
                + "). Reply yes to proceed or no to cancel.";
    }

    private boolean isAffirmative(String input) {
        return input != null && input.strip().matches("(?i)(yes|y|confirm|approve)[.!]?");
    }

    private boolean isNegative(String input) {
        return input != null && input.strip().matches("(?i)(no|n|cancel|stop)[.!]?");
    }

  
    private void resolveReferences(Command command, Map<String, String> resultsByActivity, Map<String, String> resultsByKey) {
        for (Map.Entry<String, Object> entry : command.getParams().entrySet()) {
            Object value = entry.getValue();
            if (!(value instanceof String strVal)) continue;

            Matcher matcher = RESULT_REF.matcher(strVal);
            StringBuilder resolved = new StringBuilder();

            while (matcher.find()) {
                String reference = matcher.group(1);
                String replacement = resultsByActivity.get(reference);
                if (replacement == null) replacement = resultsByKey.get(reference);
                if (replacement == null) {
                    throw new IllegalStateException("Cannot resolve result reference: " + reference);
                }
                matcher.appendReplacement(resolved, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(resolved);

            entry.setValue(resolved.toString());
        }
    }
}