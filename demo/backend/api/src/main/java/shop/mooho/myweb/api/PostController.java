package shop.mooho.myweb.api;
import shop.mooho.myweb.board.Posts;

import java.net.URI;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import shop.mooho.myweb.identity.Members;

@RestController
@RequestMapping("/api/v1/posts")
public class PostController {
    private final Posts posts;
    private final Members members;
    public PostController(Posts posts,Members members) { this.posts=posts;this.members=members; }
    @GetMapping
    Posts.Page list(@RequestParam(defaultValue="all") String field,@RequestParam(defaultValue="") String q,
                    @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int size) {
        return posts.list(field,q,page,size);
    }
    @GetMapping("/{id}")
    Posts.Post get(@PathVariable String id) { return posts.read(id); }
    @PostMapping
    ResponseEntity<Posts.Post> create(@RequestBody Posts.Command body,Authentication auth) {
        var post=posts.create(members.current(auth).id(),body);
        return ResponseEntity.created(URI.create("/api/v1/posts/"+post.id())).body(post);
    }
    @PatchMapping("/{id}")
    Posts.Post update(@PathVariable String id,@RequestBody Posts.Command body,Authentication auth) {
        return posts.update(id,members.current(auth).id(),body);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id,@RequestParam Long version,Authentication auth) {
        posts.delete(id,members.current(auth).id(),version);
    }
}
