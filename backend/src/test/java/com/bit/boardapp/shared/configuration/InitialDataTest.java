package com.bit.boardapp.shared.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class InitialDataTest {
    private final DriverManagerDataSource source = new DriverManagerDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
    private final JdbcTemplate db = new JdbcTemplate(source);
    private final InitialData seed = new InitialData(db, new DataSourceTransactionManager(source),
            new BCryptPasswordEncoder(4), "");

    InitialDataTest() {
        db.execute("""
                CREATE TABLE t_user (is_active BOOLEAN, last_login_date TIMESTAMP, role VARCHAR,
                user_email VARCHAR, user_id VARCHAR UNIQUE, user_name VARCHAR, user_pw VARCHAR,
                user_tel VARCHAR, created_at TIMESTAMP, created_by VARCHAR, modified_at TIMESTAMP, modified_by VARCHAR)
                """);
    }

    private void createBoards() {
        db.execute("""
                CREATE TABLE t_board (board_cnt INT, board_content TEXT, board_regdate TIMESTAMP,
                board_title VARCHAR, board_writer VARCHAR, created_at TIMESTAMP, created_by VARCHAR,
                modified_at TIMESTAMP, modified_by VARCHAR)
                """);
    }

    @Test
    void rollsBackOnFailureThenSeedsOnlyOnce() {
        assertThatThrownBy(() -> seed.run(null)).isInstanceOf(RuntimeException.class);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM t_user", Integer.class)).isZero();
        createBoards();
        seed.run(null);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM t_board", Integer.class)).isEqualTo(150);
        assertThat(db.queryForObject("SELECT is_active FROM t_user", Boolean.class)).isFalse();
        db.update("DELETE FROM t_board");
        db.update("DELETE FROM t_user");
        seed.run(null);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM t_board", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM t_user", Integer.class)).isZero();
    }

    @Test
    void preservesExistingData() {
        createBoards();
        db.update("INSERT INTO t_user(user_id, user_name) VALUES ('admin', 'existing')");
        db.update("INSERT INTO t_board(board_title) VALUES ('existing')");
        seed.run(null);
        assertThat(db.queryForObject("SELECT user_name FROM t_user", String.class)).isEqualTo("existing");
        assertThat(db.queryForObject("SELECT board_title FROM t_board", String.class)).isEqualTo("existing");
    }
}
