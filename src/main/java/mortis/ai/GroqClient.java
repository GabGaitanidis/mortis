package mortis.ai;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import mortis.core.Module;
import mortis.modules.agent.AgentModule;
import mortis.modules.conversation.ConversationModule;
import mortis.modules.user.userprofile.UserProfile;
import mortis.utils.Env;

public class GroqClient {
    private static final String API_KEY = Env.get("GROQ_API_KEY", "");
    private static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String MODEL = Env.get("GROQ_MODEL", "openai/gpt-oss-120b");
    private static final int MAX_SERVER_RETRIES = 2;
    private final CharacterStore characterStore = new CharacterStore();
    private ConversationModule conversationModule;
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final List<Module> modules;

    public GroqClient(List<Module> modules) {
        this.conversationModule = new ConversationModule();
        this.modules = modules;
        this.modules.add(conversationModule);
        this.modules.add(new AgentModule(this));
    }

    public GroqClient() {
      this.modules = null;
    }
    public List<Module> getModules() {
        return modules;
    }
    public String ask(String userInput, List<String> knownFiles, List<String> knownApps,
                      ActivityMemory recentMemory, List<ActivityRecord> memoryData,
                      List<ActivityRecord> relevantMatches, UserProfile userFacts,
                      List<DiaryEntry> diaryEntries) throws Exception {
        requireApiKey();

        PromptBuilder builder = new PromptBuilder(modules);
        String systemPrompt = builder.build(
                knownApps,
                recentMemory,
                memoryData,
                relevantMatches,
                userFacts,
                diaryEntries,
                characterStore.load()
        );

        JsonObject payload = new JsonObject();
        payload.addProperty("model", MODEL);
        payload.addProperty("temperature", 0.2);
        payload.addProperty("max_completion_tokens", 1024);
        addReasoningEffort(payload);

        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userInput));
        payload.add("messages", messages);

        HttpResponse<String> response = sendRequest(payload);
        return extractContent(response.body());
    }


    public String ask(String userInput) throws Exception {
        return ask(userInput, userInput);
    }

    public String ask(String systemPrompt, String userInput) throws Exception {
        requireApiKey();
        JsonObject payload = new JsonObject();
        payload.addProperty("model", MODEL);
        payload.addProperty("temperature", 0.2);
        payload.addProperty("max_completion_tokens", 1024);
        addReasoningEffort(payload);

        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userInput));
        payload.add("messages", messages);

        HttpResponse<String> response = sendRequest(payload);
        return extractContent(response.body());
    }

    private void requireApiKey() {
        if (API_KEY.isBlank()) {
            throw new IllegalStateException(
                    "GROQ_API_KEY is missing. Set it in the environment or in Mortis' .env configuration file.");
        }
    }

    private void addReasoningEffort(JsonObject payload) {
        if (MODEL.startsWith("openai/gpt-oss-")) {
            payload.addProperty("reasoning_effort", "low");
        }
    }





    private JsonObject message(String role, String content) {
        JsonObject obj = new JsonObject();
        obj.addProperty("role", role);
        obj.addProperty("content", content);
        return obj;
    }

    private HttpResponse<String> sendRequest(JsonObject payload) throws IOException, InterruptedException {
        for (int attempt = 0; ; attempt++) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(URL))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + API_KEY)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return response;
            }
            if (status >= 500 && attempt < MAX_SERVER_RETRIES) {
                Thread.sleep(250L * (attempt + 1));
                continue;
            }
            throw new IOException(apiErrorMessage(response));
        }
    }

    private String apiErrorMessage(HttpResponse<String> response) {
        String detail = "";
        try {
            JsonElement parsed = JsonParser.parseString(response.body());
            if (parsed.isJsonObject()) {
                JsonElement error = parsed.getAsJsonObject().get("error");
                if (error != null) {
                    if (error.isJsonObject() && error.getAsJsonObject().has("message")) {
                        JsonElement errorMessage = error.getAsJsonObject().get("message");
                        detail = errorMessage.isJsonPrimitive()
                                ? errorMessage.getAsString()
                                : errorMessage.toString();
                    } else {
                        detail = error.isJsonPrimitive() ? error.getAsString() : error.toString();
                    }
                }
            }
        } catch (JsonParseException ignored) {
        }

        String message = "Groq API request failed with HTTP " + response.statusCode();
        return detail.isBlank() ? message + "." : message + ": " + detail;
    }

    private String extractContent(String body) throws IOException {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();

        if(root.has("error"))
            throw new IOException(root.get("error").toString());

        JsonObject choice = root.getAsJsonArray("choices").get(0).getAsJsonObject();
        if (choice.has("finish_reason")
                && "length".equals(choice.get("finish_reason").getAsString())) {
            throw new IOException(
                    "Groq output reached its completion limit and may be incomplete; dependent actions were stopped.");
        }
        return choice.getAsJsonObject("message").get("content").getAsString();
    }

}