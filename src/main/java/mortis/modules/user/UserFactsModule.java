package mortis.modules.user;

import java.io.IOException;

import mortis.core.Command;
import mortis.core.Module;
import mortis.speech.TtsBridge;

public class UserFactsModule implements Module {

    private final UserFactsHandler handler;

    public UserFactsModule() throws IOException {
        this.handler = new UserFactsHandler();
    }

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws IOException {

        switch (command.getAction()) {

            case "get_fact":
                try {
                    String value = handler.get(command.get("key").toString());

                    if (value == null) {
                        return "I don't have that stored.";
                    }

                    return value;

                } catch (Exception e) {
                    return "I cannot find that right now.";
                }

            case "set_fact":
                try {
                    handler.set(
                            command.get("key").toString(),
                            command.get("value").toString());

                    return "Looks like I learned something.";

                } catch (Exception e) {
                    return "Something went wrong. Check the logs.";
                }

            case "forget_fact":
                try {
                    handler.forget(command.get("key").toString());

                    return "I've forgotten that.";

                } catch (Exception e) {
                    return "Something went wrong. Check the logs.";
                }

            default:
                return "I don't know how to do that with your info.";
        }
    }

    @Override
    public String getName() {
        return "user";
    }

    @Override
    public String getDescription() {
        return """
            user
            - set_fact(key, value)
            - get_fact(key)
            - forget_fact(key)
            """;
    }
}