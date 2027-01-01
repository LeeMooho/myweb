package shop.mooho.myweb.identity;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import shop.mooho.myweb.common.ApiException;
import shop.mooho.myweb.common.Input;
import shop.mooho.myweb.contracts.notification.JobQueue;
import static shop.mooho.myweb.common.ApiException.require;

@Service
public class Members {
    public record User(String id, String username, String displayName, String email, String phone) {}
    public record Signup(String username, String password, String displayName, String email, String phone) {}
    public record Login(String username, String password) {}
    private record Credential(String id, String hash, boolean active) {}
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final JobQueue jobs;
    private final String dummyHash;
    public Members(JdbcTemplate db, PasswordEncoder encoder, JobQueue jobs) {
        this.db = db; this.encoder = encoder; this.jobs = jobs;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }
    public User get(String id) {
        return db.query("SELECT * FROM users WHERE id=? AND active=TRUE",
            (rs, n) -> new User(rs.getString("id"), rs.getString("username"), rs.getString("display_name"),
                rs.getString("email"), rs.getString("phone")), id).stream()
            .findFirst().orElseThrow(() -> new ApiException(401, "AUTH_REQUIRED"));
    }
    public User current(Authentication auth) {
        require(auth != null && auth.isAuthenticated(), 401, "AUTH_REQUIRED");
        return get(auth.getName());
    }
    public boolean available(String username) {
        return db.queryForObject("SELECT COUNT(*) FROM users WHERE username=?", Long.class, Input.username(username)) == 0;
    }
    @Transactional
    public User signup(Signup input) {
        String username = Input.username(input.username());
        String password = Input.password(input.password());
        String name = Input.text(input.displayName(), 1, 80);
        String email = Input.email(input.email());
        String phone = Input.text(input.phone() == null ? "" : input.phone(), 0, 30);
        String id = UUID.randomUUID().toString();
        db.update("INSERT INTO users(id,username,password_hash,display_name,email,phone,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,?,?,'identity.signup','identity.signup')",
            id, username, encoder.encode(password), name, email, phone, Timestamp.from(Instant.now()), id, id);
        jobs.enqueue("WELCOME", email);
        return get(id);
    }
    @Transactional
    public User login(Login input) {
        String username = input.username() == null ? "" : input.username().strip().toLowerCase(java.util.Locale.ROOT);
        String password = input.password() == null ? "" : input.password();
        require(password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72, 401, "LOGIN_FAILED");
        List<Credential> found = db.query("SELECT id,password_hash,active FROM users WHERE username=?",
            (rs,n) -> new Credential(rs.getString(1),rs.getString(2),rs.getBoolean(3)), username);
        Credential credential = found.isEmpty() ? new Credential("", dummyHash, false) : found.getFirst();
        boolean matches = encoder.matches(password, credential.hash());
        require(matches && credential.active(), 401, "LOGIN_FAILED");
        db.update("UPDATE users SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO=id," +
                "LST_MODULE_NM='identity.login',last_login_at=? WHERE id=?", Timestamp.from(Instant.now()), credential.id());
        return get(credential.id());
    }
}
