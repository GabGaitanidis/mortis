package mortis;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import mortis.ai.AIManager;
import mortis.ai.AssistantBackgroundServices;
import mortis.ai.ActivityMemory;
import mortis.ai.ActivityRecord;
import mortis.ai.DiaryStore;
import mortis.ai.GroqClient;
import mortis.ai.Memory;
import mortis.core.Command;
import mortis.core.CommandRouter;
import mortis.core.ConvertToJson;
import mortis.modules.browser.BroswerModule;
import mortis.modules.calendar.CalendarModule;
import mortis.modules.diary.DiaryModule;
import mortis.modules.file.FileModule;
import mortis.modules.memory.MemoryModule;
import mortis.modules.question.QuestionModule;
import mortis.modules.system.SystemModule;
import mortis.modules.unknown.UnknownModule;
import mortis.modules.user.UserFactsModule;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.speech.ConsoleSpeechOutput;
import mortis.speech.GuiSpeechOutput;
import mortis.speech.SpeechOutput;
import mortis.speech.SttBridge;
import mortis.speech.TtsBridge;
import mortis.speech.WaitWakeWord;
import mortis.ui.TextModeWindow;
import mortis.core.Module;
public class Mortis {
    private static volatile boolean shuttingDown = false;

    public static void main(String[] args) throws Exception {
        RunMode mode = parseMode(args);
        Memory memory = new Memory();
        DiaryStore diaryStore = new DiaryStore();
        List<ActivityRecord> memoryData = memory.getRecentRecords();
        TtsBridge ttsBridge = mode == RunMode.VOICE ? new TtsBridge() : null;
        SttBridge sttBridge = mode == RunMode.VOICE ? new SttBridge() : null;
        SpeechOutput speechOutput;

        if (mode == RunMode.VOICE) {
            ttsBridge.start();
            sttBridge.start();
            speechOutput = ttsBridge;
        } else if (mode == RunMode.TEXT_CONSOLE) {
            speechOutput = new ConsoleSpeechOutput();
        } else {
            speechOutput = new GuiSpeechOutput();
        }

        List<Module> modules = new ArrayList<>(List.of(
            new FileModule(),
            new BroswerModule(),
            new UnknownModule(),
            new MemoryModule(),
            new DiaryModule(diaryStore),
            new CalendarModule(),
            new SystemModule()
        ));

        ProfileStore profileStore = new ProfileStore();
        modules.add(new UserFactsModule(profileStore, diaryStore));

        GroqClient client = new GroqClient(modules);
        modules.add(new QuestionModule(client));

        AIManager manager = new AIManager(sttBridge, speechOutput, client, profileStore, diaryStore);
        CommandRouter router = new CommandRouter(speechOutput, client, profileStore, diaryStore);
        ObjectMapper mapper = new ObjectMapper();
        AssistantBackgroundServices backgroundServices =
                new AssistantBackgroundServices(client, diaryStore, profileStore, speechOutput);
        backgroundServices.start();

        if (mode == RunMode.TEXT_GUI) {
            try {
                TextModeWindow.launchWindow(manager, router, mapper, memoryData, memory, speechOutput);
            } finally {
                backgroundServices.close();
            }
            return;
        }

        if (mode == RunMode.TEXT_CONSOLE) {
            try {
                runTextMode(manager, router, mapper, memoryData, memory);
            } finally {
                backgroundServices.close();
            }
            return;
        }

        WaitWakeWord waitWake = new WaitWakeWord();
        waitWake.start();
        ActivityMemory voiceSessionMemory = new ActivityMemory();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("shutdown");
            shuttingDown = true;
            backgroundServices.close();
            try { waitWake.shutdown(); } catch (Exception e) { System.err.println("wake shutdown failed: " + e.getMessage()); }
            try { ttsBridge.shutdown(); } catch (Exception e) { System.err.println("tts shutdown failed: " + e.getMessage()); }
            try { sttBridge.shutdown(); } catch (Exception e) { System.err.println("stt shutdown failed: " + e.getMessage()); }
        }));

        while (!shuttingDown) {
            System.out.println("Waiting for wake word...");
            try {
                waitWake.waitForWakeWord();
            } catch (Exception e) {
                if (shuttingDown) break;
                throw e;
            }
            if (shuttingDown) break;
            String[] welcomePhrases = {"Hello sir! What can I do for you?", "Hey! Any thoughts today?" , "Im listening sir!", "Always there"};
            ttsBridge.speak(welcomePhrases[(int)(Math.random() + 1) * 3]);
            runVoiceNode(manager, router, mapper, speechOutput, voiceSessionMemory, memoryData, memory);
        }
    }

    private static RunMode parseMode(String[] args) {
        if (args.length > 1) {
            throw new IllegalArgumentException("Use one mode: --text, --textConsole, or --voice.");
        }
        if (args.length == 0 || args[0].equals("--voice")) {
            return RunMode.VOICE;
        }
        return switch (args[0]) {
            case "--text" -> RunMode.TEXT_GUI;
            case "--textConsole" -> RunMode.TEXT_CONSOLE;
            default -> throw new IllegalArgumentException(
                    "Unknown mode: " + args[0] + ". Use --text, --textConsole, or --voice.");
        };
    }

    private enum RunMode {
        VOICE,
        TEXT_GUI,
        TEXT_CONSOLE
    }

   private static void runVoiceNode(AIManager manager, CommandRouter router, ObjectMapper mapper,
                                    SpeechOutput speechOutput, ActivityMemory recentMemory,
                                    List<ActivityRecord> memoryData, Memory memory) throws Exception {
    while (!shuttingDown) {
        String transcript = manager.listenOnce();
        if (transcript == null || transcript.isBlank() || transcript.equals("no input")) {
            return;
        }
        try {
            processTextInput(transcript, manager, router, mapper, recentMemory, memoryData, memory);
        } catch (Exception e) {
            System.err.println("Command batch failed: " + e.getMessage());
            speechOutput.speak("Sorry, something went wrong with that.");
        }
    }
}

    public static String processTextInput(String line, AIManager manager, CommandRouter router,
                                            ObjectMapper mapper, ActivityMemory sessionMemory,
                                            List<ActivityRecord> memoryData, Memory memory) throws Exception {
        if (line == null || line.isBlank()) {
            return null;
        }
        String pendingResponse = router.handlePendingInput(line);
        if (pendingResponse != null) {
            sessionMemory.recordTurn(line, pendingResponse);
            return pendingResponse;
        }
        String data = manager.getData(sessionMemory, memoryData, memory, line);
        if (data == null) return null;

        JsonNode jsonData = ConvertToJson.convertToJson(data);

        if (jsonData == null) {
            String response = "Mortis couldn't understand the response. Please try again.";
            sessionMemory.recordTurn(line, response);
            return response;
        }

        String response;
        try {
            response = processItems(jsonData, router, mapper, sessionMemory, memory);
        } catch (Exception e) {
            System.err.println("Command batch failed: " + e.getMessage());
            response = "Sorry, something went wrong while processing that request.";
        }
        sessionMemory.recordTurn(line, response);
        return response;
    }


    private static String processItems(JsonNode jsonData, CommandRouter router, ObjectMapper mapper,
                                       ActivityMemory recentMemory, Memory memory) throws Exception {
        List<Command> commands = new ArrayList<>();

        if (jsonData.isArray()) {
            for (JsonNode item : jsonData) {
                commands.add(buildCommandAndRecord(item, mapper, recentMemory, memory));
            }
        } else {
            commands.add(buildCommandAndRecord(jsonData, mapper, recentMemory, memory));
        }

        return router.RouteAll(commands);
    }

    private static Command buildCommandAndRecord(JsonNode item, ObjectMapper mapper,
                                                ActivityMemory recentMemory, Memory memory) throws IOException {
        Map<String, Object> paramsMap = mapper.convertValue(
            item.get("params"),
            new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {}
        );

        Command command = new Command(
            item.get("activityName").asText(),
            item.get("module").asText(),
            item.get("action").asText(),
            paramsMap
        );

        String module = item.get("module").asText();
        String action = item.get("action").asText();
        boolean confirmationRequired = ("file".equals(module) && "delete".equals(action))
                || ("calendar".equals(module) && !"get_today_events".equals(action));
        if (!confirmationRequired
                && !List.of("memory", "user", "diary", "conversation").contains(module)) {
            ActivityRecord record = convertToActivityRecord(item);
            recentMemory.add(record);
            memory.add(record);
        }

        return command;
    }

   private static void runTextMode(AIManager manager, CommandRouter router, ObjectMapper mapper,
                                  List<ActivityRecord> memoryData, Memory memory) throws Exception {
    System.out.println("Text mode. Type your commands (type 'exit' to quit):");
    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
    ActivityMemory sessionMemory = new ActivityMemory();

    String line;
    while ((line = reader.readLine()) != null) {
        if (line.equalsIgnoreCase("exit")) break;
        try {
            processTextInput(line, manager, router, mapper, sessionMemory, memoryData, memory);
        } catch (Exception e) {
            System.err.println("Request failed: " + e.getMessage());
        }
    }
}


  
   
    private static ActivityRecord convertToActivityRecord(JsonNode item) {
        String activityName = item.get("activityName").asText();
        String module = item.get("module").asText();
        String action = item.get("action").asText();
        JsonNode params = item.get("params");

        String target = extractTarget(module, params);
        String timestamp = java.time.LocalDateTime.now().toString();

        return new ActivityRecord(activityName, module, action, target, timestamp);
    }

    private static String extractTarget(String module, JsonNode params) {
        if (params == null || params.isNull()) {
            return null;
        }
        if (params.has("path")) {
            return params.get("path").asText();
        }
        if (params.has("url")) {
            return params.get("url").asText();
        }
        if (params.has("name")) {
            return params.get("name").asText();
        }
        if (params.has("answer")) {
            return params.get("answer").asText();
        }
        return params.toString();
    }
}