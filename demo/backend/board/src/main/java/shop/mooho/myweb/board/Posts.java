package shop.mooho.myweb.board;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import shop.mooho.myweb.contracts.attachment.AttachmentService;
import shop.mooho.myweb.contracts.attachment.FileInfo;
import shop.mooho.myweb.common.ApiException;
import shop.mooho.myweb.common.Input;
import static shop.mooho.myweb.common.ApiException.require;

@Service
public class Posts {
    public record Author(String id,String username,String displayName) {}
    public record Post(String id,String title,String content,Author author,Instant createdAt,
        Instant updatedAt,long version,long views,List<FileInfo> attachments) {}
    public record Page(List<Post> items,int page,int size,long totalElements,long totalPages) {}
    public record Command(String title,String content,Long version,List<String> attachmentIds) {}
    private final JdbcTemplate db;
    private final AttachmentService attachments;
    private static final String SELECT = "SELECT p.*,u.username,u.display_name FROM posts p JOIN users u ON u.id=p.author_id";
    public Posts(JdbcTemplate db, AttachmentService attachments) { this.db=db;this.attachments=attachments; }
    private Post map(java.sql.ResultSet rs,boolean detail) throws java.sql.SQLException {
        return new Post(rs.getString("id"),rs.getString("title"),detail ? rs.getString("content") : "",
            new Author(rs.getString("author_id"),rs.getString("username"),rs.getString("display_name")),
            rs.getTimestamp("created_at").toInstant(),rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version"),rs.getLong("views"),List.of());
    }
    @Transactional(readOnly=true)
    public Page list(String field,String keyword,int page,int size) {
        require(page>=0 && page<=100000 && size>=1 && size<=100,400,"INVALID_INPUT");
        require(List.of("all","title","content","writer").contains(field),400,"INVALID_INPUT");
        String q=Input.text(keyword,0,200);
        String predicate=switch(field) {
            case "title" -> "p.title LIKE ? ESCAPE '!'";
            case "content" -> "p.content LIKE ? ESCAPE '!'";
            case "writer" -> "(u.username LIKE ? ESCAPE '!' OR u.display_name LIKE ? ESCAPE '!')";
            default -> "(p.title LIKE ? ESCAPE '!' OR p.content LIKE ? ESCAPE '!' OR u.username LIKE ? ESCAPE '!' OR u.display_name LIKE ? ESCAPE '!')";
        };
        List<Object> args=new ArrayList<>();
        String where="";
        if (!q.isEmpty()) {
            where=" WHERE "+predicate;
            String like="%"+q.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
            int count=field.equals("all")?4:field.equals("writer")?2:1;
            for(int i=0;i<count;i++) args.add(like);
        }
        long total=db.queryForObject("SELECT COUNT(*) FROM posts p JOIN users u ON u.id=p.author_id"+where,Long.class,args.toArray());
        args.add(size);args.add((long)page*size);
        var rows=db.query(SELECT+where+" ORDER BY p.created_at DESC,p.id DESC LIMIT ? OFFSET ?",
            (rs,n)->map(rs,false),args.toArray());
        return new Page(rows,page,size,total,(total+size-1)/size);
    }
    public Post get(String id) {
        var found=db.query(SELECT+" WHERE p.id=?",(rs,n)->map(rs,true),id);
        require(!found.isEmpty(),404,"NOT_FOUND");
        var p=found.getFirst();
        return new Post(p.id(),p.title(),p.content(),p.author(),p.createdAt(),p.updatedAt(),
            p.version(),p.views(),attachments.list(id));
    }
    @Transactional
    public Post read(String id) {
        require(db.update("UPDATE posts SET views=views+1 WHERE id=?",id)==1,404,"NOT_FOUND");
        return get(id);
    }
    private void validate(Command c) {
        Input.text(c.title(),1,1000);
        Input.text(c.content(),1,20000);
        require(c.content().getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=60000,400,"INVALID_INPUT");
    }
    @Transactional
    public Post create(String user,Command c) {
        validate(c);
        String id=UUID.randomUUID().toString();
        Timestamp now=Timestamp.from(Instant.now());
        db.update("INSERT INTO posts(id,author_id,title,content,created_at,updated_at," +
                "FSR_USER_NO,LST_USER_NO,FSR_MODULE_NM,LST_MODULE_NM) " +
                "VALUES(?,?,?,?,?,?,?,?,'board.create','board.create')",
            id,user,c.title().strip(),c.content(),now,now, user, user);
        attachments.sync(id,user,c.attachmentIds()==null?List.of():c.attachmentIds());
        return get(id);
    }
    private void lockOwner(String id,String user,Long version) {
        var found=db.queryForList("SELECT author_id,version FROM posts WHERE id=? FOR UPDATE",id);
        require(!found.isEmpty(),404,"NOT_FOUND");
        var p=found.getFirst();
        require(user.equals(p.get("author_id")),403,"FORBIDDEN");
        require(version!=null && ((Number)p.get("version")).longValue()==version,409,"EDIT_CONFLICT");
    }
    @Transactional
    public Post update(String id,String user,Command c) {
        validate(c);lockOwner(id,user,c.version());
        require(c.attachmentIds()!=null,400,"INVALID_ATTACHMENTS");
        attachments.sync(id,user,c.attachmentIds());
        db.update("UPDATE posts SET LST_DTM=CURRENT_TIMESTAMP(6),LST_USER_NO=author_id," +
                "LST_MODULE_NM='board.edit',title=?,content=?,updated_at=?,version=version+1 WHERE id=?",
            c.title().strip(),c.content(),Timestamp.from(Instant.now()),id);
        return get(id);
    }
    @Transactional
    public void delete(String id,String user,Long version) {
        lockOwner(id,user,version);
        attachments.deleteForPost(id);
        db.update("DELETE FROM posts WHERE id=?",id);
    }
}
