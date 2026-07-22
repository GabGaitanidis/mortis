package mortis.ai;

import java.io.FileNotFoundException;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import mortis.core.Module;
import mortis.modules.user.UserFactsHandler;
import mortis.speech.*;
import mortis.user.ProfileStore;
import mortis.user.ProfileUpdate;
import mortis.user.ProfileUpdater;
import mortis.user.UserProfile;

public class AIManager {
    private final GroqClient client;
    private final SttBridge sttBridge;
    private final TtsBridge ttsBridge;
    private ProfileStore profileStore;
    private ProfileUpdater profileUpdater;

    public AIManager(SttBridge sttBridge, TtsBridge ttsBridge, List<Module> modules) {
        this.client = new GroqClient(modules);
        this.sttBridge = sttBridge;
        this.ttsBridge = ttsBridge;
        this.profileStore = new ProfileStore();
        this.profileUpdater = new ProfileUpdater();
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
        UserProfile profile = profileStore.load();

       CompletableFuture.runAsync(() -> {
            try {
                UserProfile profileForUpdate = profileStore.load();
                ProfileUpdate update = profileUpdater.checkForUpdate(profileForUpdate, transcript);
                System.out.println("[PROFILE] changed=" + update.changed);
                if (update.changed) {
                    update.updates.forEach(op ->
                        System.out.println("[PROFILE] " + op.operation + " " + op.field + " = " + op.value));
                }
                profileStore.apply(profileForUpdate, update);
            } catch (Exception e) {
                throw new RuntimeException("Profile update failed", e);
            }
        }).exceptionally(e -> {
            System.err.println("[PROFILE] update failed: " + e.getMessage());
            e.printStackTrace();
            return null;
        });
        return client.ask(
            transcript,
            List.of("google.txt", "report.docx", "notes.md"),
            List.of("discord"),
            recentMemory,
            memoryData,
            relevantMatches,
            profile
        );
    }
}