package shop.mooho.myweb;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import shop.mooho.myweb.contracts.storage.ObjectStore;
import shop.mooho.myweb.demo.DemoSeeder;
import shop.mooho.myweb.identity.Members;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest @ActiveProfiles("test")
class DemoSeederTests {
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder passwords;
    @Autowired PlatformTransactionManager manager;
    @Autowired Members members;
    @Autowired ApplicationContext context;
    @MockitoBean ObjectStore storage;
    @MockitoBean JavaMailSender mail;
    DemoSeeder seeder;
    @BeforeEach void setup() {
        for(String table:List.of("attachments","posts","jobs","users")) db.update("DELETE FROM "+table);
        db.update("UPDATE demo_seed_runs SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO='SYSTEM'," +
                "LST_MODULE_NM='test.reset',completed=FALSE");
        when(storage.ready()).thenReturn(true);
        seeder=new DemoSeeder(db,storage,passwords,manager,"DemoPass123!");
    }
    @Test void createsUsableAccountsAndBundledPhotos() {
        seeder.run(null);
        for (String username:List.of("demo","demo_writer","demo_reader"))
            assertThat(members.login(new Members.Login(username,"DemoPass123!")).username()).isEqualTo(username);
        assertThat(db.queryForObject("""
            SELECT COUNT(*) FROM users WHERE FSR_USER_NO='SYSTEM' AND FSR_MODULE_NM='demo.seed'
            AND LST_USER_NO=id AND LST_MODULE_NM='identity.login' AND LST_DTM>=FSR_DTM
            """, Integer.class)).isEqualTo(3);
        assertThat(db.queryForObject("""
            SELECT COUNT(*) FROM posts WHERE FSR_USER_NO='SYSTEM' AND FSR_MODULE_NM='demo.seed'
            AND LST_USER_NO='SYSTEM' AND LST_MODULE_NM='demo.seed'
            """, Integer.class)).isEqualTo(6);
        assertThat(count("users")).isEqualTo(3);
        assertThat(count("posts")).isEqualTo(6);
        assertThat(count("attachments")).isEqualTo(6);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM attachments WHERE state='ATTACHED' AND size_bytes>100000",Integer.class)).isEqualTo(6);
        verify(storage,times(6)).put(startsWith("demo/community-v1/"),argThat(b -> b.length>100000 && b[0]==(byte)137 && b[1]==80),eq("image/png"));
    }
    @Test void restartPreservesEditsDeletionsAndChangedPasswords() {
        seeder.run(null);
        String post=db.queryForObject("SELECT id FROM posts ORDER BY id LIMIT 1",String.class);
        db.update("DELETE FROM attachments WHERE post_id=?",post);
        db.update("DELETE FROM posts WHERE id=?",post);
        db.update("UPDATE posts SET content='user edited'");
        db.update("UPDATE users SET password_hash=? WHERE username='demo'",passwords.encode("Changed123!"));
        clearInvocations(storage);
        new DemoSeeder(db,storage,passwords,manager,"Different123!").run(null);
        assertThat(count("posts")).isEqualTo(5);
        assertThat(count("attachments")).isEqualTo(5);
        assertThat(db.queryForList("SELECT DISTINCT content FROM posts",String.class)).containsExactly("user edited");
        assertThat(members.login(new Members.Login("demo","Changed123!")).username()).isEqualTo("demo");
        verifyNoInteractions(storage);
    }
    @Test void storageFailureRollsBackAndRetryCompletesWithoutDuplicates() {
        doNothing().doThrow(new IllegalStateException("storage down")).when(storage).put(anyString(),any(),anyString());
        assertThatThrownBy(()->seeder.run(null)).isInstanceOf(IllegalStateException.class);
        assertThat(count("users")).isZero();
        assertThat(count("posts")).isZero();
        assertThat(count("attachments")).isZero();
        assertThat(db.queryForObject("SELECT completed FROM demo_seed_runs",Boolean.class)).isFalse();
        doNothing().when(storage).put(anyString(),any(),anyString());
        seeder.run(null);
        assertThat(count("posts")).isEqualTo(6);
        assertThat(count("attachments")).isEqualTo(6);
    }
    @Test void existingUsernameIsNeverTakenOver() {
        members.signup(new Members.Signup("demo","Existing123!","Existing","existing@example.test",""));
        assertThatThrownBy(()->seeder.run(null)).isInstanceOf(IllegalStateException.class).hasMessageContaining("already exists");
        assertThat(count("users")).isEqualTo(1);
        assertThat(count("posts")).isZero();
        assertThat(members.login(new Members.Login("demo","Existing123!")).displayName()).isEqualTo("Existing");
        verify(storage,never()).put(anyString(),any(),anyString());
    }
    @Test void automaticSeedingIsDisabledOutsideExplicitDemoMode() {
        assertThat(context.getBeansOfType(DemoSeeder.class)).isEmpty();
        assertThat(count("users")).isZero();
    }
    private int count(String table) { return db.queryForObject("SELECT COUNT(*) FROM "+table,Integer.class); }
}
