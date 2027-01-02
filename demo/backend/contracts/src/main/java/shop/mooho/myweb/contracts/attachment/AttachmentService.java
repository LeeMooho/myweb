package shop.mooho.myweb.contracts.attachment;
import java.util.List;
/** Commands join the caller's transaction; the caller must first lock its post. */
public interface AttachmentService {
    List<FileInfo> list(String postId);
    void sync(String postId, String userId, List<String> ids);
    void deleteForPost(String postId);
}
