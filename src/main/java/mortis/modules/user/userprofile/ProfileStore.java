package mortis.modules.user.userprofile;

import com.fasterxml.jackson.databind.ObjectMapper;

import mortis.utils.AppPaths;

import com.fasterxml.jackson.databind.DeserializationFeature;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;

public class ProfileStore {
    private static final int MAX_FIELDS = 20;
    private static final int MAX_VALUES_PER_FIELD = 8;
    private static final int MAX_TEXT_LENGTH = 300;
    private static final int MAX_FIELD_LENGTH = 64;
    private static final ObjectMapper MAPPER = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final Path path;
    private final Path interviewPath;
    private static final List<InterviewQuestion> INTERVIEW = List.of(
        new InterviewQuestion("name", "set", "What should I call you? You can say \"skip\"."),
        new InterviewQuestion("projects", "add", "What are you working on these days? You can say \"skip\"."),
        new InterviewQuestion("goals", "add", "What goals matter to you right now? You can say \"skip\"."),
        new InterviewQuestion("routines", "add", "Any routines or recurring commitments I should keep in mind? You can say \"skip\"."),
        new InterviewQuestion("important_people", "add", "Are there people or relationships you'd like me to remember? You can say \"skip\"."),
        new InterviewQuestion("preferences", "add", "How do you like me to communicate, and what should I avoid? You can say \"skip\".")
    );

    public ProfileStore() {
        this(AppPaths.profileFile());
    }

    public ProfileStore(Path path) {
        this.path = path.toAbsolutePath().normalize();
        this.interviewPath = this.path.resolveSibling(this.path.getFileName() + ".interview");
    }

    public UserProfile load() throws IOException {
        try {
            File file = path.toFile();
            if (!file.exists()) {
                return new UserProfile();
            }
            return MAPPER.readValue(file, UserProfile.class);
        } catch (IOException e) {
            throw new IOException("Failed to load Mortis profile at " + path + ".", e);
        }
    }

    public void apply(UserProfile profile, ProfileUpdate update) throws IOException {
        if (!update.changed) return;

        for (ProfileUpdate.Op op : update.updates) {
            if (op.field == null || op.field.isBlank() || op.field.length() > MAX_FIELD_LENGTH
                    || op.value == null || op.value.isBlank() || op.value.length() > MAX_TEXT_LENGTH) {
                throw new IllegalArgumentException("Profile facts need a short, non-empty field and value.");
            }
            if (profile.getField(op.field) == null && profile.getFields().size() >= MAX_FIELDS) {
                throw new IllegalArgumentException("The profile has reached its field limit.");
            }
            List<String> values = profile.getOrCreateField(op.field);

            switch (op.operation) {
                case "add" -> {
                    boolean alreadyPresent = values.stream().anyMatch(value ->
                            value.equalsIgnoreCase(op.value));
                    if (!alreadyPresent && values.size() >= MAX_VALUES_PER_FIELD) {
                        throw new IllegalArgumentException("That profile field has reached its value limit.");
                    }
                    if (!alreadyPresent) values.add(op.value);
                }
                case "remove" -> values.removeIf(value -> value.equalsIgnoreCase(op.value));
                case "set" -> { values.clear(); values.add(op.value); }
                default -> throw new IllegalArgumentException("Unknown profile operation: " + op.operation);
            }
        }
        save(profile);
    }

    public String startInterview() throws IOException {
        Path parent = interviewPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(interviewPath, "0");
        return INTERVIEW.get(0).question();
    }

    public boolean interviewIsActive() {
        return Files.isRegularFile(interviewPath);
    }

    public String answerInterview(String answer) throws IOException {
        int index;
        try {
            index = Integer.parseInt(Files.readString(interviewPath).trim());
        } catch (NumberFormatException e) {
            throw new IOException("The saved profile interview state is invalid.", e);
        }
        if (index < 0 || index >= INTERVIEW.size()) {
            throw new IOException("The saved profile interview state is out of range.");
        }

        String value = answer == null ? "" : answer.strip();
        if (!value.isBlank() && !value.equalsIgnoreCase("skip") && !value.equalsIgnoreCase("pass")) {
            InterviewQuestion question = INTERVIEW.get(index);
            UserProfile profile = load();
            ProfileUpdate update = new ProfileUpdate();
            update.changed = true;
            ProfileUpdate.Op op = new ProfileUpdate.Op();
            op.field = question.field();
            op.operation = question.operation();
            op.value = value;
            update.updates = List.of(op);
            apply(profile, update);
        }

        int next = index + 1;
        if (next == INTERVIEW.size()) {
            Files.deleteIfExists(interviewPath);
            return "That's the interview. Your profile is saved; you can review or correct it any time.";
        }
        Files.writeString(interviewPath, Integer.toString(next));
        return INTERVIEW.get(next).question();
    }

    public void cancelInterview() throws IOException {
        Files.deleteIfExists(interviewPath);
    }

    private void save(UserProfile profile) throws IOException {
        try {
            File file = path.toFile();
            File parentDir = file.getParentFile();
            if (parentDir != null) {
                java.nio.file.Files.createDirectories(parentDir.toPath());
            }
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(file, profile);
        } catch (IOException e) {
            throw new IOException("Failed to save Mortis profile at " + path + ".", e);
        }
    }

    private record InterviewQuestion(String field, String operation, String question) {
    }
}