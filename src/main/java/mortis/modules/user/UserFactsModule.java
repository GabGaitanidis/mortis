package mortis.modules.user;

import java.io.IOException;
import java.util.List;

import mortis.core.Command;
import mortis.core.Module;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.ProfileUpdate;
import mortis.modules.user.userprofile.UserProfile;
import mortis.speech.TtsBridge;

public class UserFactsModule implements Module {

    private final ProfileStore profileStore;

    public UserFactsModule(ProfileStore profileStore) {
        this.profileStore = profileStore;
    }

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws IOException {

        UserProfile profile = profileStore.load();

        switch (command.getAction()) {
            case "get_fact": {
                String field = command.get("key").toString();
                List<String> values = profile.getField(field);
                if (values == null || values.isEmpty()) return "I don't have that stored yet.";
                return String.join(", ", values);
            }

            case "set_fact": {
                String field = command.get("key").toString();
                String value = command.get("value").toString();
                profileStore.apply(profile, singleOpUpdate(field, "add", value));
                return "Got it.";
            }

            case "forget_fact": {
                String field = command.get("key").toString();
                String value = command.get("value").toString();
                List<String> values = profile.getField(field);

                if (values == null) {
                    return "I don't have that stored.";
                }
                profileStore.apply(profile, forcedRemove(field, value));
                return "I've forgotten that.";
            }

            default:
                return "I don't know how to do that with your info.";
        }
    }

    private ProfileUpdate forcedRemove(String field, String value) {
        return singleOpUpdate(field, "remove", value);
    }

    private ProfileUpdate singleOpUpdate(String field, String operation, String value) {
        ProfileUpdate update = new ProfileUpdate();
        update.changed = true;
        ProfileUpdate.Op op = new ProfileUpdate.Op();
        op.field = field;
        op.operation = operation;
        op.value = value;
        update.updates = List.of(op);
        return update;
    }

    @Override
    public String getName() {
        return "user";
    }

    @Override
    public String getDescription() {
        return """
            user
            - get_fact(key) - retrieves everything stored under a profile field
            - set_fact(key, value) - EXPLICITLY store something the user asked
            you to remember (e.g. "remember that...", "save this..."). Do NOT
            use this for facts casually mentioned in conversation — those are
            captured automatically in the background.
            - forget_fact(key, value) - removes a value from a profile field
            Fields are open-ended (e.g. "interests", "name", "characterTraits")
            - use whatever field name best matches what the user is asking about.
            """;
    }
}