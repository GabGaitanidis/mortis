package mortis.ai;

import java.io.FileNotFoundException;
import java.util.List;
import mortis.core.Module;
import mortis.modules.user.UserFactsHandler;
import mortis.speech.*;

public class AIManager {
    private final GroqClient client;
    private final SttBridge sttBridge;
    private final TtsBridge ttsBridge;

    public AIManager(SttBridge sttBridge, TtsBridge ttsBridge, List<Module> modules) {
        this.client = new GroqClient(modules);
        this.sttBridge = sttBridge;
        this.ttsBridge = ttsBridge;
    }

    public String getData(ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory) throws Exception {
        return process(sttBridge.listenOnce(), recentMemory, memoryData, memory);
    }

    public String getData(ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory, String transcript) throws Exception {
        return process(transcript, recentMemory, memoryData, memory);
    }

    private String process(String transcript, ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory) throws FileNotFoundException, Exception {
        System.out.println("transcript: " + transcript);

        if (transcript == null || transcript.isBlank() || transcript.equals("no input")) {
            try {
                ttsBridge.speak("Call me again if you need anything");
            } catch(Exception ignored) {}
            return null;
        }

        List<ActivityRecord> relevantMatches = memory.searchRelevant(transcript, 5);

        return client.ask(
            transcript,
            List.of("google.txt", "report.docx", "notes.md"),
            List.of("discord"),
            recentMemory,
            memoryData,
            relevantMatches,
            new UserFactsHandler().getKeysAString()
        );
    }
}