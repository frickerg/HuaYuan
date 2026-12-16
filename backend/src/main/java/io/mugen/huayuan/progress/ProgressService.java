package io.mugen.huayuan.progress;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.mugen.huayuan.common.TimeService;
import io.mugen.huayuan.content.ContentImporter;

/**
 * The learning path. Steps: TONES (unit 0), VOCABULARY, GRAMMAR; DONE when the last unit is complete.
 * A step ends when all its recognition cards have been introduced (shown once), not mastered.
 * A unit is complete when its last step ends.
 * Every unit can be browsed at any time (introduction, words, grammar, conversation, quiz, practice): browsing
 * ahead never changes progress, which moves only through the main review queue.
 */
@Service
public class ProgressService {

    public enum UnitState { UPCOMING, CURRENT, COMPLETE }

    public record Progress(int currentUnitId, String currentStep, boolean introSeen, int dayOffset) {
    }

    private final JdbcClient jdbc;
    private final TimeService time;
    private final ContentImporter importer;

    public ProgressService(JdbcClient jdbc, TimeService time, ContentImporter importer) {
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
        return get().currentUnitId() == unitId ? UnitState.CURRENT : UnitState.UPCOMING;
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

    /** Moves the path forward as far as the introduced cards allow. Returns what happened, for the UI. */
    @Transactional
    public List<String> update() {
        List<String> events = new java.util.ArrayList<>();
        for (int guard = 0; guard < 10; guard++) {
            Progress p = get();
            if (p.currentStep().equals("DONE")) {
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
        Optional<Integer> next = jdbc.sql("select id from unit where position > (select position from unit "
                + "where id = ?) order by position limit 1").param(unitId).query(Integer.class).optional();
        if (next.isPresent()) {
            jdbc.sql("update learning_progress set current_unit_id = ?, current_step = ?, intro_seen = false "
                    + "where id = 1").params(next.get(), importer.firstStep(next.get())).update();
        } else {
            setStep(unitId, "DONE");
        }
    }

    public Set<String> stepTypes(String step) {
        return Set.copyOf(typesOf(step));
    }
}
