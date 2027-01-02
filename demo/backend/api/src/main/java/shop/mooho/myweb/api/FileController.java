package shop.mooho.myweb.api;
import shop.mooho.myweb.attachment.Attachments;

import java.nio.charset.StandardCharsets;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import shop.mooho.myweb.identity.Members;

@RestController
@RequestMapping("/api/v1")
public class FileController {
    private final Attachments files;
    private final Members members;
    public FileController(Attachments files,Members members) { this.files=files;this.members=members; }
    @PostMapping("/uploads") @ResponseStatus(HttpStatus.CREATED)
    shop.mooho.myweb.contracts.attachment.FileInfo upload(@RequestPart("file") MultipartFile file, Authentication auth) {
        return files.upload(members.current(auth).id(),file);
    }
    @GetMapping("/attachments/{id}/download")
    ResponseEntity<byte[]> download(@PathVariable String id) { return response(id,false); }
    @GetMapping("/attachments/{id}/preview")
    ResponseEntity<byte[]> preview(@PathVariable String id) { return response(id,true); }
    private ResponseEntity<byte[]> response(String id, boolean inline) {
        var result=files.download(id,inline);
        var disposition=(inline ? ContentDisposition.inline() : ContentDisposition.attachment())
            .filename(result.info().originalName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(result.info().contentType()))
            .contentLength(result.bytes().length)
            .header(HttpHeaders.CONTENT_DISPOSITION,disposition.toString())
            .header("X-Content-Type-Options","nosniff")
            .header("Content-Security-Policy","default-src 'none'; sandbox")
            .cacheControl(CacheControl.noStore()).body(result.bytes());
    }
}
