package shop.mooho.myweb.notification;

import java.sql.Timestamp;
import java.time.Instant;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import shop.mooho.myweb.contracts.storage.ObjectStore;

@Component
public class JobWorker {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final ObjectStore storage;
    private final JavaMailSender mail;
    private final String from;
    public JobWorker(JdbcTemplate db, TransactionTemplate tx, ObjectStore storage, JavaMailSender mail,
                     @Value("${app.mail-from}") String from) {
        this.db=db; this.tx=tx; this.storage=storage; this.mail=mail; this.from=from;
    }
    @Scheduled(fixedDelayString="${app.jobs-delay:5000}", initialDelayString="${app.jobs-delay:5000}")
    public void run() {
        var ids = db.queryForList("SELECT id FROM jobs WHERE attempts < 10 AND next_attempt_at <= ? ORDER BY next_attempt_at LIMIT 10",
            String.class, Timestamp.from(Instant.now()));
        for (String id : ids) {
            tx.executeWithoutResult(status -> {
                var rows = db.queryForList("SELECT * FROM jobs WHERE id=? FOR UPDATE", id);
                if (rows.isEmpty()) return;
                var job=rows.getFirst();
                int attempts=((Number)job.get("attempts")).intValue();
                if (attempts >= 10 || ((Timestamp)job.get("next_attempt_at")).toInstant().isAfter(Instant.now())) return;
                try {
                    String payload=(String)job.get("payload");
                    if (job.get("kind").equals("DELETE_OBJECT")) storage.delete(payload);
                    else if (job.get("kind").equals("WELCOME")) {
                        var message = new SimpleMailMessage();
                        message.setFrom(from); message.setTo(payload);
                        message.setSubject("Welcome to Mooho");
                        message.setText("회원가입을 환영합니다. Welcome to Mooho. ご登録ありがとうございます。");
                        mail.send(message);
                    } else throw new IllegalStateException("Unknown job type");
                    db.update("DELETE FROM jobs WHERE id=?", id);
                } catch (Exception ex) {
                    db.update("UPDATE jobs SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO='SYSTEM'," +
                "LST_MODULE_NM='notifications.retry',attempts=?,next_attempt_at=?,last_error=? WHERE id=?",
                        attempts+1, Timestamp.from(Instant.now().plusSeconds(Math.min(300, 5L << attempts))),
                        ex.getClass().getSimpleName(), id);
                    LoggerFactory.getLogger(getClass()).warn("Job {} failed, attempt {}", id, attempts+1);
                }
            });
        }
    }
}
