package com.agentai.lokerradar.notify;

/**
 * One row per {@code (job_id, chat_id)}: claiming the row is what guarantees a
 * posting is never alerted twice, even if two runs overlap.
 */
public interface NotificationStore {

    boolean claim(long jobId, String chatId, int score);

    void release(long jobId, String chatId);
}
