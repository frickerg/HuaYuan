package io.mugen.huayuan.dialogue;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.common.Dictionary;
import io.mugen.huayuan.common.TimeService;
import io.mugen.huayuan.content.ContentService;
import io.mugen.huayuan.content.Views.LineView;
import io.mugen.huayuan.progress.ProgressService;

/** A unit's conversation and its test. Passing the test (huayuan.quiz-pass-percent) opens the next unit. */
@RestController
@RequestMapping("/api/dialogues")
public class DialogueController {

    public record Token(String text, String kind, String pinyin, String meaning) {
    }

    public record Line(LineView line, List<Token> tokens) {
    }

    public record Question(int position, String question, List<String> choices) {
    }

    public record DialogueDetail(int id, int unitId, String unitTitle, String title, String topic, String setting,
                                 String speakerA, String speakerB, List<Line> lines, List<Question> questions) {
    }

    public record QuizRequest(List<Integer> answers) {
    }

    public record QuizResult(int score, int total, List<Integer> correctAnswers, boolean passed, int passScore,
                             Integer unlockedUnitId) {
    }

    private final JdbcClient jdbc;
    private final ContentService content;
    private final Dictionary dictionary;
    private final TimeService time;
    private final ProgressService progress;

    public DialogueController(JdbcClient jdbc, ContentService content, Dictionary dictionary, TimeService time,
                              ProgressService progress) {
        this.progress = progress;
        this.jdbc = jdbc;
        this.content = content;
        this.dictionary = dictionary;
        this.time = time;
    }

    record Row(int id, int unitId, String unitTitle, String title, String topic, String setting, String speakerA,
               String speakerB) {
    }

    private Row row(int id) {
        Row row = jdbc.sql("""
                select d.id, d.unit_id, u.title as unit_title, d.title, d.topic, d.setting, d.speaker_a, d.speaker_b
                from dialogue d join unit u on u.id = d.unit_id where d.id = ?""")
                .param(id).query(Row.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No dialogue " + id));
        progress.requireUnlocked(row.unitId());
        return row;
    }

    @GetMapping("/{id}")
    public DialogueDetail dialogue(@PathVariable int id) {
        Row d = row(id);
        var entries = dictionary.entries();
        var segmenter = dictionary.segmenter();
        List<Line> lines = jdbc.sql("select id from dialogue_line where dialogue_id = ? order by position")
                .param(id).query(Integer.class).list().stream()
                .map(lineId -> content.line(lineId).orElseThrow())
                .map(l -> new Line(l, segmenter.segment(l.hanzi()).stream().map(t -> {
                    var e = entries.get(t.text());
                    return new Token(t.text(), t.kind(), e == null ? null : e.pinyin(),
                            e == null ? null : e.meaning());
                }).toList()))
                .toList();
        List<Question> questions = jdbc.sql("""
                select position, question, choices from dialogue_question where dialogue_id = ? order by position""")
                .param(id)
                .query((rs, n) -> new Question(rs.getInt(1), rs.getString(2), content.stringList(rs.getString(3))))
                .list();
        return new DialogueDetail(d.id(), d.unitId(), d.unitTitle(), d.title(), d.topic(), d.setting(), d.speakerA(),
                d.speakerB(), lines, questions);
    }

    @PostMapping("/{id}/listened")
    public void listened(@PathVariable int id) {
        row(id);
        jdbc.sql("insert into dialogue_listen (dialogue_id, listened_at) values (?, ?)").params(id, time.now())
                .update();
    }

    /** Scores the test. A pass opens the next unit, and moves the path on if this unit's cards are done. */
    @PostMapping("/{id}/quiz")
    public QuizResult quiz(@PathVariable int id, @RequestBody QuizRequest request) {
        Row d = row(id);
        List<Integer> correct = jdbc.sql("""
                select answer_index from dialogue_question where dialogue_id = ? order by position""")
                .param(id).query(Integer.class).list();
        int score = 0;
        for (int i = 0; i < correct.size(); i++) {
            if (i < request.answers().size() && correct.get(i).equals(request.answers().get(i))) {
                score++;
            }
        }
        jdbc.sql("insert into quiz_attempt (dialogue_id, score, total, taken_at) values (?, ?, ?, ?)")
                .params(id, score, correct.size(), time.now()).update();
        boolean passed = score >= progress.passScore(correct.size());
        progress.update();
        Integer unlocked = passed ? progress.nextUnit(d.unitId()).orElse(null) : null;
        return new QuizResult(score, correct.size(), correct, passed, progress.passScore(correct.size()), unlocked);
    }
}
