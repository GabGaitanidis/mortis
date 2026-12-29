package mortis.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import mortis.utils.AppPaths;

public final class DiaryStore {
    private static final Pattern TOKEN_SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final int MAX_ENTRY_LENGTH = 1000;
    private final Path path;

    public DiaryStore() throws IOException, SQLException {
        this(AppPaths.diaryFile());
    }

    public DiaryStore(Path path) throws IOException, SQLException {
        this.path = path.toAbsolutePath().normalize();
        Path parent = this.path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS diary_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        content TEXT NOT NULL COLLATE NOCASE UNIQUE,
                        created_at TEXT NOT NULL,
                        expires_at TEXT,
                        last_mentioned_at TEXT NOT NULL DEFAULT '',
                        mention_count INTEGER NOT NULL DEFAULT 1
                    )
                    """);
            ensureColumn(connection, statement, "last_mentioned_at",
                    "ALTER TABLE diary_entries ADD COLUMN last_mentioned_at TEXT NOT NULL DEFAULT ''");
            ensureColumn(connection, statement, "mention_count",
                    "ALTER TABLE diary_entries ADD COLUMN mention_count INTEGER NOT NULL DEFAULT 1");
            statement.executeUpdate("""
                    UPDATE diary_entries SET last_mentioned_at = created_at
                    WHERE last_mentioned_at = ''
                    """);
            statement.execute("""
                    DELETE FROM diary_entries
                    WHERE expires_at IS NOT NULL AND julianday(expires_at) <= julianday('now', 'localtime')
                    """);
        }
    }

    public boolean add(String content, Integer expiresAfterDays) throws SQLException {
        String fact = content == null ? "" : content.strip();
        if (fact.isBlank()) {
            throw new IllegalArgumentException("A diary entry cannot be blank.");
        }
        if (fact.length() > MAX_ENTRY_LENGTH) {
            throw new IllegalArgumentException("Diary entries must be at most " + MAX_ENTRY_LENGTH + " characters.");
        }
        if (expiresAfterDays != null && (expiresAfterDays < 1 || expiresAfterDays > 3650)) {
            throw new IllegalArgumentException("Diary expiry must be between 1 and 3650 days.");
        }

        String expiresAt = expiresAfterDays == null
                ? null
                : LocalDateTime.now().plusDays(expiresAfterDays).toString();
        String mentionedAt = LocalDateTime.now().toString();
        try (Connection connection = open();
             PreparedStatement insert = connection.prepareStatement("""
                     INSERT OR IGNORE INTO diary_entries(
                         content, created_at, expires_at, last_mentioned_at, mention_count)
                     VALUES (?, ?, ?, ?, 1)
                     """)) {
            insert.setString(1, fact);
            insert.setString(2, mentionedAt);
            insert.setString(3, expiresAt);
            insert.setString(4, mentionedAt);
            boolean added = insert.executeUpdate() > 0;
            if (!added) {
                try (PreparedStatement update = connection.prepareStatement("""
                        UPDATE diary_entries
                        SET mention_count = mention_count + 1,
                            last_mentioned_at = ?,
                            expires_at = COALESCE(?, expires_at)
                        WHERE content = ? COLLATE NOCASE
                        """)) {
                    update.setString(1, mentionedAt);
                    update.setString(2, expiresAt);
                    update.setString(3, fact);
                    update.executeUpdate();
                }
            }
            return added;
        }
    }

    public List<DiaryEntry> searchRelevant(String query, int limit) throws SQLException {
        if (limit <= 0 || query == null || query.isBlank()) {
            return List.of();
        }

        List<DiaryEntry> matches = new ArrayList<>();
        try (Connection connection = open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT id, content, created_at, expires_at, last_mentioned_at, mention_count
                     FROM diary_entries
                     WHERE expires_at IS NULL OR julianday(expires_at) > julianday('now', 'localtime')
                     """)) {
            while (rows.next()) {
                DiaryEntry entry = new DiaryEntry(
                        rows.getLong("id"),
                        rows.getString("content"),
                        rows.getString("created_at"),
                        rows.getString("expires_at"),
                        rows.getString("last_mentioned_at"),
                        rows.getInt("mention_count"));
                if (keywordOverlap(query, entry.content()) > 0) {
                    matches.add(entry);
                }
            }
        }
        matches.sort(Comparator
                .comparingDouble((DiaryEntry entry) -> keywordOverlap(query, entry.content()))
                .reversed()
                .thenComparing(DiaryEntry::lastMentionedAt, Comparator.reverseOrder()));
        return List.copyOf(matches.subList(0, Math.min(limit, matches.size())));
    }

    public List<DiaryEntry> recent(int limit) throws SQLException {
        if (limit <= 0) {
            return List.of();
        }
        List<DiaryEntry> entries = new ArrayList<>();
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT id, content, created_at, expires_at, last_mentioned_at, mention_count
                     FROM diary_entries
                     WHERE expires_at IS NULL OR julianday(expires_at) > julianday('now', 'localtime')
                     ORDER BY last_mentioned_at DESC
                     LIMIT ?
                     """)) {
            statement.setInt(1, limit);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    entries.add(new DiaryEntry(rows.getLong("id"), rows.getString("content"),
                            rows.getString("created_at"), rows.getString("expires_at"),
                            rows.getString("last_mentioned_at"), rows.getInt("mention_count")));
                }
            }
        }
        return List.copyOf(entries);
    }

    public boolean forgetMostRelevant(String query) throws SQLException {
        List<DiaryEntry> matches = searchRelevant(query, 1);
        if (matches.isEmpty()) {
            return false;
        }
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM diary_entries WHERE id = ?")) {
            statement.setLong(1, matches.get(0).id());
            return statement.executeUpdate() > 0;
        }
    }

    public int removeExpired() throws SQLException {
        try (Connection connection = open();
             Statement statement = connection.createStatement()) {
            return statement.executeUpdate("""
                    DELETE FROM diary_entries
                    WHERE expires_at IS NOT NULL AND julianday(expires_at) <= julianday('now', 'localtime')
                    """);
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + path);
    }

    private void ensureColumn(Connection connection, Statement statement, String column,
                              String alterStatement) throws SQLException {
        try (Statement columns = connection.createStatement();
             ResultSet rows = columns.executeQuery("PRAGMA table_info(diary_entries)")) {
            while (rows.next()) {
                if (column.equals(rows.getString("name"))) {
                    return;
                }
            }
        }
        statement.execute(alterStatement);
    }

    private static double keywordOverlap(String query, String content) {
        Set<String> queryWords = words(query);
        Set<String> contentWords = words(content);
        if (queryWords.isEmpty() || contentWords.isEmpty()) {
            return 0;
        }
        Set<String> common = new HashSet<>(queryWords);
        common.retainAll(contentWords);
        return (double) common.size() / queryWords.size();
    }

    private static Set<String> words(String text) {
        Set<String> words = new HashSet<>();
        for (String word : TOKEN_SEPARATOR.split(text.toLowerCase(Locale.ROOT))) {
            if (word.length() > 2) {
                words.add(word);
            }
        }
        return words;
    }
}
