package io.mugen.huayuan.review;

/** Computes a card's next state after a review. Pure: no clock, no database. */
public interface Scheduler {

    /**
     * @param state        the current state (repetitions 0 for a new card)
     * @param now          the review time
     * @param startOfToday local midnight of the review day; day intervals count from it
     */
    ReviewState schedule(ReviewState state, Grade grade, long now, long startOfToday);
}
