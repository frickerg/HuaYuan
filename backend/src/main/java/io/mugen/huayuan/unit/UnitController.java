package io.mugen.huayuan.unit;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

import io.mugen.huayuan.content.ContentService;
import io.mugen.huayuan.content.Views.*;
import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.progress.ProgressService.UnitState;

@RestController
@RequestMapping("/api")
public class UnitController {

    public record PathUnit(int id, int position, String title, UnitState state, String currentStep,
                           int introduced, int total, int wordCount, Integer dialogueId, boolean quizPassed) {
    }

    public record UnitDetail(UnitIntro unit, UnitState state, String currentStep, boolean quizPassed,
                             List<WordView> words,
                             List<ToneView> tones, List<GrammarPointView> grammar, Integer dialogueId,
                             String dialogueTitle) {
    }

    public record LibraryEntry(UnitIntro unit, long completedAt, Integer dialogueId, String dialogueTitle,
                               int wordCount, int grammarCount, Long lastListenedAt, Integer lastScore,
                               Integer lastTotal) {
    }

    private final ContentService content;
    private final ProgressService progress;
    private final JdbcClient jdbc;

    public UnitController(ContentService content, ProgressService progress, JdbcClient jdbc) {
        this.content = content;
        this.progress = progress;
        this.jdbc = jdbc;
    }

    @GetMapping("/path")
    public List<PathUnit> path() {
        var p = progress.get();
        return content.units().stream().map(u -> {
            UnitState state = progress.state(u.id());
            String step = state == UnitState.CURRENT ? p.currentStep() : null;
            int[] done = step == null ? new int[] {0, 0} : progress.stepProgress(u.id(), step);
            return new PathUnit(u.id(), u.position(), u.title(), state, step, done[0], done[1],
                    content.wordCount(u.id()), dialogueId(u.id()).orElse(null), progress.quizPassed(u.id()));
        }).toList();
    }

    @GetMapping("/units/{id}")
    public UnitDetail unit(@PathVariable int id) {
        UnitIntro intro = content.unitIntro(id);
        progress.requireUnlocked(id);
        UnitState state = progress.state(id);
        List<GrammarPointView> grammar = content.grammarPoints(id);
        Integer dialogueId = dialogueId(id).orElse(null);
        String title = dialogueId == null ? null
                : jdbc.sql("select title from dialogue where id = ?").param(dialogueId).query(String.class).single();
        return new UnitDetail(intro, state, state == UnitState.CURRENT ? progress.get().currentStep() : null,
                progress.quizPassed(id),
                content.words(id), content.tones(id), grammar, dialogueId, title);
    }

    @GetMapping("/library")
    public List<LibraryEntry> library() {
        return content.units().stream().filter(u -> progress.isComplete(u.id())).map(u -> {
            Integer dialogueId = dialogueId(u.id()).orElse(null);
            String title = null;
            Long listened = null;
            Integer score = null;
            Integer total = null;
            if (dialogueId != null) {
                title = jdbc.sql("select title from dialogue where id = ?").param(dialogueId).query(String.class)
                        .single();
                listened = jdbc.sql("select listened_at from dialogue_listen where dialogue_id = ? "
                        + "order by listened_at desc limit 1").param(dialogueId).query(Long.class).optional()
                        .orElse(null);
                record Score(int score, int total) {
                }
                Optional<Score> last = jdbc.sql("select score, total from quiz_attempt where dialogue_id = ? "
                        + "order by taken_at desc limit 1").param(dialogueId).query(Score.class).optional();
                score = last.map(Score::score).orElse(null);
                total = last.map(Score::total).orElse(null);
            }
            return new LibraryEntry(u, progress.completedAt(u.id()).orElseThrow(), dialogueId, title,
                    content.wordCount(u.id()), content.grammarCount(u.id()), listened, score, total);
        }).toList();
    }

    private Optional<Integer> dialogueId(int unitId) {
        return jdbc.sql("select id from dialogue where unit_id = ?").param(unitId).query(Integer.class).optional();
    }
}
