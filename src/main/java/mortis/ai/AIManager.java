package mortis.ai;

import java.util.List;

import mortis.ai.DiaryEntry;
import mortis.ai.DiaryStore;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.UserProfile;
import mortis.speech.SpeechOutput;
import mortis.speech.SttBridge;

public class AIManager {
    public final GroqClient client;
    private final SttBridge sttBridge;
    private final SpeechOutput speechOutput;
    private final ProfileStore profileStore;
    private final DiaryStore diaryStore;

    public AIManager(SttBridge sttBridge, SpeechOutput speechOutput, GroqClient client,
                     ProfileStore profileStore, DiaryStore diaryStore) {
        this.client = client;
        this.sttBridge = sttBridge;
        this.speechOutput = speechOutput;
        this.profileStore = profileStore;
        this.diaryStore = diaryStore;
    }

    public String listenOnce() throws Exception {
        if (sttBridge == null) {
            throw new IllegalStateException("Speech recognition is only available in voice mode.");
        }
        return sttBridge.listenOnce();
    }

    public String getData(ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory) throws Exception {
        if (sttBridge == null) {
            throw new IllegalStateException("Speech recognition is only available in voice mode.");
        }
        return process(sttBridge.listenOnce(), recentMemory, memoryData, memory);
    }

    public String getData(ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory, String transcript) throws Exception {
        return process(transcript, recentMemory, memoryData, memory);
    }

    private String process(String transcript, ActivityMemory recentMemory, List<ActivityRecord> memoryData, Memory memory) throws Exception {
        System.out.println("transcript: " + transcript);

        if (transcript == null || transcript.isBlank() || transcript.equals("no input")) {
            try {
                speechOutput.speak("Call me again if you need anything");
            } catch(Exception ignored) {}
            return null;
        }

        List<ActivityRecord> relevantMatches = memory.searchRelevant(transcript, 5);
        UserProfile profile = profileStore.load();
        List<DiaryEntry> relevantDiary = diaryStore.searchRelevant(transcript, 5);

        return client.ask(
            transcript,
            List.of("google.txt", "report.docx", "notes.md"),
            List.of("discord"),
            recentMemory,
            memoryData,
            relevantMatches,
            profile,
            relevantDiary
        );
    }
}