package mortis.modules.unknown;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.SpeechOutput;

public class UnknownModule implements Module {
    
    @Override
    public String execute(Command command, SpeechOutput speechOutput) {
        return "Sorry, I didn't catch that.";
    }

    @Override
    public String getName() {
        return "unknown";
    }

    @Override
    public String getDescription() {
        return """
            unknown
            - none(value)
            Used when the user's request cannot be classified into any other module.
            """;
    }
}