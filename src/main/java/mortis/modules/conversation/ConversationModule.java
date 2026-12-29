package mortis.modules.conversation;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public class ConversationModule implements Module {

    @Override
    public String getName() {
        return "conversation";
    }

    @Override
    public String getDescription() {
        return """
            - respond: Use for greetings, small talk, or when the user shares
              information without requesting an action (e.g. "I'm working on
              a new project"). Params: {"message": "<final user-facing reply>"}.
            """;
    }

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws Exception {
        Object message = command.get("message");
        if (message == null || message.toString().isBlank()) {
            throw new IllegalArgumentException("Conversation reply is missing its message.");
        }
        return message.toString();
    }
}