package io.mugen.huayuan.review;

import org.springframework.stereotype.Component;

/** SM-2, with Anki-style first intervals (1 then 3 days) and a short relearning step after AGAIN. */
@Component
public class Sm2Scheduler implements Scheduler {

    static final long DAY = 86_400_000L;
    static final long RELEARN_DELAY = 60_000L;
    static final double MIN_EASE = 1.3;

    @Override
    public ReviewState schedule(ReviewState s, Grade grade, long now, long startOfToday) {
        double ease = s.ease();
        int interval;
        switch (grade) {
            case AGAIN -> {
                return new ReviewState(0, Math.max(MIN_EASE, ease - 0.2), 0,
                        s.repetitions() > 0 ? s.lapses() + 1 : s.lapses(), now + RELEARN_DELAY);
            }
            case HARD -> {
                interval = s.repetitions() == 0 ? 1 : Math.max(1, (int) Math.round(s.intervalDays() * 1.2));
                ease = Math.max(MIN_EASE, ease - 0.15);
            }
            case GOOD -> interval = switch (s.repetitions()) {
                case 0 -> 1;
                case 1 -> 3;
                default -> Math.max(s.intervalDays() + 1, (int) Math.round(s.intervalDays() * ease));
            };
            case EASY -> {
                interval = s.repetitions() == 0 ? 4
                        : Math.max(s.intervalDays() + 1, (int) Math.round(s.intervalDays() * ease * 1.3));
                ease = ease + 0.15;
            }
            default -> throw new IllegalArgumentException(grade.name());
        }
        return new ReviewState(interval, ease, s.repetitions() + 1, s.lapses(), startOfToday + interval * DAY);
    }
}
