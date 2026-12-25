package io.mugen.huayuan.word;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
public class Word {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String hanzi;

    @Column(nullable = false)
    private String pinyin;

    @Column(nullable = false)
    private String meaning;

    @OneToMany(mappedBy = "word")
    private List<ExampleSentence> sentences = new ArrayList<>();

    protected Word() {}

    public Word(String hanzi, String pinyin, String meaning) {
        this.hanzi = hanzi;
        this.pinyin = pinyin;
        this.meaning = meaning;
    }

    public Long getId() {
        return id;
    }

    public String getHanzi() {
        return hanzi;
    }

    public String getPinyin() {
        return pinyin;
    }

    public String getMeaning() {
        return meaning;
    }

    public List<ExampleSentence> getSentences() {
        return sentences;
    }
}
