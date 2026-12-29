package mortis.ai;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.model.Event;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import mortis.modules.calendar.CalendarHandler;
import mortis.modules.user.userprofile.ProfileStore;
import mortis.modules.user.userprofile.ProfileUpdate;
import mortis.modules.user.userprofile.UserProfile;
import mortis.speech.SpeechOutput;
import mortis.utils.Env;

public final class AssistantBackgroundServices implements AutoCloseable {
    private static final LocalTime REFLECTION_TIME = LocalTime.of(3, 0);
    private static final int REMINDER_LOOKAHEAD_MINUTES = 15;
    private static final int MAX_DAILY_REMINDERS = 3;

    private final ScheduledExecutorService reflectionExecutor = newDaemonExecutor("mortis-reflection");
    private final ScheduledExecutorService initiativeExecutor = newDaemonExecutor("mortis-initiative");
    private final GroqClient client;
    private final DiaryStore diaryStore;
    private final ProfileStore profileStore;
    private final SpeechOutput speechOutput;
    private final Set<String> notifiedEvents = new HashSet<>();
    private volatile CalendarHandler calendarHandler;

    public AssistantBackgroundServices(GroqClient client, DiaryStore diaryStore,
                                       ProfileStore profileStore, SpeechOutput speechOutput) {
        this.client = client;
        this.diaryStore = diaryStore;
        this.profileStore = profileStore;
        this.speechOutput = speechOutput;
    }

    public void start() {
        if (Boolean.parseBoolean(Env.get("MORTIS_NIGHTLY_REFLECTION_ENABLED", "false"))) {
            scheduleReflection();
        } else {
            reflectionExecutor.shutdown();
        }
        if (Boolean.parseBoolean(Env.get("MORTIS_INITIATIVE_ENABLED", "false"))) {
            initiativeExecutor.scheduleAtFixedRate(this::checkUpcomingEventsSafely,
                    1, 5, TimeUnit.MINUTES);
        } else {
            initiativeExecutor.shutdown();
        }
    }

    private void scheduleReflection() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRun = now.toLocalDate().atTime(REFLECTION_TIME);
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1);
        }
        long delay = Duration.between(now, nextRun).toMillis();
        reflectionExecutor.schedule(() -> {
            reflectSafely();
            if (!reflectionExecutor.isShutdown()) {
                scheduleReflection();
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private void reflectSafely() {
        try {
            int expired = diaryStore.removeExpired();
            List<DiaryEntry> entries = diaryStore.recent(30);
            if (entries.isEmpty()) {
                System.out.println("Nightly reflection: no diary entries to review.");
                return;
            }

            String diary = entries.stream()
                    .map(entry -> "- id=%d, %s; first noted %s; mentioned %d times, last on %s".formatted(
                            entry.id(), entry.content(), entry.createdAt(),
                            entry.mentionCount(), entry.lastMentionedAt()))
                    .reduce("", (left, right) -> left + right + "\n");
            UserProfile profile = profileStore.load();
            String prompt = """
                    Review these dated diary entries and the current profile.
                    Return JSON only, shaped as:
                    {"updates":[{"key":"profile_field","value":"concise fact"}]}
                    Add at most three profile facts, and only when the diary
                    supports a durable or recurring pattern across multiple
                    entries or repeated mentions. Do not infer sensitive traits, remove facts, or
                    copy temporary one-off events into the profile. Return an
                    empty updates array when nothing qualifies.

                    Current profile:
                    %s

                    Diary:
                    %s
                    """.formatted(profile.toPromptString(), diary);
            String response = client.ask(
                    "You maintain a small, conservative user profile. Follow the JSON contract exactly.",
                    prompt);
            applyReflection(response, profile);
            System.out.println("Nightly reflection complete; expired diary entries removed: " + expired);
        } catch (Exception e) {
            System.err.println("Nightly reflection failed: " + e.getMessage());
        }
    }

    private void applyReflection(String response, UserProfile profile) throws Exception {
        JsonElement parsed = JsonParser.parseString(response);
        if (!parsed.isJsonObject() || !parsed.getAsJsonObject().has("updates")
                || !parsed.getAsJsonObject().get("updates").isJsonArray()) {
            throw new IllegalArgumentException("Nightly reflection returned invalid JSON.");
        }
        JsonArray updates = parsed.getAsJsonObject().getAsJsonArray("updates");
        if (updates.size() > 3) {
            throw new IllegalArgumentException("Nightly reflection returned too many profile updates.");
        }
        ProfileUpdate update = new ProfileUpdate();
        update.changed = true;
        update.updates = new java.util.ArrayList<>();
        for (JsonElement element : updates) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("Nightly reflection returned an invalid profile update.");
            }
            JsonObject item = element.getAsJsonObject();
            if (!item.has("key") || !item.has("value")
                    || !item.get("key").isJsonPrimitive() || !item.get("value").isJsonPrimitive()) {
                throw new IllegalArgumentException("Nightly reflection returned an incomplete profile update.");
            }
            String key = item.get("key").getAsString().strip();
            String value = item.get("value").getAsString().strip();
            if (key.isBlank() || value.isBlank() || key.length() > 64 || value.length() > 300) {
                throw new IllegalArgumentException("Nightly reflection returned an out-of-range profile update.");
            }
            ProfileUpdate.Op op = new ProfileUpdate.Op();
            op.field = key;
            op.operation = "add";
            op.value = value;
            update.updates.add(op);
        }
        if (!update.updates.isEmpty()) {
            profileStore.apply(profile, update);
        }
    }

    private void checkUpcomingEventsSafely() {
        if (calendarHandler == null) {
            try {
                calendarHandler = new CalendarHandler();
            } catch (Exception e) {
                System.err.println("Proactive calendar reminders are unavailable: " + e.getMessage());
                initiativeExecutor.shutdown();
                return;
            }
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime cutoff = now.plusMinutes(REMINDER_LOOKAHEAD_MINUTES);
            for (Event event : calendarHandler.getTodayEvents()) {
                DateTime start = event.getStart() == null ? null : event.getStart().getDateTime();
                if (start == null) {
                    continue;
                }
                LocalDateTime eventStart = LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochMilli(start.getValue()),
                        ZoneId.systemDefault());
                String eventKey = now.toLocalDate() + ":" + event.getId();
                if (eventStart.isAfter(now) && !eventStart.isAfter(cutoff)
                        && dailyReminderCount(now) < MAX_DAILY_REMINDERS
                        && notifiedEvents.add(eventKey)) {
                    speakReminder(event, eventStart);
                }
            }
        } catch (Exception e) {
            System.err.println("Proactive calendar check failed: " + e.getMessage());
        }
    }

    private long dailyReminderCount(LocalDateTime now) {
        String prefix = now.toLocalDate() + ":";
        return notifiedEvents.stream().filter(key -> key.startsWith(prefix)).count();
    }

    private void speakReminder(Event event, LocalDateTime eventStart) throws Exception {
        String summary = event.getSummary() == null ? "Calendar event" : event.getSummary();
        List<DiaryEntry> related = diaryStore.searchRelevant(summary, 1);
        String message = "Your event '" + summary + "' starts at "
                + eventStart.toLocalTime().withSecond(0).withNano(0) + ".";
        if (!related.isEmpty()) {
            message += " Related note: " + related.get(0).content();
        }
        speechOutput.speak(message);
    }

    private static ScheduledExecutorService newDaemonExecutor(String name) {
        return Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void close() {
        reflectionExecutor.shutdownNow();
        initiativeExecutor.shutdownNow();
    }
}
