package io.mugen.huayuan.review;

/** The scheduling part of a card. Times are epoch millis. */
public record ReviewState(int intervalDays, double ease, int repetitions, int lapses, long dueAt) {
}
