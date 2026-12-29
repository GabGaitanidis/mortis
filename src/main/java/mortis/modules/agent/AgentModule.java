package mortis.modules.agent;

import mortis.ai.FileEditAgent;
import mortis.ai.GroqClient;
import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public final class AgentModule implements Module {
    private final FileEditAgent fileEditAgent;

    public AgentModule(GroqClient client) {
        this.fileEditAgent = new FileEditAgent(client);
    }

    @Override
    public String getName() {
        return "agent";
    }

    @Override
    public String getDescription() {
        return """
                - edit_file(path, instruction): Edit one existing text file
                  inside Desktop. Mortis reads the file, re-evaluates the
                  requested change against its contents, asks if ambiguous,
                  writes atomically, and verifies the result. Use only for an
                  explicit user-requested edit; do not use to create or delete
                  files. Limited to one bounded edit per request.
                """;
    }

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws Exception {
        if (!"edit_file".equals(command.getAction())) {
            throw new IllegalArgumentException("Unknown agent action: " + command.getAction());
        }
        return fileEditAgent.editFile(command.get("path"), command.get("instruction"));
    }
}
