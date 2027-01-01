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
    String createPost(String title) throws Exception {
        var r=mvc.perform(post("/api/v1/posts").with(user("alice")).with(csrf())
            .contentType("application/json").content(json.writeValueAsString(Map.of(
                "title",title,"content","본문 content","attachmentIds",List.of()))))
            .andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("id").asText();
    }
    @Test void authenticationAndCsrfAreRequired() throws Exception {
        mvc.perform(post("/api/v1/posts").with(csrf()).contentType("application/json").content("{}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/posts").with(user("alice")).contentType("application/json").content("{}"))
            .andExpect(status().isForbidden());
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
    @Test void ownerAndVersionProtectEdits() throws Exception {
        String id=createPost("first");
        Timestamp registered=db.queryForObject("SELECT FSR_DTM FROM posts WHERE id=?", Timestamp.class,id);
        String body="{\"title\":\"updated\",\"content\":\"body\",\"version\":0,\"attachmentIds\":[]}";
        mvc.perform(patch("/api/v1/posts/"+id).with(user("bob")).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/posts/"+id).with(user("alice")).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(1));
        mvc.perform(patch("/api/v1/posts/"+id).with(user("alice")).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/posts/"+id)).andExpect(status().isOk());
        assertThat(db.queryForObject("""
            SELECT COUNT(*) FROM posts WHERE id=? AND FSR_DTM=? AND LST_DTM>=FSR_DTM
            AND FSR_USER_NO='alice' AND FSR_MODULE_NM='board.create'
            AND LST_USER_NO='alice' AND LST_MODULE_NM='board.edit'
            """, Integer.class,id,registered)).isOne();
        mvc.perform(delete("/api/v1/posts/"+id+"?version=1").with(user("bob")).with(csrf()))
            .andExpect(status().isForbidden());
    }
    @Test void literalSearchAndPaging() throws Exception {
        createPost("100% special"); createPost("ordinary");
        mvc.perform(get("/api/v1/posts").param("q","%").param("field","title"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/posts").param("size","1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/v1/posts").param("size","101")).andExpect(status().isBadRequest());
    }
    @Test void filesRespectOwnershipAndDeletionQueuesObjectRemoval() throws Exception {
        var bytes=new byte[]{(byte)137,80,78,71,13,10,26,10,0};
        var result=mvc.perform(multipart("/api/v1/uploads")
            .file(new MockMultipartFile("file","sample.png","image/png",bytes))
            .with(user("alice")).with(csrf())).andExpect(status().isCreated()).andReturn();
        String fileId=json.readTree(result.getResponse().getContentAsString()).get("id").asText();
        String body=json.writeValueAsString(Map.of("title","photo","content","body","attachmentIds",List.of(fileId)));
        mvc.perform(post("/api/v1/posts").with(user("bob")).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM posts",Integer.class)).isZero();
        var postResult=mvc.perform(post("/api/v1/posts").with(user("alice")).with(csrf())
            .contentType("application/json").content(body)).andExpect(status().isCreated()).andReturn();
        String postId=json.readTree(postResult.getResponse().getContentAsString()).get("id").asText();
        assertThat(db.queryForObject("""
            SELECT COUNT(*) FROM attachments WHERE id=? AND FSR_USER_NO='alice'
            AND LST_USER_NO='alice' AND FSR_MODULE_NM='attachments.upload'
            AND LST_MODULE_NM='attachments.link'
            """, Integer.class,fileId)).isOne();
        when(storage.get(anyString())).thenReturn(bytes);
        mvc.perform(get("/api/v1/attachments/"+fileId+"/download")).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/posts/"+postId+"?version=0").with(user("alice")).with(csrf()))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/attachments/"+fileId+"/download")).andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM jobs WHERE kind='DELETE_OBJECT'",Integer.class)).isEqualTo(1);
        worker.run();
        verify(storage).delete(anyString());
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
    @Test void suppliedAuthorCannotImpersonateAnotherUser() throws Exception {
        var result=mvc.perform(post("/api/v1/posts").with(user("alice")).with(csrf())
            .contentType("application/json").content("{\"title\":\"safe\",\"content\":\"body\",\"authorId\":\"bob\",\"version\":99}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.author.id").value("alice"))
            .andExpect(jsonPath("$.version").value(0)).andReturn();
        String id=json.readTree(result.getResponse().getContentAsString()).get("id").asText();
        db.update("UPDATE users SET active=FALSE WHERE id='alice'");
        mvc.perform(delete("/api/v1/posts/"+id+"?version=0").with(user("alice")).with(csrf()))
            .andExpect(status().isUnauthorized());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM posts",Integer.class)).isEqualTo(1);
    }
    @Test void storageFailureLeavesTrackedUnattachedUpload() throws Exception {
        doThrow(new shop.mooho.myweb.common.ApiException(503,"STORAGE_UNAVAILABLE"))
            .when(storage).put(anyString(),any(byte[].class),anyString());
        mvc.perform(multipart("/api/v1/uploads")
            .file(new MockMultipartFile("file","sample.pdf","application/pdf","%PDF-1.7".getBytes()))
            .with(user("alice")).with(csrf())).andExpect(status().isServiceUnavailable());
        String id=db.queryForObject("SELECT id FROM attachments",String.class);
        assertThat(db.queryForObject("SELECT state FROM attachments",String.class)).isEqualTo("UPLOADING");
        mvc.perform(get("/api/v1/attachments/"+id+"/download")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/posts").with(user("alice")).with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(Map.of("title","failed","content","body","attachmentIds",List.of(id)))))
            .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM posts",Integer.class)).isZero();
    }
    @Test void alreadyAttachedFileCannotBeMovedToAnotherPost() throws Exception {
        String original=createPost("original");
        db.update("INSERT INTO attachments(id,uploader_id,post_id,object_key,original_name,content_type,size_bytes,created_at,state," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,?,?,'SYSTEM','SYSTEM','test.fixture','test.fixture')",
            "file","alice",original,"uploads/file","test.png","image/png",10,Timestamp.from(Instant.now()),"ATTACHED");
        mvc.perform(post("/api/v1/posts").with(user("alice")).with(csrf()).contentType("application/json")
            .content("{\"title\":\"other\",\"content\":\"body\",\"attachmentIds\":[\"file\"]}"))
            .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM posts",Integer.class)).isEqualTo(1);
        assertThat(db.queryForObject("SELECT post_id FROM attachments WHERE id='file'",String.class)).isEqualTo(original);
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
