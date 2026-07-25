package mortis.modules.user.userprofile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import mortis.ai.GroqClient;
import mortis.ai.PromptBuilder;

public class ProfileUpdater {
    private static final ObjectMapper MAPPER = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final GroqClient client;
    private final PromptBuilder promptBuilder;

    public ProfileUpdater(GroqClient client, PromptBuilder promptBuilder) {
        this.client = client;
        this.promptBuilder = promptBuilder;
    }

    public ProfileUpdate checkForUpdate(UserProfile profile, String userMessage) throws Exception {
        String prompt = promptBuilder.buildProfileUpdatePrompt(profile, userMessage);
        String raw = client.ask(prompt);
        return parseJson(raw, ProfileUpdate.class);
    }

    private <T> T parseJson(String raw, Class<T> clazz) {
        try {
            String cleaned = raw.replaceAll("```json|```", "").trim();
            return MAPPER.readValue(cleaned, clazz);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse LLM JSON response: " + raw, e);
        }
    }
}