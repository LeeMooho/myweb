package shop.mooho.myweb.api;
import shop.mooho.myweb.identity.Members;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final Members members;
    private final HttpSessionSecurityContextRepository contexts;
    public AuthController(Members members, HttpSessionSecurityContextRepository contexts) {
        this.members = members; this.contexts = contexts;
    }
    @GetMapping("/auth/csrf")
    Map<String,String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }
    @PostMapping("/auth/availability")
    Map<String,Boolean> available(@RequestBody Map<String,String> body) {
        return Map.of("available", members.available(body.get("username")));
    }
    @PostMapping("/auth/signup") @ResponseStatus(HttpStatus.CREATED)
    Members.User signup(@RequestBody Members.Signup body) { return members.signup(body); }
    @PostMapping("/auth/login")
    Members.User login(@RequestBody Members.Login body, HttpServletRequest req, HttpServletResponse res) {
        Members.User user = members.login(body);
        req.getSession(true);
        req.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user.id(), null,
            List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, req, res);
        new HttpSessionCsrfTokenRepository().saveToken(null, req, res);
        return user;
    }
    @GetMapping("/me")
    Members.User me(Authentication auth) { return members.current(auth); }
    @PostMapping("/auth/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(HttpServletRequest req) {
        if (req.getSession(false) != null) req.getSession(false).invalidate();
        SecurityContextHolder.clearContext();
    }
}
