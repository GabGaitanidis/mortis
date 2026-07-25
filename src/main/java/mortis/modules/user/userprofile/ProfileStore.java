package mortis.modules.user.userprofile;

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
        System.out.println(path);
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
            List<String> values = profile.getOrCreateField(op.field);

            switch (op.operation) {
                case "add" -> { if (!values.contains(op.value)) values.add(op.value); }
                case "remove" -> values.remove(op.value);
                case "set" -> { values.clear(); values.add(op.value); }
                default -> System.err.println("Unknown operation: " + op.operation);
            }
        }
        save(profile);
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