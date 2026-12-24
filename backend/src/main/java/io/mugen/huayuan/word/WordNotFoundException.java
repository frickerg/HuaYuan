package io.mugen.huayuan.word;

public class WordNotFoundException extends RuntimeException {
    public WordNotFoundException(Long id) {
        super("Word " + id + " not found");
    }
}
