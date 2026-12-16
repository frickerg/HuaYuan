package io.mugen.huayuan.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.mugen.huayuan.dev.DemoController;
import io.mugen.huayuan.dialogue.DialogueController;
import io.mugen.huayuan.unit.UnitController;
import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.progress.ProgressService.UnitState;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:path")
class LearningPathTest {

    @Autowired
    ReviewService reviews;
    @Autowired
    ProgressService progress;
    @Autowired
    DemoController demo;
    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void reset() {
        demo.reset();
    }

    /** Works through sessions, grading GOOD, skipping a day whenever the session is done. */
    private void studyUntil(java.util.function.BooleanSupplier done) {
        for (int day = 0; day < 30 && !done.getAsBoolean(); day++) {
            for (int i = 0; i < 500 && !done.getAsBoolean(); i++) {
                var next = reviews.next();
                switch (next.kind()) {
                    case "UNIT_INTRO" -> progress.markIntroSeen();
                    case "GRAMMAR_INTRO" -> reviews.markGrammarIntroduced(next.grammarPoint().id());
                    case "CARD" -> {
                        assertThat(next.card().queue()).isEqualTo("MAIN");
                        reviews.grade(next.card().id(), Grade.GOOD);
                    }
                    default -> i = 500;
                }
            }
            demo.nextDay();
        }
    }

    @Test
    void unitOneMovesFromVocabularyToGrammarToComplete() {
        studyUntil(() -> progress.get().currentStep().equals("GRAMMAR"));
        assertThat(progress.get().currentUnitId()).isEqualTo(1);
        assertThat(progress.state(0)).isEqualTo(UnitState.COMPLETE);
        assertThat(progress.state(1)).isEqualTo(UnitState.CURRENT);

        studyUntil(() -> progress.isComplete(1));
        assertThat(progress.state(1)).isEqualTo(UnitState.COMPLETE);
        int practiceIntroduced = jdbc.sql("""
                select count(*) from card c join review_state s on s.card_id = c.id
                where c.queue = 'PRACTICE' and s.introduced_at is not null""").query(Integer.class).single();
        assertThat(practiceIntroduced).as("no conversation activity was needed").isZero();
    }

    @Test
    void browsingAheadNeverChangesProgress(@Autowired UnitController units, @Autowired DialogueController dialogues) {
        var before = progress.get();
        assertThat(before.currentUnitId()).isZero();

        // open unit 1 before reaching it: introduction, words, grammar, conversation, quiz, practice cards
        var unit = units.unit(1);
        assertThat(unit.words()).isNotEmpty();
        assertThat(unit.grammar()).isNotEmpty();
        var dialogue = dialogues.dialogue(unit.dialogueId());
        dialogues.listened(dialogue.id());
        dialogues.quiz(dialogue.id(), new DialogueController.QuizRequest(java.util.List.of(0, 0, 1, 0, 1)));
        var practice = reviews.nextPractice(dialogue.id());
        assertThat(practice.kind()).isEqualTo("CARD");
        reviews.grade(practice.card().id(), Grade.GOOD);

        assertThat(progress.get()).isEqualTo(before);
        assertThat(progress.state(1)).isEqualTo(UnitState.UPCOMING);
        int mainIntroduced = jdbc.sql("""
                select count(*) from card c join review_state s on s.card_id = c.id
                where c.queue = 'MAIN' and s.introduced_at is not null""").query(Integer.class).single();
        assertThat(mainIntroduced).isZero();
        int grammarIntroduced = jdbc.sql("select count(*) from grammar_point where introduced_at is not null")
                .query(Integer.class).single();
        assertThat(grammarIntroduced).isZero();
    }

    @Test
    void productionCardsWaitForFourDayRecognitionIntervals() {
        studyUntil(() -> progress.get().currentStep().equals("GRAMMAR"));
        var rows = jdbc.sql("""
                select c.source_key, s.introduced_at, s.interval_days, c.type from card c
                join review_state s on s.card_id = c.id where c.type = 'MEANING_TO_HANZI'
                and s.introduced_at is not null""").query((rs, n) -> rs.getString(1)).list();
        for (String source : rows) {
            int minInterval = jdbc.sql("""
                    select min(s.interval_days) from card c join review_state s on s.card_id = c.id
                    where c.source_key = ? and c.type in ('HANZI_TO_MEANING', 'AUDIO_TO_HANZI')""")
                    .param(source).query(Integer.class).single();
            assertThat(minInterval).as(source).isGreaterThanOrEqualTo(4);
        }
    }
}
