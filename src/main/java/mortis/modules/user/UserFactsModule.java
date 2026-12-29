package mortis.modules.user;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import mortis.core.Command;
import mortis.core.Module;
import mortis.ai.DiaryEntry;
import mortis.ai.DiaryStore;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.ProfileUpdate;
import mortis.modules.user.userprofile.UserProfile;
import mortis.speech.SpeechOutput;

public class UserFactsModule implements Module {

    private final ProfileStore profileStore;
    private final DiaryStore diaryStore;

    public UserFactsModule(ProfileStore profileStore, DiaryStore diaryStore) {
        this.profileStore = profileStore;
        this.diaryStore = diaryStore;
    }

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws IOException, SQLException {

        UserProfile profile = profileStore.load();

        switch (command.getAction()) {
            case "get_fact": {
                String field = command.get("key").toString();
                List<String> values = profile.getField(field);
                if (values == null || values.isEmpty()) return "I don't have that stored yet.";
                return String.join(", ", values);
            }

            case "get_profile": {
                StringBuilder result = new StringBuilder("Here's what I know about you:\n")
                        .append(profile.toPromptString());
                List<DiaryEntry> entries = diaryStore.recent(20);
                if (!entries.isEmpty()) {
                    result.append("\nRecent diary:\n");
                    for (DiaryEntry entry : entries) {
                        result.append("- ").append(entry.content())
                                .append(" (").append(entry.createdAt()).append(")\n");
                    }
                }
                return result.toString();
            }

            case "set_fact": {
                String field = command.get("key").toString();
                String value = command.get("value").toString();
                profileStore.apply(profile, singleOpUpdate(field, "add", value));
                return "Got it.";
            }

            case "start_interview":
                return profileStore.startInterview();

            case "forget_fact": {
                String field = command.get("key").toString();
                String value = command.get("value").toString();
                List<String> values = profile.getField(field);

                if (values == null) {
                    return "I don't have that profile fact stored.";
                }
                boolean found = values.stream().anyMatch(stored -> stored.equalsIgnoreCase(value));
                if (!found) {
                    return "I don't have that profile fact stored.";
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
            - get_profile - lists the profile and recent diary facts when the user asks what Mortis knows about them
            - set_fact(key, value) - Store a durable personal fact the user
            explicitly asked Mortis to remember or clearly stated about
            themselves. Do not store temporary details or inferred facts.
            - forget_fact(key, value) - removes a value from a profile field
              or the closest matching diary entry
            - start_interview - begins an optional profile interview
            Fields are open-ended (e.g. "interests", "name", "characterTraits")
            - use whatever field name best matches what the user is asking about.
            """;
    }
}