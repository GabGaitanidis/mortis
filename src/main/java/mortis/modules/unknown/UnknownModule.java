package mortis.modules.unknown;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class UnknownModule implements Module {
    
    @Override
    public String execute(Command command, TtsBridge ttsBridge) {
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