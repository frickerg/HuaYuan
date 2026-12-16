package io.mugen.huayuan.stats;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.mugen.huayuan.common.HuaYuanProperties;
import io.mugen.huayuan.common.TimeService;
import io.mugen.huayuan.content.ContentService;
import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.review.ReviewService;

@RestController
public class StatsController {

    public record Due(int tones, int words, int grammar) {
    }

    public record DayForecast(String date, int count) {
    }

    public record ListenAgain(int dialogueId, String title, int unitId, String unitTitle, Long lastListenedAt) {
    }

    public record Stats(int currentUnitId, String currentUnitTitle, String currentStep, int stepIntroduced,
                        int stepTotal, Due dueToday, int newLeftToday, int reviewedToday, int streak,
                        List<DayForecast> forecast, ListenAgain listenAgain, int wordsStarted, int wordsTotal,
                        String today, int dayOffset, boolean demoTools,
                        Integer testDialogueId) {
    }

    private final JdbcClient jdbc;
    private final TimeService time;
    private final ProgressService progress;
    private final ContentService content;
    private final ReviewService reviews;
    private final HuaYuanProperties props;

    public StatsController(JdbcClient jdbc, TimeService time, ProgressService progress, ContentService content,
                           ReviewService reviews, HuaYuanProperties props) {
        this.props = props;
        this.jdbc = jdbc;
        this.time = time;
        this.progress = progress;
        this.content = content;
        this.reviews = reviews;
    }

    @GetMapping("/api/stats")
    public Stats stats() {
        var p = progress.get();
        LocalDate today = time.today();
        long endOfToday = time.startOf(today.plusDays(1));
        int[] step = progress.stepProgress(p.currentUnitId(), p.currentStep());
        Due due = new Due(props.toneUnit() ? dueBefore(endOfToday, "TONE_LISTEN") : 0,
                dueBefore(endOfToday, "HANZI_TO_MEANING", "AUDIO_TO_HANZI", "MEANING_TO_HANZI"),
                dueBefore(endOfToday, "GRAMMAR_MEANING", "GRAMMAR_CLOZE", "GRAMMAR_PRODUCE"));

        List<DayForecast> forecast = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            long from = time.startOf(today.plusDays(i));
            long to = time.startOf(today.plusDays(i + 1));
            int n = jdbc.sql("""
                    select count(*) from review_state s join card c on c.id = s.card_id
                    where c.queue = 'MAIN' and s.introduced_at is not null and s.due_at >= ? and s.due_at < ?
                    and c.type <> ?""")
                    .params(from, to, hiddenType()).query(Integer.class).single();
            forecast.add(new DayForecast(today.plusDays(i).toString(), n));
        }

        Set<LocalDate> days = new HashSet<>();
        jdbc.sql("select reviewed_at from review_log").query(Long.class).list()
                .forEach(t -> days.add(time.dayOf(t)));
        LocalDate d = days.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(d)) {
            streak++;
            d = d.minusDays(1);
        }

        ListenAgain listen = jdbc.sql("""
                select d.id as dialogue_id, d.title, u.id as unit_id, u.title as unit_title,
                       (select max(listened_at) from dialogue_listen l where l.dialogue_id = d.id) as last_listened_at
                from dialogue d join unit u on u.id = d.unit_id join unit_completion uc on uc.unit_id = u.id
                order by last_listened_at nulls first limit 1""")
                .query(ListenAgain.class).optional().orElse(null);

        int wordsTotal = jdbc.sql("select count(*) from word").query(Integer.class).single();
        int wordsStarted = jdbc.sql("""
                select count(distinct c.word_id) from card c join review_state s on s.card_id = c.id
                where c.word_id is not null and s.introduced_at is not null""").query(Integer.class).single();

        var next = reviews.next();
        return new Stats(p.currentUnitId(), content.unitIntro(p.currentUnitId()).title(), p.currentStep(), step[0],
                step[1], due, next.counts().newLeftToday(), next.counts().reviewedToday(), streak, forecast, listen,
                wordsStarted, wordsTotal, today.toString(), p.dayOffset(), props.demoTools(),
                p.currentStep().equals("QUIZ") ? progress.dialogueOf(p.currentUnitId()).orElse(null) : null);
    }

    private int dueBefore(long end, String... types) {
        return jdbc.sql("select count(*) from review_state s join card c on c.id = s.card_id "
                        + "where c.queue = 'MAIN' and s.introduced_at is not null and s.due_at < ? and c.type in ('"
                        + String.join("','", types) + "')")
                .param(end).query(Integer.class).single();
    }

    /** Tone cards are left out of the forecast while the tone unit is switched off. */
    private String hiddenType() {
        return props.toneUnit() ? "" : "TONE_LISTEN";
    }
}
