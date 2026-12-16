package io.mugen.huayuan.common;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** The app's clock: real time plus the demo "skip to tomorrow" offset. All times are epoch millis. */
@Service
public class TimeService {

    private final JdbcClient jdbc;
    private final ZoneId zone;

    public TimeService(JdbcClient jdbc, HuaYuanProperties props) {
        this.jdbc = jdbc;
        // huayuan.zone, or the computer's own time zone when it isn't set
        this.zone = props.zone() == null || props.zone().isBlank() ? ZoneId.systemDefault() : ZoneId.of(props.zone());
    }

    public long now() {
        int offset = jdbc.sql("select day_offset from learning_progress where id = 1")
                .query(Integer.class).optional().orElse(0);
        return Instant.now().plus(Duration.ofDays(offset)).toEpochMilli();
    }

    public LocalDate today() {
        return Instant.ofEpochMilli(now()).atZone(zone).toLocalDate();
    }

    public long startOf(LocalDate day) {
        return day.atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public long startOfToday() {
        return startOf(today());
    }

    public LocalDate dayOf(long millis) {
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
    }
}
