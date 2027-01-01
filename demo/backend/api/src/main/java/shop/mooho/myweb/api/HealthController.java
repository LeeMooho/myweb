package shop.mooho.myweb.api;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import shop.mooho.myweb.contracts.storage.ObjectStore;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;

@RestController
public class HealthController {
    private final JdbcTemplate db;
    private final ObjectStore storage;
    private final ApplicationAvailability availability;
    public HealthController(JdbcTemplate db, ObjectStore storage, ApplicationAvailability availability) {
        this.db=db; this.storage=storage; this.availability=availability;
    }
    @GetMapping("/api/v1/health")
    ResponseEntity<?> health() {
        try {
            db.queryForObject("SELECT 1", Integer.class);
            boolean ready=availability.getReadinessState()==ReadinessState.ACCEPTING_TRAFFIC && storage.ready();
            return ResponseEntity.status(ready ? 200 : 503).body(Map.of("status", ready ? "UP" : "STARTING"));
        } catch(Exception ex) { return ResponseEntity.status(503).body(Map.of("status", "DOWN")); }
    }
}
