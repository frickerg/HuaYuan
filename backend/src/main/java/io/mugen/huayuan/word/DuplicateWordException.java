package io.mugen.huayuan.word;

public class DuplicateWordException extends RuntimeException {
    public DuplicateWordException(String hanzi) {
        super("Word " + hanzi + " already exists");
    }
}
