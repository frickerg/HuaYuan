package io.mugen.huayuan.dev;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import io.mugen.huayuan.content.ContentImporter;
import io.mugen.huayuan.progress.ProgressService;

/** Demo tools: move the clock forward and reset progress. Off unless huayuan.demo-tools=true. */
@RestController
@RequestMapping("/api/demo")
@ConditionalOnProperty("huayuan.demo-tools")
public class DemoController {

    private final JdbcClient jdbc;
    private final ProgressService progress;
    private final ContentImporter importer;

    public DemoController(JdbcClient jdbc, ProgressService progress, ContentImporter importer) {
        this.jdbc = jdbc;
        this.progress = progress;
        this.importer = importer;
    }

    @PostMapping("/next-day")
    public void nextDay() {
        jdbc.sql("update learning_progress set day_offset = day_offset + 1 where id = 1").update();
    }

    @PostMapping("/reset")
    @Transactional
    public void reset() {
        jdbc.sql("delete from review_log").update();
        jdbc.sql("delete from dialogue_listen").update();
        jdbc.sql("delete from quiz_attempt").update();
        jdbc.sql("delete from unit_completion").update();
        jdbc.sql("update review_state set due_at = null, interval_days = 0, ease = 2.5, repetitions = 0, "
                + "lapses = 0, introduced_at = null").update();
        jdbc.sql("update grammar_point set introduced_at = null").update();
        int first = jdbc.sql("select min(id) from unit").query(Integer.class).single();
        jdbc.sql("update learning_progress set current_unit_id = ?, current_step = ?, intro_seen = false, "
                + "day_offset = 0 where id = 1").params(first, importer.firstStep(first)).update();
    }

    @GetMapping("/state")
    public List<Object> state() {
        return List.of(progress.get());
    }
}
