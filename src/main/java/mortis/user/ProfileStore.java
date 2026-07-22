package mortis.user;

import com.fasterxml.jackson.databind.ObjectMapper;

import mortis.utils.Env;

import com.fasterxml.jackson.databind.DeserializationFeature;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class ProfileStore {
    private static final ObjectMapper MAPPER = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final Path path = Path.of(Env.get("PROFILE_PATH", null).toString());

    public UserProfile load() {
        try {
            File file = path.toFile();
            if (!file.exists()) {
                return new UserProfile();
            }
            return MAPPER.readValue(file, UserProfile.class);
        } catch (IOException e) {
            System.err.println("Failed to load profile, starting fresh: " + e.getMessage());
            return new UserProfile();
        }
    }

    public void apply(UserProfile profile, ProfileUpdate update) {
        if (!update.changed) return;

        for (ProfileUpdate.Op op : update.updates) {
            List<String> field = getFieldList(profile, op.field);
            if (field == null) {
                System.err.println("Unknown profile field, skipping: " + op.field);
                continue;
            }
            if (op.operation.equals("add") && !field.contains(op.value)) {
                field.add(op.value);
            } else if (op.operation.equals("remove")) {
                field.remove(op.value);
            }
        }
        save(profile);
    }

    private List<String> getFieldList(UserProfile profile, String fieldName) {
        return switch (fieldName) {
            case "interests" -> profile.getInterests();
            case "currentProjects" -> profile.getCurrentProjects();
            case "completedProjects" -> profile.getCompletedProjects();
            case "goals" -> profile.getGoals();
            case "preferences" -> profile.getPreferences();
            default -> null;
        };
    }

    private void save(UserProfile profile) {
        try {
            File file = path.toFile();
            File parentDir = file.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(file, profile);
        } catch (IOException e) {
            System.err.println("Failed to save profile: " + e.getMessage());
        }
    }
}