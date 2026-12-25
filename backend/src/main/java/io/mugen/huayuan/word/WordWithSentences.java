package io.mugen.huayuan.word;

import java.util.List;

public record WordWithSentences(String hanzi, List<String> sentences) {
    static WordWithSentences from(Word word) {
        return new WordWithSentences(
                word.getHanzi(),
                word.getSentences().stream().map(ExampleSentence::getHanzi).toList()
        );
    }
}
