package shop.mooho.myweb.demo;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import shop.mooho.myweb.common.Input;
import shop.mooho.myweb.contracts.storage.ObjectStore;

/** Optional local demo data. A persistent, locked completion marker protects user edits. */
@Component
@ConditionalOnProperty(name="app.demo.enabled", havingValue="true")
public class DemoSeeder implements ApplicationRunner {
    private final JdbcTemplate db;
    private final ObjectStore storage;
    private final PasswordEncoder passwords;
    private final TransactionTemplate transaction;
    private final String password;
    private static final String[] USERS = {"demo", "demo_writer", "demo_reader"};
    private static final String[] NAMES = {"데모 사용자", "커피 기록가", "고양이 집사"};
    private static final String[][] STORIES = {
        {"처음 오셨나요? 사진과 함께 게시판을 둘러보세요", "이 게시판은 자동으로 준비된 데모 공간입니다.\n\ndemo 계정으로 로그인하면 이 글을 수정하거나 새 글을 작성할 수 있습니다. 첨부 사진을 누르면 원본 파일이 다운로드됩니다.\n\n샘플 사진은 공개된 CC0 사진이며, 실제 사용자 활동을 나타내지 않습니다.", "coffee.png"},
        {"커피 한 잔과 함께 시작하는 아침", "오늘의 작은 기록은 커피 한 잔입니다. 바쁜 하루에도 잠깐 쉬는 시간을 만들어 보세요.\n\n이 글은 제목·본문 검색과 사진 미리보기를 체험하기 위한 샘플입니다. 검색창에 ‘커피’를 입력해 관련 글을 찾아보세요.", "coffee.png"},
        {"고양이 사진으로 남기는 일상", "카메라를 바라보는 고양이의 표정이 재미있어 사진을 공유합니다.\n\n사진 출처: Stefan van der Walt, Chelsea / scikit-image, CC0. 샘플 데이터용 사진이며 이 계정의 실제 반려동물 사진은 아닙니다.", "chelsea.png"},
        {"사진 첨부와 다운로드를 테스트해 보세요", "게시글 아래 첨부 카드에서 사진을 확인하고 원본을 내려받을 수 있습니다.\n\n작성자는 글 수정 화면에서 다른 사진으로 교체하거나 첨부를 제거할 수 있습니다. 다른 사용자의 글은 읽을 수 있지만 수정할 수 없습니다.", "chelsea.png"},
        {"주말에 나누고 싶은 커피 이야기", "향과 온도, 잔의 모양까지 커피를 즐기는 방법은 다양합니다.\n\n여러분은 어떤 순간에 커피를 마시나요? 새 글을 작성해 나만의 기록을 남겨보세요.\n\n사진 출처: Rachel Michetti, Pikolo Espresso Bar / scikit-image, CC0.", "coffee.png"},
        {"나만의 기록을 시작하는 방법", "1. 테스트 계정으로 로그인합니다.\n2. 게시판에서 글쓰기를 선택합니다.\n3. 제목과 본문을 입력하고 사진을 첨부합니다.\n4. 저장 후 목록 검색과 상세 화면을 확인합니다.\n\n이 샘플 글을 수정하거나 삭제해도 재시작 시 원래 내용으로 덮어쓰지 않습니다.", "chelsea.png"}
    };
    public DemoSeeder(JdbcTemplate db, ObjectStore storage, PasswordEncoder passwords,
            PlatformTransactionManager manager,
            @Value("${app.demo.password:DemoPass123!}") String password) {
        this.db=db; this.storage=storage; this.passwords=passwords;
        this.transaction=new TransactionTemplate(manager); this.password=password;
    }
    @Override public void run(ApplicationArguments args) {
        transaction.executeWithoutResult(status -> {
            boolean completed=Boolean.TRUE.equals(db.queryForObject(
                "SELECT completed FROM demo_seed_runs WHERE seed_key='community-v1' FOR UPDATE", Boolean.class));
            if (completed) return;
            Input.password(password);
            // Refuse collisions: never reset an existing person's credentials or assign their account seed posts.
            for (String username:USERS) {
                if (db.queryForObject("SELECT COUNT(*) FROM users WHERE username=?", Long.class, username)!=0)
                    throw new IllegalStateException("Demo username already exists: "+username+". Set DEMO_ENABLED=false.");
            }
            if (!storage.ready()) throw new IllegalStateException("Demo seed requires available object storage; restart to retry.");
            Instant now=Instant.now();
            String hash=passwords.encode(password);
            for (int i=0;i<USERS.length;i++) db.update(
                "INSERT INTO users(id,username,password_hash,display_name,email,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,'SYSTEM','SYSTEM','demo.seed','demo.seed')",
                id("user-"+i),USERS[i],hash,NAMES[i],USERS[i]+"@example.test",Timestamp.from(now.minusSeconds(86400)));
            for (int i=0;i<STORIES.length;i++) {
                String post=id("post-"+i), user=id("user-"+(i%3)), file=id("file-"+i);
                String key="demo/community-v1/"+file, photo=STORIES[i][2];
                byte[] bytes=photo(photo);
                // Deterministic keys make a retry after DB rollback overwrite the same objects.
                storage.put(key,bytes,"image/png");
                Timestamp created=Timestamp.from(now.minusSeconds((STORIES.length-i)*3600L));
                db.update("INSERT INTO posts(id,author_id,title,content,created_at,updated_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,'SYSTEM','SYSTEM','demo.seed','demo.seed')",
                    post,user,STORIES[i][0],STORIES[i][1],created,created);
                db.update("INSERT INTO attachments(id,uploader_id,post_id,object_key,original_name,content_type,size_bytes,state,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,'ATTACHED',?,'SYSTEM','SYSTEM','demo.seed','demo.seed')",
                    file,user,post,key,photo,"image/png",bytes.length,created);
            }
            db.update("UPDATE demo_seed_runs SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO='SYSTEM'," +
                "LST_MODULE_NM='demo.seed',completed=TRUE WHERE seed_key='community-v1'");
        });
    }
    private static byte[] photo(String name) {
        try (var stream=new ClassPathResource("demo/"+name).getInputStream()) { return stream.readAllBytes(); }
        catch (java.io.IOException ex) { throw new IllegalStateException("Missing bundled demo photo: "+name,ex); }
    }
    private static String id(String name) {
        return UUID.nameUUIDFromBytes(("myweb-demo-community-v1/"+name).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
