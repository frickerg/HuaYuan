package io.mugen.huayuan.word;

public record WordResponse (Long id, String hanzi, String pinyin, String meaning) {

    static WordResponse from(Word word) {
        return new WordResponse(word.getId(), word.getHanzi(), word.getPinyin(), word.getMeaning());
    }
}
