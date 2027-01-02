package shop.mooho.myweb.api;
import shop.mooho.myweb.common.ApiException;

import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class Errors {
    private static final Logger log = LoggerFactory.getLogger(Errors.class);
    @ExceptionHandler(ApiException.class)
    ResponseEntity<?> known(ApiException ex) { return response(ex.status, ex.code); }
    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<?> duplicate() { return response(409, "USERNAME_TAKEN"); }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<?> large() { return response(413, "FILE_TOO_LARGE"); }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
    ResponseEntity<?> invalid() { return response(400, "INVALID_INPUT"); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception ex) {
        String trace = UUID.randomUUID().toString();
        log.error("Request failed, traceId={}", trace, ex);
        return ResponseEntity.status(500).body(Map.of("code", "INTERNAL_ERROR", "traceId", trace));
    }
    private ResponseEntity<?> response(int status, String code) {
        return ResponseEntity.status(status).body(Map.of("code", code));
    }
}
