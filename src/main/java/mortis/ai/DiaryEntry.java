package mortis.ai;

public record DiaryEntry(long id, String content, String createdAt, String expiresAt,
                         String lastMentionedAt, int mentionCount) {
}
