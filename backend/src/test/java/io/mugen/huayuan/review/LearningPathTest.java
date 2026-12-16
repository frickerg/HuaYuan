package io.mugen.huayuan.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.dev.DemoController;
import io.mugen.huayuan.dialogue.DialogueController;
import io.mugen.huayuan.unit.UnitController;
import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.progress.ProgressService.UnitState;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:path", "huayuan.demo-tools=true", "huayuan.tone-unit=true"})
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
    void lockedUnitsCannotBeOpened(@Autowired UnitController units, @Autowired DialogueController dialogues) {
        assertThat(progress.state(0)).isEqualTo(UnitState.CURRENT);
        assertThat(progress.state(1)).isEqualTo(UnitState.LOCKED);
        assertForbidden(() -> units.unit(1));
        int dialogueOne = progress.dialogueOf(1).orElseThrow();
        assertForbidden(() -> dialogues.dialogue(dialogueOne));
        assertForbidden(() -> dialogues.quiz(dialogueOne, new DialogueController.QuizRequest(List.of(0, 0, 0, 0))));
        assertForbidden(() -> reviews.nextPractice(dialogueOne));
    }

    @Test
    void passingTheConversationTestOpensTheNextUnit(@Autowired DialogueController dialogues) {
        // unit 0 has no conversation: finishing it opens unit 1
        studyUntil(() -> progress.isComplete(1));
        assertThat(progress.get().currentUnitId()).isEqualTo(1);
        assertThat(progress.get().currentStep()).isEqualTo("QUIZ");
        assertThat(progress.state(2)).isEqualTo(UnitState.LOCKED);

        // waiting for the test: no new cards, and the session points at the conversation
        int dialogueOne = progress.dialogueOf(1).orElseThrow();
        var next = reviews.next();
        while (next.kind().equals("CARD")) {
            assertThat(next.card().unitId()).isLessThanOrEqualTo(1);
            reviews.grade(next.card().id(), Grade.GOOD);
            next = reviews.next();
        }
        assertThat(next.kind()).isEqualTo("DONE");
        assertThat(next.dialogueId()).isEqualTo(dialogueOne);

        var right = dialogues.dialogue(dialogueOne).questions().stream().map(q -> correctAnswer(dialogueOne, q.position()))
                .toList();
        List<Integer> wrong = right.stream().map(i -> (i + 1) % 2).toList();
        var failed = dialogues.quiz(dialogueOne, new DialogueController.QuizRequest(wrong));
        assertThat(failed.passed()).isFalse();
        assertThat(progress.state(2)).isEqualTo(UnitState.LOCKED);

        var passed = dialogues.quiz(dialogueOne, new DialogueController.QuizRequest(right));
        assertThat(passed.passed()).isTrue();
        assertThat(passed.unlockedUnitId()).isEqualTo(2);
        assertThat(progress.get().currentUnitId()).isEqualTo(2);
        assertThat(progress.state(2)).isEqualTo(UnitState.CURRENT);
        assertThat(reviews.next().kind()).isEqualTo("UNIT_INTRO");
    }

    @Test
    void passingTheTestEarlyLetsTheNextUnitFollowStraightAway(@Autowired DialogueController dialogues) {
        studyUntil(() -> progress.get().currentUnitId() == 1);
        int dialogueOne = progress.dialogueOf(1).orElseThrow();
        var right = dialogues.dialogue(dialogueOne).questions().stream().map(q -> correctAnswer(dialogueOne, q.position()))
                .toList();
        dialogues.quiz(dialogueOne, new DialogueController.QuizRequest(right));
        assertThat(progress.state(2)).isEqualTo(UnitState.OPEN);
        assertThat(progress.get().currentUnitId()).as("cards of unit 1 still come first").isEqualTo(1);

        studyUntil(() -> progress.isComplete(1));
        assertThat(progress.get().currentUnitId()).isEqualTo(2);
    }

    private int correctAnswer(int dialogueId, int position) {
        return jdbc.sql("select answer_index from dialogue_question where dialogue_id = ? and position = ?")
                .params(dialogueId, position).query(Integer.class).single();
    }

    private static void assertForbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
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
