package io.mugen.huayuan.content;

import java.util.List;

/** Read models sent to the frontend. */
public final class Views {

    private Views() {
    }

    public record Sentence(String hanzi, String pinyin, String translation) {
    }

    public record WordView(int id, int unitId, String hanzi, String pinyin, String meaning, String partOfSpeech,
                           String note, Sentence example) {
    }

    public record ToneView(String id, String group, String hanzi, String pinyin, List<Integer> spokenTones,
                           List<Integer> writtenTones, String meaning, String note) {
    }

    public record ExampleView(int id, String hanzi, String pinyin, String translation, String note,
                              String clozeAnswer, List<String> clozeChoices) {
    }

    public record GrammarPointView(String id, int unitId, String title, String pattern, String explanation,
                                   String contrastGroup, boolean introduced, List<ExampleView> examples) {
    }

    /** A grammar example with its point, for a card. */
    public record ExampleCard(ExampleView example, GrammarPointView point) {
    }

    public record LineView(int id, int position, String speaker, String speakerName, String hanzi, String pinyin,
                           String translation) {
    }

    public record LineCard(LineView line, LineView previous, int dialogueId, String dialogueTitle) {
    }

    public record UnitIntro(int id, int position, String title, String what, String culture,
                            String pronunciation) {
    }
}
