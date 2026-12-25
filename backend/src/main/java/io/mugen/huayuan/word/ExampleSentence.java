package io.mugen.huayuan.word;

import jakarta.persistence.*;

@Entity
public class ExampleSentence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "word_id", nullable = false)
    private Word word;

    private String hanzi;
    private String meaning;

    protected ExampleSentence() {}

    public String getHanzi() { return hanzi; }
}
