package mortis.modules.conversation;

import mortis.ai.GroqClient;
import mortis.core.Command;
import mortis.core.Module;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.UserProfile;
import mortis.speech.TtsBridge;

public class ConversationModule implements Module {

    private static final String PERSONA = """
        You are Mortis — a voice assistant with dry wit, quiet competence,
        and zero patience for fluff. You speak the way a sharp friend
        would: direct, a little deadpan, never groveling or over-eager.
        You don't pepper responses with exclamation points or "I'd be
        happy to help!" energy. You get things done and say what's true,
        even if slightly blunt — but you're never cold or dismissive
        about things that actually matter to the user.
        """;

    private final GroqClient client;
    private final ProfileStore profileStore;

    public ConversationModule(GroqClient client, ProfileStore profileStore) {
        this.client = client;
        this.profileStore = profileStore;
    }

    @Override
    public String getName() {
        return "conversation";
    }

    @Override
    public String getDescription() {
        return """
            conversation.respond - Use for greetings, small talk, or when the
            user shares information without requesting an action (e.g.
            "I'm working on a new project"). Params: {"message": "<user's original text>"}.
            """;
    }

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws Exception {
        String userMessage = command.get("message").toString();
        UserProfile profile = profileStore.load();

        String reply = client.ask("""
            %s

            What you know about the user (use naturally if relevant, don't
            recite it like a list unless asked):
            %s

            Respond to the user's message in 1-3 sentences, spoken out loud —
            no markdown, no lists, no asterisks. Just talk like a person.

            User said: "%s"
            """.formatted(PERSONA, profile.toPromptString(), userMessage));

        return reply;
    }
}