package io.mugen.huayuan.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.progress.ProgressService;
import io.mugen.huayuan.progress.ProgressService.UnitState;
import io.mugen.huayuan.unit.UnitController;

/** The default: unit 0 (sounds and tones) is switched off, and the path starts at unit 1. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:tonesoff")
class ToneUnitOffTest {

    @Autowired
    ProgressService progress;
    @Autowired
    ReviewService reviews;
    @Autowired
    UnitController units;
    @Autowired
    JdbcClient jdbc;

    @Test
    void pathStartsAtUnitOneAndToneCardsNeverCome() {
        assertThat(progress.get().currentUnitId()).isEqualTo(1);
        assertThat(units.path()).extracting(UnitController.PathUnit::id).doesNotContain(0).first().isEqualTo(1);
        assertThat(progress.state(1)).isEqualTo(UnitState.CURRENT);
        assertThatThrownBy(() -> units.unit(0)).isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        // a tone card introduced before the switch, and due now, is never served
        jdbc.sql("""
                update review_state set introduced_at = 1, due_at = 1, interval_days = 1
                where card_id = (select min(id) from card where type = 'TONE_LISTEN')""").update();
        var next = reviews.next();
        assertThat(next.kind()).isEqualTo("UNIT_INTRO");
        assertThat(next.unit().id()).isEqualTo(1);
        progress.markIntroSeen();
        for (int i = 0; i < 30; i++) {
            next = reviews.next();
            if (!next.kind().equals("CARD")) {
                break;
            }
            assertThat(next.card().type()).isNotEqualTo("TONE_LISTEN");
            reviews.grade(next.card().id(), Grade.GOOD);
        }
    }
}
