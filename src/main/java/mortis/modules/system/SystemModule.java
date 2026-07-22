package mortis.modules.system;

import java.io.IOException;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class SystemModule implements Module{
    @Override 
    public String execute(Command command, TtsBridge ttsBridge) throws IOException, InterruptedException {
        switch (command.getAction()) {
            case "open_app":
                SystemHandler.executeCommand(command.get("command").toString());
                return "opening";
        
            default:
                return "Sorry I didnt catch that";
        }
    }

    @Override
    public String getName() {
        return "system";
    }

    @Override
    public String getDescription() {
        return """
                system
            - open_app(command)
            - shutdown()
            - volume(level | mute | unmute)
            - get_datetime()
                """;
    }
}
