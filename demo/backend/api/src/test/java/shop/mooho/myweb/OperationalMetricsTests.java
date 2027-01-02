package shop.mooho.myweb;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import shop.mooho.myweb.api.OperationalMetrics;
import shop.mooho.myweb.contracts.storage.ObjectStore;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class OperationalMetricsTests {
    @Test void reportsQueueCountsAndDependencyReadiness() {
        var db=mock(JdbcTemplate.class);var store=mock(ObjectStore.class);
        var meters=new SimpleMeterRegistry();
        when(db.queryForObject(anyString(),eq(Long.class))).thenReturn(3L,2L,4L);
        when(store.ready()).thenReturn(true);
        var metrics=new OperationalMetrics(db,store,meters);metrics.refresh();
        assertThat(meters.get("myweb.jobs.queued").gauge().value()).isEqualTo(3);
        assertThat(meters.get("myweb.jobs.failed").gauge().value()).isEqualTo(2);
        assertThat(meters.get("myweb.attachments.pending").gauge().value()).isEqualTo(4);
        assertThat(meters.get("myweb.database.up").gauge().value()).isEqualTo(1);
        assertThat(meters.get("myweb.storage.up").gauge().value()).isEqualTo(1);
    }
    @Test void failureDoesNotLookLikeAnEmptyQueue() {
        var db=mock(JdbcTemplate.class);var store=mock(ObjectStore.class);
        var meters=new SimpleMeterRegistry();
        when(db.queryForObject(anyString(),eq(Long.class))).thenThrow(new IllegalStateException("offline"));
        when(store.ready()).thenReturn(false);
        new OperationalMetrics(db,store,meters).refresh();
        assertThat(meters.get("myweb.jobs.queued").gauge().value()).isNaN();
        assertThat(meters.get("myweb.database.up").gauge().value()).isZero();
        assertThat(meters.get("myweb.storage.up").gauge().value()).isZero();
        assertThat(meters.get("myweb.metrics.collected.seconds").gauge().value()).isPositive();
    }
}
