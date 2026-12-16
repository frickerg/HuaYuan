package io.mugen.huayuan.review;

/** A card joined with its review state. */
public record CardRow(int id, String type, String queue, int unitId, String itemKey, String sourceKey,
                      Integer wordId, String toneItemId, Integer grammarExampleId, Integer dialogueLineId,
                      Long dueAt, int intervalDays, double ease, int repetitions, int lapses, Long introducedAt) {

    public CardType cardType() {
        return CardType.valueOf(type);
    }

    public boolean isNew() {
        return introducedAt == null;
    }

    public ReviewState state() {
        return new ReviewState(intervalDays, ease, repetitions, lapses, dueAt == null ? 0 : dueAt);
    }
}
