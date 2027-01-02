package shop.mooho.myweb;

import tools.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import shop.mooho.myweb.contracts.storage.ObjectStore;
import shop.mooho.myweb.attachment.Attachments;
import shop.mooho.myweb.notification.JobWorker;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class FlowTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @Autowired JobWorker worker;
    @Autowired Attachments attachments;
    @MockitoBean ObjectStore storage;
    @MockitoBean JavaMailSender mail;
    @BeforeEach void setup() {
        db.update("DELETE FROM attachments");db.update("DELETE FROM posts");
        db.update("DELETE FROM jobs");db.update("DELETE FROM users");
        for(String id:List.of("alice","bob")) db.update(
            "INSERT INTO users(id,username,password_hash,display_name,email,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,'SYSTEM','SYSTEM','test.fixture','test.fixture')",
            id,id,passwords.encode("Password1!"),id,id+"@example.com",Timestamp.from(Instant.now()));
        when(storage.ready()).thenReturn(true);
    }
    @Test void signupIsAtomicWithMailJobAndUniqueUsername() throws Exception {
        String body=json.writeValueAsString(Map.of("username","newuser","password","Password1!",
            "displayName","새 회원","email","new@example.com"));
        mvc.perform(post("/api/v1/auth/signup").with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.password_hash").doesNotExist());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM jobs WHERE kind='WELCOME'",Integer.class)).isEqualTo(1);
        mvc.perform(post("/api/v1/auth/signup").with(csrf()).contentType("application/json").content(body))
            .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM jobs",Integer.class)).isEqualTo(1);
    }
    @Test void realSessionLoginLogoutAndInactiveAccount() throws Exception {
        var login=mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType("application/json")
            .content("{\"username\":\"alice\",\"password\":\"Password1!\"}"))
            .andExpect(status().isOk()).andReturn();
        var session=(MockHttpSession)login.getRequest().getSession(false);
        mvc.perform(get("/api/v1/me").session(session)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        db.update("UPDATE users SET active=FALSE WHERE id='alice'");
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType("application/json")
            .content("{\"username\":\"alice\",\"password\":\"Password1!\"}"))
            .andExpect(status().isUnauthorized());
    }
    @Test void rejectsDisguisedFilesAndCleansInterruptedUpload() throws Exception {
        mvc.perform(multipart("/api/v1/uploads")
            .file(new MockMultipartFile("file","fake.png","image/png","<script>x</script>".getBytes()))
            .with(user("alice")).with(csrf())).andExpect(status().isUnsupportedMediaType());
        db.update("INSERT INTO attachments(id,uploader_id,object_key,original_name,content_type,size_bytes,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,'SYSTEM','SYSTEM','test.fixture','test.fixture')",
            "old","alice","uploads/old","old.png","image/png",10,Timestamp.from(Instant.now().minusSeconds(90000)));
        attachments.cleanPending();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM attachments",Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM jobs",Integer.class)).isEqualTo(1);
    }
    @Test void mailFailureRetainsJobForRetry() {
        db.update("INSERT INTO jobs(id,kind,payload,next_attempt_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES('job','WELCOME','alice@example.com',?,'SYSTEM','SYSTEM','test.fixture','test.fixture')",
            Timestamp.from(Instant.now()));
        doThrow(new org.springframework.mail.MailSendException("offline")).when(mail).send(any(org.springframework.mail.SimpleMailMessage.class));
        worker.run();
        assertThat(db.queryForObject("SELECT attempts FROM jobs WHERE id='job'",Integer.class)).isEqualTo(1);
    }
    @Test void invalidSignupDoesNotCreateUserOrJob() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").with(csrf()).contentType("application/json")
            .content("{\"username\":\"newname\",\"password\":\"weak\",\"displayName\":\"name\",\"email\":\"a@example.com\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
        assertThat(db.queryForObject("SELECT COUNT(*) FROM users",Integer.class)).isEqualTo(2);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM jobs",Integer.class)).isZero();
    }
    @Test void permanentlyFailedJobIsNotRetriedAutomatically() {
        db.update("INSERT INTO jobs(id,kind,payload,next_attempt_at,attempts," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES('dead','WELCOME','test@example.com',?,10,'SYSTEM','SYSTEM','test.fixture','test.fixture')",
            Timestamp.from(Instant.now().minusSeconds(30)));
        worker.run();
        verifyNoInteractions(mail);
        assertThat(db.queryForObject("SELECT attempts FROM jobs WHERE id='dead'",Integer.class)).isEqualTo(10);
    }
}
