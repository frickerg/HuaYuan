package io.mugen.huayuan.review;

public enum CardType {
    TONE_LISTEN(false),
    HANZI_TO_MEANING(false),
    AUDIO_TO_HANZI(false),
    MEANING_TO_HANZI(true),
    GRAMMAR_MEANING(false),
    GRAMMAR_CLOZE(false),
    GRAMMAR_PRODUCE(true),
    LINE_LISTEN(false),
    LINE_RESPOND(false),
    LINE_PRODUCE(false);

    /** Production cards wait until the recognition cards of the same source are known (TODO.md, task 5). */
    public final boolean production;

    CardType(boolean production) {
        this.production = production;
    }
}
