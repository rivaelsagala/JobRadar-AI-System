package com.agentai.lokerradar.notify;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class JdbcNotificationStore implements NotificationStore {

    private final JdbcTemplate jdbc;

    JdbcNotificationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean claim(long jobId, String chatId, int score) {
        int inserted = jdbc.update("""
                insert into notification (job_id, chat_id, score)
                values (?, ?, ?)
                on conflict (job_id, chat_id) do nothing
                """, jobId, chatId, score);
        return inserted == 1;
    }

    @Override
    public void release(long jobId, String chatId) {
        jdbc.update("delete from notification where job_id = ? and chat_id = ?", jobId, chatId);
    }
}
