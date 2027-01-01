package shop.mooho.myweb.notification;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class Jobs implements shop.mooho.myweb.contracts.notification.JobQueue {
    private final JdbcTemplate db;
    public Jobs(JdbcTemplate db) { this.db = db; }
    public void enqueue(String kind, String payload) {
        db.update("INSERT INTO jobs(id,kind,payload,next_attempt_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,'SYSTEM','SYSTEM','notifications.enqueue','notifications.enqueue')",
            UUID.randomUUID().toString(), kind, payload, Timestamp.from(Instant.now()));
    }
}
