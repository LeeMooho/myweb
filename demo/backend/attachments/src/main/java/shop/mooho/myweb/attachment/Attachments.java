package shop.mooho.myweb.attachment;
import shop.mooho.myweb.contracts.storage.ObjectStore;
import shop.mooho.myweb.contracts.attachment.FileInfo;
import shop.mooho.myweb.contracts.attachment.AttachmentService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import shop.mooho.myweb.common.ApiException;
import shop.mooho.myweb.common.Input;
import shop.mooho.myweb.contracts.notification.JobQueue;
import static shop.mooho.myweb.common.ApiException.require;

@Service
public class Attachments implements AttachmentService {
    public record Download(FileInfo info, byte[] bytes) {}
    private final JdbcTemplate db;
    private final ObjectStore storage;
    private final JobQueue jobs;
    public Attachments(JdbcTemplate db, ObjectStore storage, JobQueue jobs) {
        this.db=db; this.storage=storage; this.jobs=jobs;
    }
    private FileInfo info(java.sql.ResultSet rs) throws java.sql.SQLException {
        String id=rs.getString("id"), type=rs.getString("content_type");
        return new FileInfo(id, rs.getString("original_name"), type, rs.getLong("size_bytes"),
            "/api/v1/attachments/"+id+"/download",
            type.startsWith("image/") ? "/api/v1/attachments/"+id+"/preview" : null);
    }
    public List<FileInfo> list(String postId) {
        return db.query("SELECT * FROM attachments WHERE post_id=? ORDER BY created_at,id",
            (rs,n) -> info(rs), postId);
    }
    public FileInfo upload(String userId, MultipartFile file) {
        require(!file.isEmpty() && file.getSize() <= 10*1024*1024, 413, "FILE_TOO_LARGE");
        String name = Input.text(file.getOriginalFilename(), 1, 200);
        require(!name.contains("/") && !name.contains("\\") && name.chars().noneMatch(Character::isISOControl),
            400, "INVALID_FILENAME");
        byte[] bytes;
        try { bytes=file.getBytes(); } catch(Exception ex) { throw new ApiException(400, "INVALID_FILE"); }
        String type=detect(bytes);
        String id=UUID.randomUUID().toString(), key="uploads/"+id;
        // Commit tracking BEFORE touching object storage. A crash at any point leaves a collectible row.
        db.update("INSERT INTO attachments(id,uploader_id,object_key,original_name,content_type,size_bytes,created_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,?,?,'attachments.upload','attachments.upload')",
            id,userId,key,name,type,bytes.length,Timestamp.from(Instant.now()), userId, userId);
        storage.put(key,bytes,type);
        db.update("UPDATE attachments SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO=uploader_id," +
                "LST_MODULE_NM='attachments.uploaded',state='PENDING' WHERE id=?",id);
        return new FileInfo(id,name,type,bytes.length,"/api/v1/attachments/"+id+"/download",null);
    }
    static String detect(byte[] b) {
        if (starts(b,137,80,78,71,13,10,26,10)) return "image/png";
        if (starts(b,255,216,255)) return "image/jpeg";
        if (starts(b,71,73,70,56,55,97) || starts(b,71,73,70,56,57,97)) return "image/gif";
        if (starts(b,37,80,68,70,45)) return "application/pdf";
        throw new ApiException(415,"FILE_TYPE_UNSUPPORTED");
    }
    private static boolean starts(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i=0;i<prefix.length;i++) if ((bytes[i]&255)!=prefix[i]) return false;
        return true;
    }
    /** Called inside the post command transaction, after locking the post. */
    public void sync(String postId, String userId, List<String> ids) {
        require(ids != null && ids.size() <= 5 && new HashSet<>(ids).size()==ids.size()
            && ids.stream().allMatch(Objects::nonNull), 400,"INVALID_ATTACHMENTS");
        for (String id: ids.stream().sorted().toList()) {
            var found=db.queryForList("SELECT * FROM attachments WHERE id=? FOR UPDATE",id);
            require(!found.isEmpty(),400,"INVALID_ATTACHMENTS");
            var f=found.getFirst();
            require(userId.equals(f.get("uploader_id")) &&
                (postId.equals(f.get("post_id")) || (f.get("post_id")==null && "PENDING".equals(f.get("state")))),
                403,"FORBIDDEN");
        }
        var existing=db.queryForList("SELECT id,object_key FROM attachments WHERE post_id=? FOR UPDATE",postId);
        for (var f:existing) if (!ids.contains((String)f.get("id"))) {
            jobs.enqueue("DELETE_OBJECT",(String)f.get("object_key"));
            db.update("DELETE FROM attachments WHERE id=?",f.get("id"));
        }
        for (String id:ids) db.update("UPDATE attachments SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO=uploader_id," +
                "LST_MODULE_NM='attachments.link',post_id=?,state='ATTACHED' WHERE id=? AND state='PENDING'",postId,id);
    }
    public void deleteForPost(String postId) {
        var files=db.queryForList("SELECT object_key FROM attachments WHERE post_id=? FOR UPDATE",postId);
        for (var f:files) jobs.enqueue("DELETE_OBJECT",(String)f.get("object_key"));
        db.update("DELETE FROM attachments WHERE post_id=?",postId);
    }
    public Download download(String id, boolean preview) {
        var files=db.query("SELECT a.* FROM attachments a JOIN posts p ON p.id=a.post_id WHERE a.id=?",
            (rs,n) -> Map.entry(info(rs),rs.getString("object_key")),id);
        require(!files.isEmpty(),404,"NOT_FOUND");
        var file=files.getFirst();
        require(!preview || file.getKey().contentType().startsWith("image/"),415,"FILE_TYPE_UNSUPPORTED");
        return new Download(file.getKey(),storage.get(file.getValue()));
    }
    @Scheduled(fixedDelayString="${app.cleanup-delay:3600000}",initialDelayString="${app.cleanup-delay:3600000}")
    @Transactional
    public void cleanPending() {
        var files=db.queryForList("SELECT id,object_key FROM attachments WHERE post_id IS NULL AND created_at < ? ORDER BY id LIMIT 100 FOR UPDATE",
            Timestamp.from(Instant.now().minusSeconds(86400)));
        for (var f:files) {
            jobs.enqueue("DELETE_OBJECT",(String)f.get("object_key"));
            db.update("DELETE FROM attachments WHERE id=?",f.get("id"));
        }
    }
}
