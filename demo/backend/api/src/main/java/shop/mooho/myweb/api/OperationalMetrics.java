package shop.mooho.myweb.api;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import shop.mooho.myweb.contracts.storage.ObjectStore;

/** Cache bounded-cardinality measurements so scraping never blocks on DB or S3. */
@Component
public class OperationalMetrics {
    private final JdbcTemplate db;
    private final ObjectStore storage;
    private final AtomicReference<Double> queued = value(), failed = value(), pending = value();
    private final AtomicReference<Double> databaseUp = value(), storageUp = value(), collected = value();
    private static AtomicReference<Double> value() { return new AtomicReference<>(Double.NaN); }
    public OperationalMetrics(JdbcTemplate db, ObjectStore storage, MeterRegistry meters) {
        this.db=db; this.storage=storage;
        gauge(meters,"myweb.jobs.queued",queued);
        gauge(meters,"myweb.jobs.failed",failed);
        gauge(meters,"myweb.attachments.pending",pending);
        gauge(meters,"myweb.database.up",databaseUp);
        gauge(meters,"myweb.storage.up",storageUp);
        gauge(meters,"myweb.metrics.collected.seconds",collected);
    }
    private void gauge(MeterRegistry r,String name,AtomicReference<Double> v) {
        Gauge.builder(name,v,x -> x.get()).register(r);
    }
    @Scheduled(fixedDelayString="${app.metrics-delay:15000}",initialDelayString="${app.metrics-delay:15000}")
    public void refresh() {
        try {
            queued.set(db.queryForObject("SELECT COUNT(*) FROM jobs WHERE attempts < 10",Long.class).doubleValue());
            failed.set(db.queryForObject("SELECT COUNT(*) FROM jobs WHERE attempts >= 10",Long.class).doubleValue());
            pending.set(db.queryForObject("SELECT COUNT(*) FROM attachments WHERE post_id IS NULL",Long.class).doubleValue());
            databaseUp.set(1d);
        } catch(Exception ex) {
            databaseUp.set(0d);
            queued.set(Double.NaN);failed.set(Double.NaN);pending.set(Double.NaN);
        }
        try { storageUp.set(storage.ready()?1d:0d); }
        catch(Exception ex) { storageUp.set(0d); }
        collected.set((double)Instant.now().getEpochSecond());
    }
}
