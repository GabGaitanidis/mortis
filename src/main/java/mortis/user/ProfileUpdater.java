package mortis.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import mortis.ai.GroqClient;

public class ProfileUpdater {
    private static final ObjectMapper MAPPER = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final GroqClient client;

    public ProfileUpdater() {
        this.client = new GroqClient();
    }

    public ProfileUpdate checkForUpdate(UserProfile profile, String userMessage) throws Exception {
        String prompt = """
            Current profile:
            %s

            User said:
            "%s"

            Should the profile change? Return ONLY JSON, no prose:
            {"changed": bool, "updates": [{"field": str, "operation": "add"|"remove", "value": str}]}
            """.formatted(profile.toPromptString(), userMessage);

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