package mortis.ai;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import mortis.core.Module;
import mortis.modules.conversation.ConversationModule;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.UserProfile;
import mortis.utils.Env;

public class GroqClient {
    private static final String API_KEY = Env.get("GROQ_API_KEY", "");
    private static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    private ConversationModule conversationModule;
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final List<Module> modules;

    public GroqClient(List<Module> modules, ProfileStore profileStore) {
        this.conversationModule = new ConversationModule(this, profileStore);
        this.modules = modules;
        this.modules.add(conversationModule);
    }

    public GroqClient() {
      this.modules = null;
    }
    public List<Module> getModules() {
        return modules;
    }
    public String ask(String userInput, List<String> knownFiles, List<String> knownApps,
                      ActivityMemory recentMemory, List<ActivityRecord> memoryData,
                      List<ActivityRecord> relevantMatches, UserProfile userFacts) throws Exception {
        

        PromptBuilder builder = new PromptBuilder(modules);
        String systemPrompt = builder.build(
                knownApps,
                recentMemory,
                memoryData,
                relevantMatches,
                userFacts
        );

        JsonObject payload = new JsonObject();
        payload.addProperty("model", "llama-3.3-70b-versatile");
        payload.addProperty("temperature", 0.2);

        JsonArray messages = new JsonArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userInput));
        payload.add("messages", messages);

        try {
            HttpResponse<String> response = sendRequest(payload, 0);
            return extractContent(response.body());
        } catch(IOException e) {
            System.err.println("Groq request failed: " + e.getMessage());
            return fallbackResponse(userInput);
        }
    }


    public String ask(String userInput) throws Exception {
            String systemPrompt = userInput;
            JsonObject payload = new JsonObject();
            payload.addProperty("model", "llama-3.3-70b-versatile");
            payload.addProperty("temperature", 0.2);

            JsonArray messages = new JsonArray();
            messages.add(message("system", systemPrompt));
            messages.add(message("user", userInput));
            payload.add("messages", messages);

            try {
                HttpResponse<String> response = sendRequest(payload, 0);
                return extractContent(response.body());
            } catch(IOException e) {
                System.err.println("Groq request failed: " + e.getMessage());
                return fallbackResponse(userInput);
            }
    }





    private JsonObject message(String role, String content) {
        JsonObject obj = new JsonObject();
        obj.addProperty("role", role);
        obj.addProperty("content", content);
        return obj;
    }

    private HttpResponse<String> sendRequest(JsonObject payload, int attempt) throws IOException, InterruptedException {
        if(attempt > 3) return null;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(URL))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + API_KEY)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if(response.statusCode() == 429) return response;

        if(response.statusCode() >= 400)
            return sendRequest(payload, attempt + 1);

        return response;
    }

    private String extractContent(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();

        if(root.has("error"))
            throw new RuntimeException(root.get("error").toString());

        return root.getAsJsonArray("choices")
                .get(0).getAsJsonObject()
                .getAsJsonObject("message")
                .get("content").getAsString();
    }

    private String fallbackResponse(String input) {
        JsonObject root = new JsonObject();
        root.addProperty("activityName", "web_search");
        root.addProperty("module", "browser");
        root.addProperty("action", "open");

        JsonObject params = new JsonObject();
        String target = input == null || input.isBlank() ? "https://www.youtube.com" : input.trim();

        if(!target.startsWith("http://") && !target.startsWith("https://"))
            target = "https://www.youtube.com/search?q=" + target.replace(" ", "+");

        params.addProperty("url", target);
        root.add("params", params);

        JsonArray arr = new JsonArray();
        arr.add(root);
        return arr.toString();
    }
}