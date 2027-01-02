package com.bit.boardapp.shared.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

@Component
@Profile("!test")
public class InitialData implements ApplicationRunner {
    private final JdbcTemplate db;
    private final TransactionTemplate transaction;
    private final PasswordEncoder encoder;
    private final String password;

    public InitialData(JdbcTemplate db, PlatformTransactionManager manager, PasswordEncoder encoder,
                       @Value("${SEED_USER_PASSWORD:}") String password) {
        this.db = db;
        this.transaction = new TransactionTemplate(manager);
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        // MySQL DDL implicitly commits, so create the tracking table before starting the transaction.
        db.execute("CREATE TABLE IF NOT EXISTS app_seed_runs (id INT PRIMARY KEY, completed BOOLEAN NOT NULL)");
        transaction.executeWithoutResult(status -> {
            // Concurrent starts serialize on this row until the seed transaction commits.
            db.update("INSERT INTO app_seed_runs (id, completed) VALUES (1, FALSE) ON DUPLICATE KEY UPDATE id = 1");
            if (Boolean.TRUE.equals(db.queryForObject(
                    "SELECT completed FROM app_seed_runs WHERE id = 1 FOR UPDATE", Boolean.class))) {
                return;
            }
            if (db.queryForObject("SELECT COUNT(*) FROM t_user WHERE user_id = 'admin'", Long.class) == 0) {
                db.update("""
                        INSERT INTO t_user (is_active, last_login_date, role, user_email, user_id, user_name,
                            user_pw, user_tel, created_at, created_by, modified_at, modified_by)
                        VALUES (?, NOW(), 'ROLE_USER', 'TEST@TEST.COM', 'admin', 'Jane', ?,
                            '010-1234-5678', NOW(), 'admin', NOW(), 'admin')
                        """, !password.isBlank(), encoder.encode(password.isBlank() ? UUID.randomUUID().toString() : password));
            }
            if (db.queryForObject("SELECT COUNT(*) FROM t_board", Long.class) == 0) {
                new ResourceDatabasePopulator(new ClassPathResource("initial-boards.sql"))
                        .execute(db.getDataSource());
            }
            db.update("UPDATE app_seed_runs SET completed = TRUE WHERE id = 1");
        });
    }
}
