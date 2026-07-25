package mortis.core;

import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import mortis.ai.GroqClient;
import mortis.modules.browser.*;
import mortis.modules.calendar.CalendarModule;
import mortis.modules.conversation.ConversationModule;
import mortis.modules.file.*;
import mortis.modules.memory.MemoryModule;
import mortis.modules.question.QuestionModule;
import mortis.modules.system.SystemModule;
import mortis.modules.unknown.UnknownModule;
import mortis.modules.user.UserFactsModule;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.speech.TtsBridge;

public class CommandRouter {
    private static final Pattern RESULT_REF = Pattern.compile("\\$result\\[([^\\]]+)\\]");

    private Map<String, Module> modules = new HashMap<>();
    private TtsBridge ttsBridge;

   public CommandRouter(TtsBridge ttsBridge, GroqClient client, ProfileStore profileStore) throws IOException {
    modules.put("file", new FileModule());
    modules.put("browser", new BroswerModule());
    modules.put("question", new QuestionModule(client));
    modules.put("unknown", new UnknownModule());
    modules.put("memory", new MemoryModule());
    modules.put("calendar", new CalendarModule());
    modules.put("user", new UserFactsModule(profileStore));
    modules.put("system", new SystemModule());
    modules.put("conversation", new ConversationModule(client, profileStore));
    this.ttsBridge = ttsBridge;
}

    public void RouteAll(List<Command> commands) throws Exception {
        Map<String, String> resultsByActivity = new HashMap<>();
        Map<String, String> resultsByKey = new HashMap<>();

        for (Command command : commands) {
            try {
                resolveReferences(command, resultsByActivity, resultsByKey);

                Module module = modules.get(command.getModule());
                if (module == null) {
                    System.out.println("unknown module: " + command.getModule());
                    continue;
                }

                String result = module.execute(command, ttsBridge);
                resultsByActivity.put(command.getActivityName(), result);

                Object keyParam = command.getParams().get("key");
                if (keyParam != null) {
                    resultsByKey.put(keyParam.toString(), result);
                }

                boolean hasMore = commands.indexOf(command) < commands.size() - 1;
                ttsBridge.speak(hasMore ? result + " and" : result);

            } catch (Exception e) {
                System.err.println("Command failed: " + command.getActivityName() + " - " + e.getMessage());
            }
        }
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
                    System.err.println("[CHAIN] could not resolve reference: " + reference);
                    replacement = matcher.group(0); 
                }
                matcher.appendReplacement(resolved, Matcher.quoteReplacement(replacement));
            }
            matcher.appendTail(resolved);

            entry.setValue(resolved.toString());
        }
    }
}