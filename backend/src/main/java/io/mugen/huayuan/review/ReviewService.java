package io.mugen.huayuan.review;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.common.HuaYuanProperties;
import io.mugen.huayuan.common.TimeService;
import io.mugen.huayuan.content.ContentService;
import io.mugen.huayuan.content.Views.GrammarPointView;
import io.mugen.huayuan.content.Views.UnitIntro;
import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.progress.ProgressService.Progress;
import tools.jackson.databind.json.JsonMapper;

/**
 * Picks what to show next, one thing at a time, and records grades.
 * Order: unit introduction (once) → due cards → siblings of started items → production cards that are ready
 * → new items of the current step, within the daily limits → cards failed in the last few minutes (relearning).
 */
@Service
public class ReviewService {

    static final long LEARN_AHEAD = 20 * 60_000L;

    public record Counts(int dueNow, int reviewedToday, int newLeftToday) {
    }

    public record Next(String kind, CardView card, UnitIntro unit, GrammarPointView grammarPoint, Counts counts,
                       String message, Long nextDueAt, Integer dialogueId) {
    }

    public record ReviewResult(int intervalDays, long dueAt, List<String> events) {
    }

    private final CardRepository cards;
    private final Scheduler scheduler;
    private final TimeService time;
    private final ProgressService progress;
    private final ContentService content;
    private final HuaYuanProperties props;
    private final JdbcClient jdbc;
    private final JsonMapper json;

    public ReviewService(CardRepository cards, Scheduler scheduler, TimeService time, ProgressService progress,
                         ContentService content, HuaYuanProperties props, JdbcClient jdbc, JsonMapper json) {
        this.cards = cards;
        this.scheduler = scheduler;
        this.time = time;
        this.progress = progress;
        this.content = content;
        this.props = props;
        this.jdbc = jdbc;
        this.json = json;
    }

    // ---- main queue ----

    public Next next() {
        progress.update(); // moves on if the conversation test was passed since
        Progress p = progress.get();
        long now = time.now();
        long today = time.startOfToday();
        List<CardRow> all = cards.queue("MAIN").stream().filter(c -> content.isEnabled(c.unitId())).toList();
        Counts counts = counts(all, p, now, today);

        if (!p.introSeen() && !p.currentStep().equals("DONE") && !p.currentStep().equals("QUIZ")) {
            return new Next("UNIT_INTRO", null, content.unitIntro(p.currentUnitId()), null, counts, null, null, null);
        }
        Optional<CardRow> pick = due(all, now).or(() -> sibling(all, today)).or(() -> production(all, today));
        if (pick.isPresent()) {
            return card(pick.get(), counts);
        }
        // a new item from the current step
        String prefix = prefixOf(p.currentStep());
        if (prefix != null && newLeft(all, p, today) > 0) {
            Set<String> started = startedItems(all);
            Optional<CardRow> first = all.stream()
                    .filter(c -> c.unitId() == p.currentUnitId() && c.itemKey().startsWith(prefix))
                    .filter(c -> c.isNew() && !c.cardType().production && !started.contains(c.itemKey()))
                    .findFirst();
            if (first.isPresent()) {
                CardRow c = first.get();
                if (prefix.equals("gp:")) {
                    GrammarPointView point = content.grammarPoint(c.itemKey().substring(3));
                    if (!point.introduced()) {
                        return new Next("GRAMMAR_INTRO", null, null, point, counts, null, null, null);
                    }
                }
                return card(c, counts);
            }
        }
        Optional<CardRow> ahead = all.stream()
                .filter(c -> relearning(c) && c.dueAt() <= now + LEARN_AHEAD)
                .min(Comparator.comparingLong(CardRow::dueAt));
        if (ahead.isPresent()) {
            return card(ahead.get(), counts);
        }
        Long nextDue = all.stream().filter(c -> !c.isNew()).map(CardRow::dueAt).min(Long::compare).orElse(null);
        String message = switch (p.currentStep()) {
            case "DONE" -> "You've finished every unit available so far. Reviews keep coming back.";
            case "QUIZ" -> "Every card of this unit is introduced. Pass its conversation test to open the next "
                    + "unit: until then, only reviews come back.";
            default -> counts.newLeftToday() == 0
                    ? "That's all for today: you've reached today's limit of new items. Come back tomorrow."
                    : "All done for now. New items open once you've seen today's cards again tomorrow.";
        };
        Integer test = p.currentStep().equals("QUIZ") ? progress.dialogueOf(p.currentUnitId()).orElse(null) : null;
        return new Next("DONE", null, null, null, counts, message, nextDue, test);
    }

    private Next card(CardRow c, Counts counts) {
        return new Next("CARD", view(c), null, null, counts, null, null, null);
    }

    /** A card just graded AGAIN: shown again in the same session, even a little early. */
    private static boolean relearning(CardRow c) {
        return !c.isNew() && c.intervalDays() == 0;
    }

    private static Optional<CardRow> due(List<CardRow> all, long now) {
        return all.stream().filter(c -> !c.isNew() && c.dueAt() <= now)
                .min(Comparator.comparingLong(CardRow::dueAt));
    }

    /** New recognition cards of items already started, never two new cards of one source on the same day. */
    private static Optional<CardRow> sibling(List<CardRow> all, long today) {
        Set<String> started = startedItems(all);
        Set<String> sourcesToday = sourcesIntroducedSince(all, today);
        return all.stream()
                .filter(c -> c.isNew() && !c.cardType().production)
                .filter(c -> started.contains(c.itemKey()) && !sourcesToday.contains(c.sourceKey()))
                .findFirst();
    }

    /** Production cards whose recognition cards all have an interval of at least 4 days. */
    private static Optional<CardRow> production(List<CardRow> all, long today) {
        Set<String> sourcesToday = sourcesIntroducedSince(all, today);
        Map<String, Boolean> ready = new HashMap<>();
        for (CardRow c : all) {
            if (!c.cardType().production) {
                boolean ok = !c.isNew() && c.intervalDays() >= 4;
                ready.merge(c.sourceKey(), ok, Boolean::logicalAnd);
            }
        }
        return all.stream()
                .filter(c -> c.isNew() && c.cardType().production)
                .filter(c -> ready.getOrDefault(c.sourceKey(), false) && !sourcesToday.contains(c.sourceKey()))
                .findFirst();
    }

    private static Set<String> startedItems(List<CardRow> all) {
        Set<String> set = new HashSet<>();
        all.stream().filter(c -> !c.isNew()).forEach(c -> set.add(c.itemKey()));
        return set;
    }

    private static Set<String> sourcesIntroducedSince(List<CardRow> all, long since) {
        Set<String> set = new HashSet<>();
        all.stream().filter(c -> !c.isNew() && c.introducedAt() >= since).forEach(c -> set.add(c.sourceKey()));
        return set;
    }

    private static String prefixOf(String step) {
        return switch (step) {
            case "TONES" -> "tone:";
            case "VOCABULARY" -> "word:";
            case "GRAMMAR" -> "gp:";
            default -> null;
        };
    }

    /** New items left today for the current step. */
    private int newLeft(List<CardRow> all, Progress p, long today) {
        String prefix = prefixOf(p.currentStep());
        if (prefix == null) {
            return 0;
        }
        var limits = props.limits();
        if (prefix.equals("gp:")) {
            int startedToday = jdbc.sql("select count(*) from grammar_point where introduced_at >= ?").param(today)
                    .query(Integer.class).single();
            return Math.max(0, limits.newGrammarPointsPerDay() - startedToday);
        }
        Map<String, Long> firstIntro = new HashMap<>();
        all.stream().filter(c -> !c.isNew() && c.itemKey().startsWith(prefix))
                .forEach(c -> firstIntro.merge(c.itemKey(), c.introducedAt(), Math::min));
        long startedToday = firstIntro.values().stream().filter(t -> t >= today).count();
        int limit = prefix.equals("tone:") ? limits.newTonesPerDay() : limits.newWordsPerDay();
        return (int) Math.max(0, limit - startedToday);
    }

    private Counts counts(List<CardRow> all, Progress p, long now, long today) {
        int dueNow = (int) all.stream().filter(c -> !c.isNew() && c.dueAt() <= now).count();
        int reviewed = jdbc.sql("select count(*) from review_log where reviewed_at >= ?").param(today)
                .query(Integer.class).single();
        return new Counts(dueNow, reviewed, newLeft(all, p, today));
    }

    // ---- grading ----

    @Transactional
    public ReviewResult grade(int cardId, Grade grade) {
        CardRow c = cards.find(cardId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No card " + cardId));
        long now = time.now();
        ReviewState before = c.state();
        ReviewState after = scheduler.schedule(before, grade, now, time.startOfToday());
        cards.save(cardId, after, c.isNew() ? now : c.introducedAt());
        cards.log(cardId, grade, now, json.writeValueAsString(before));
        List<String> events = c.queue().equals("MAIN") ? progress.update() : List.of();
        return new ReviewResult(after.intervalDays(), after.dueAt(), events);
    }

    @Transactional
    public void markGrammarIntroduced(String pointId) {
        jdbc.sql("update grammar_point set introduced_at = ? where id = ? and introduced_at is null")
                .params(time.now(), pointId).update();
    }

    // ---- practice queue (optional conversation cards) ----

    public Next nextPractice(int dialogueId) {
        progress.dialogueUnit(dialogueId).ifPresent(progress::requireUnlocked);
        long now = time.now();
        long today = time.startOfToday();
        List<CardRow> all = cards.practiceForDialogue(dialogueId);
        if (all.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No dialogue " + dialogueId);
        }
        Set<String> sourcesToday = sourcesIntroducedSince(all, today);
        long newToday = all.stream().filter(c -> !c.isNew() && c.introducedAt() >= today).count();
        int newLeft = (int) Math.max(0, props.limits().newPracticeCardsPerDay() - newToday);
        int dueNow = (int) all.stream().filter(c -> !c.isNew() && c.dueAt() <= now).count();
        Counts counts = new Counts(dueNow, 0, newLeft);
        Optional<CardRow> pick = due(all, now)
                .or(() -> newLeft > 0
                        ? all.stream().filter(c -> c.isNew() && !sourcesToday.contains(c.sourceKey())).findFirst()
                        : Optional.empty())
                .or(() -> all.stream().filter(c -> relearning(c) && c.dueAt() <= now + LEARN_AHEAD)
                        .min(Comparator.comparingLong(CardRow::dueAt)));
        if (pick.isPresent()) {
            return card(pick.get(), counts);
        }
        return new Next("DONE", null, null, null, counts,
                "Practice done for today. Come back tomorrow for more lines.", null, null);
    }

    // ---- views ----

    CardView view(CardRow c) {
        return new CardView(c.id(), c.type(), c.queue(), c.isNew(), c.unitId(),
                c.wordId() == null ? null : content.word(c.wordId()),
                c.toneItemId() == null ? null : content.tone(c.toneItemId()),
                c.grammarExampleId() == null ? null : content.exampleCard(c.grammarExampleId()),
                c.dialogueLineId() == null ? null : content.lineCard(c.dialogueLineId()));
    }
}
