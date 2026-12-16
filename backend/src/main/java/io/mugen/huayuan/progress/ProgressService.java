package io.mugen.huayuan.progress;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.common.HuaYuanProperties;
import io.mugen.huayuan.common.TimeService;
import io.mugen.huayuan.content.ContentImporter;
import io.mugen.huayuan.content.ContentService;

/**
 * The learning path. Steps: TONES (unit 0), VOCABULARY, GRAMMAR; DONE when the last unit is complete.
 * A step ends when all its recognition cards have been introduced (shown once), not mastered.
 * A unit is complete when its last step ends.
 * Locks: the first unit is open. Every other unit opens when the previous unit's conversation test is passed
 * (huayuan.quiz-pass-percent), or, for a unit without a conversation (unit 0), when the previous unit is complete.
 * A unit whose cards are all introduced but whose test isn't passed yet waits in step QUIZ: reviews continue,
 * no new cards come, and passing the test moves the path on. A locked unit can't be opened at all.
 */
@Service
public class ProgressService {

    public enum UnitState { LOCKED, OPEN, CURRENT, COMPLETE }

    public record Progress(int currentUnitId, String currentStep, boolean introSeen, int dayOffset) {
    }

    private final JdbcClient jdbc;
    private final TimeService time;
    private final ContentImporter importer;
    private final HuaYuanProperties props;
    private final ContentService content;

    public ProgressService(JdbcClient jdbc, TimeService time, ContentImporter importer, HuaYuanProperties props,
                           ContentService content) {
        this.props = props;
        this.content = content;
        this.jdbc = jdbc;
        this.time = time;
        this.importer = importer;
    }

    public Progress get() {
        return jdbc.sql("select current_unit_id, current_step, intro_seen, day_offset from learning_progress "
                + "where id = 1").query(Progress.class).single();
    }

    public UnitState state(int unitId) {
        if (isComplete(unitId)) {
            return UnitState.COMPLETE;
        }
        if (get().currentUnitId() == unitId) {
            return UnitState.CURRENT;
        }
        return isUnlocked(unitId) ? UnitState.OPEN : UnitState.LOCKED;
    }

    public boolean isUnlocked(int unitId) {
        Optional<Integer> previous = jdbc.sql("select u.id from unit u where " + content.enabledUnitSql()
                        + " and u.position < (select position from unit where id = ?) order by u.position desc limit 1")
                .param(unitId).query(Integer.class).optional();
        if (previous.isEmpty()) {
            return true;
        }
        return dialogueOf(previous.get()).isPresent() ? quizPassed(previous.get()) : isComplete(previous.get());
    }

    /** Throws 403 when the unit is locked. */
    public void requireUnlocked(int unitId) {
        if (!content.isEnabled(unitId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unit " + unitId + " is switched off.");
        }
        if (!isUnlocked(unitId)) {
            int position = jdbc.sql("select position from unit where id = ?").param(unitId).query(Integer.class)
                    .single();
            int previous = jdbc.sql("select u.id from unit u where " + content.enabledUnitSql()
                    + " and u.position < ? order by u.position desc limit 1").param(position).query(Integer.class).single();
            String how = dialogueOf(previous).isPresent()
                    ? "pass the conversation test of unit " + (position - 1)
                    : "finish unit " + (position - 1);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unit " + position + " is locked: " + how
                    + " to open it.");
        }
    }

    public boolean quizPassed(int unitId) {
        return dialogueOf(unitId).map(d -> jdbc.sql("select count(*) from quiz_attempt "
                        + "where dialogue_id = ? and score * 100 >= total * ?")
                .params(d, props.quizPassPercent()).query(Integer.class).single() > 0).orElse(false);
    }

    /** Correct answers needed to pass a test of this many questions. */
    public int passScore(int total) {
        return (total * props.quizPassPercent() + 99) / 100;
    }

    public Optional<Integer> dialogueOf(int unitId) {
        return jdbc.sql("select id from dialogue where unit_id = ?").param(unitId).query(Integer.class).optional();
    }

    public Optional<Integer> dialogueUnit(int dialogueId) {
        return jdbc.sql("select unit_id from dialogue where id = ?").param(dialogueId).query(Integer.class)
                .optional();
    }

    public Optional<Integer> nextUnit(int unitId) {
        return jdbc.sql("select u.id from unit u where " + content.enabledUnitSql()
                + " and u.position > (select position from unit where id = ?) order by u.position limit 1")
                .param(unitId).query(Integer.class).optional();
    }

    public boolean isComplete(int unitId) {
        return jdbc.sql("select count(*) from unit_completion where unit_id = ?").param(unitId)
                .query(Integer.class).single() > 0;
    }

    public Optional<Long> completedAt(int unitId) {
        return jdbc.sql("select completed_at from unit_completion where unit_id = ?").param(unitId)
                .query(Long.class).optional();
    }

    public void markIntroSeen() {
        jdbc.sql("update learning_progress set intro_seen = true where id = 1").update();
    }

    /** Introduced / total recognition cards of the current step. */
    public int[] stepProgress(int unitId, String step) {
        List<String> types = typesOf(step);
        if (types.isEmpty()) {
            return new int[] {0, 0};
        }
        String in = "'" + String.join("','", types) + "'";
        int total = jdbc.sql("select count(*) from card where unit_id = ? and type in (" + in + ")")
                .param(unitId).query(Integer.class).single();
        int introduced = jdbc.sql("select count(*) from card c join review_state s on s.card_id = c.id "
                        + "where c.unit_id = ? and s.introduced_at is not null and c.type in (" + in + ")")
                .param(unitId).query(Integer.class).single();
        return new int[] {introduced, total};
    }

    private static List<String> typesOf(String step) {
        return switch (step) {
            case "TONES" -> List.of("TONE_LISTEN");
            case "VOCABULARY" -> List.of("HANZI_TO_MEANING", "AUDIO_TO_HANZI");
            case "GRAMMAR" -> List.of("GRAMMAR_MEANING", "GRAMMAR_CLOZE");
            default -> List.of();
        };
    }

    /** A learner on a unit that is now switched off (the tone unit) moves to the first unit that is on. */
    @Transactional
    public void skipSwitchedOffUnit() {
        Progress p = get();
        if (content.isEnabled(p.currentUnitId())) {
            return;
        }
        Optional<Integer> next = nextUnit(p.currentUnitId());
        if (next.isPresent()) {
            moveTo(next.get());
        }
    }

    /** Moves the path forward as far as the introduced cards allow. Returns what happened, for the UI. */
    @Transactional
    public List<String> update() {
        skipSwitchedOffUnit();
        List<String> events = new java.util.ArrayList<>();
        for (int guard = 0; guard < 10; guard++) {
            Progress p = get();
            if (p.currentStep().equals("DONE")) {
                break;
            }
            if (p.currentStep().equals("QUIZ")) {
                Optional<Integer> next = nextUnit(p.currentUnitId());
                if (next.isPresent() && isUnlocked(next.get())) {
                    moveTo(next.get());
                    events.add("UNIT_UNLOCKED:" + next.get());
                    continue;
                }
                break;
            }
            int[] done = stepProgress(p.currentUnitId(), p.currentStep());
            if (done[0] < done[1]) {
                break;
            }
            String next = nextStep(p.currentUnitId(), p.currentStep());
            if (next != null) {
                setStep(p.currentUnitId(), next);
                events.add("STEP:" + next);
            } else {
                complete(p.currentUnitId());
                events.add("UNIT_COMPLETE:" + p.currentUnitId());
            }
        }
        return events;
    }

    private String nextStep(int unitId, String step) {
        List<String> order = List.of("TONES", "VOCABULARY", "GRAMMAR");
        for (int i = order.indexOf(step) + 1; i < order.size(); i++) {
            if (stepProgress(unitId, order.get(i))[1] > 0) {
                return order.get(i);
            }
        }
        return null;
    }

    private void setStep(int unitId, String step) {
        jdbc.sql("update learning_progress set current_unit_id = ?, current_step = ? where id = 1")
                .params(unitId, step).update();
    }

    private void complete(int unitId) {
        jdbc.sql("insert into unit_completion (unit_id, completed_at) values (?, ?)").params(unitId, time.now())
                .update();
        Optional<Integer> next = nextUnit(unitId);
        if (next.isEmpty()) {
            setStep(unitId, "DONE");
        } else if (isUnlocked(next.get())) {
            moveTo(next.get());
        } else {
            setStep(unitId, "QUIZ");
        }
    }

    private void moveTo(int unitId) {
        jdbc.sql("update learning_progress set current_unit_id = ?, current_step = ?, intro_seen = false where id = 1")
                .params(unitId, importer.firstStep(unitId)).update();
    }

    public Set<String> stepTypes(String step) {
        return Set.copyOf(typesOf(step));
    }
}
