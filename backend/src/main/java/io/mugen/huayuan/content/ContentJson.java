package io.mugen.huayuan.content;

import java.util.List;
import java.util.Map;

/** The shape of content/units.json. */
public record ContentJson(List<NameJson> names, List<UnitJson> units) {

    public record NameJson(String hanzi, String pinyin, String note) {
    }

    public record UnitJson(int position, String title, IntroJson intro, List<ToneJson> toneItems,
                           List<WordJson> words, List<GrammarJson> grammar, DialogueJson dialogue) {
    }

    public record IntroJson(String what, String culture, String pronunciation) {
    }

    public record ToneJson(String id, String group, String hanzi, String pinyin, List<Integer> spokenTones,
                           List<Integer> writtenTones, String meaning, boolean hskWord, String note) {
    }

    public record WordJson(String hanzi, String pinyin, String pinyinNumbered, String meaning,
                           String partOfSpeech, String note) {
    }

    public record GrammarJson(String id, String title, String pattern, String contrastGroup, String explanation,
                              List<ExampleJson> examples) {
    }

    public record ExampleJson(String hanzi, String pinyin, String translation, String note, ClozeJson cloze) {
    }

    public record ClozeJson(String answer, List<String> choices) {
    }

    public record DialogueJson(String title, String topic, String setting, Map<String, String> speakers,
                               List<LineJson> lines, List<QuestionJson> questions) {
    }

    public record LineJson(int position, String speaker, String hanzi, String pinyin, String translation) {
    }

    public record QuestionJson(String question, List<String> choices, int answerIndex) {
    }
}
