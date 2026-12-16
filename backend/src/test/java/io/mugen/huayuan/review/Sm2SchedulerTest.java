package io.mugen.huayuan.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Sm2SchedulerTest {

    static final long DAY = 86_400_000L;
    final Sm2Scheduler scheduler = new Sm2Scheduler();
    final ReviewState fresh = new ReviewState(0, 2.5, 0, 0, 0);
    final long today = 100 * DAY;
    final long now = today + 3_600_000L;

    @Test
    void goodOnANewCardIsDueTomorrowThenInThreeDays() {
        ReviewState first = scheduler.schedule(fresh, Grade.GOOD, now, today);
        assertThat(first.intervalDays()).isEqualTo(1);
        assertThat(first.dueAt()).isEqualTo(today + DAY);
        ReviewState second = scheduler.schedule(first, Grade.GOOD, now, today);
        assertThat(second.intervalDays()).isEqualTo(3);
    }

    @Test
    void goodMultipliesTheIntervalByEase() {
        ReviewState s = new ReviewState(3, 2.5, 2, 0, 0);
        assertThat(scheduler.schedule(s, Grade.GOOD, now, today).intervalDays()).isEqualTo(8);
    }

    @Test
    void againResetsAndCountsALapseOnAKnownCard() {
        ReviewState s = new ReviewState(8, 2.5, 3, 0, 0);
        ReviewState after = scheduler.schedule(s, Grade.AGAIN, now, today);
        assertThat(after.intervalDays()).isZero();
        assertThat(after.repetitions()).isZero();
        assertThat(after.lapses()).isEqualTo(1);
        assertThat(after.ease()).isEqualTo(2.3);
        assertThat(after.dueAt()).isEqualTo(now + 60_000L);
    }

    @Test
    void hardLowersEaseAndEasyRaisesIt() {
        ReviewState s = new ReviewState(10, 2.5, 3, 0, 0);
        ReviewState hard = scheduler.schedule(s, Grade.HARD, now, today);
        assertThat(hard.intervalDays()).isEqualTo(12);
        assertThat(hard.ease()).isEqualTo(2.35);
        ReviewState easy = scheduler.schedule(s, Grade.EASY, now, today);
        assertThat(easy.intervalDays()).isEqualTo(33);
        assertThat(easy.ease()).isEqualTo(2.65);
    }

    @Test
    void easeNeverDropsBelowTheMinimum() {
        ReviewState s = new ReviewState(1, 1.3, 2, 0, 0);
        assertThat(scheduler.schedule(s, Grade.AGAIN, now, today).ease()).isEqualTo(1.3);
    }
}
