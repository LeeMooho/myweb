package shop.mooho.myweb.common;

import java.nio.charset.StandardCharsets;
import static shop.mooho.myweb.common.ApiException.require;

public final class Input {
    private Input() {}
    public static String text(String value, int min, int max) {
        require(value != null, 400, "INVALID_INPUT");
        String result = value.strip();
        require(result.length() >= min && result.length() <= max, 400, "INVALID_INPUT");
        return result;
    }
    public static String username(String value) {
        String result = text(value, 3, 40).toLowerCase(java.util.Locale.ROOT);
        require(result.matches("[a-z0-9_-]+"), 400, "INVALID_USERNAME");
        return result;
    }
    public static String password(String value) {
        require(value != null && value.length() >= 9 && value.getBytes(StandardCharsets.UTF_8).length <= 72
            && value.matches("(?s).*[a-zA-Z].*") && value.matches("(?s).*[0-9].*")
            && value.matches("(?s).*[^a-zA-Z0-9\\s].*"), 400, "INVALID_PASSWORD");
        return value;
    }
    public static String email(String value) {
        String result = text(value, 3, 254);
        require(result.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), 400, "INVALID_EMAIL");
        return result;
    }
}
