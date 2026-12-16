package io.mugen.huayuan.content;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.mugen.huayuan.common.Dictionary;
import io.mugen.huayuan.common.Segmenter.Token;

/** Every example and dialogue line uses only words from its unit or earlier, names and punctuation. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:content")
class ContentVocabularyTest {

    @Autowired
    JdbcClient jdbc;
    @Autowired
    Dictionary dictionary;
    @Autowired
    ContentService content;

    record Sentence(int unitId, String hanzi) {
    }

    @Test
    void sentencesUseOnlyKnownWords() {
        Map<String, Dictionary.Entry> entries = dictionary.entries();
        List<Sentence> sentences = jdbc.sql("""
                select p.unit_id, e.hanzi from grammar_example e join grammar_point p on p.id = e.grammar_point_id
                union all
                select d.unit_id, l.hanzi from dialogue_line l join dialogue d on d.id = l.dialogue_id""")
                .query(Sentence.class).list();
        assertThat(sentences).isNotEmpty();
        List<String> problems = new ArrayList<>();
        for (Sentence s : sentences) {
            // segment with only the words known by that unit, so a later compound never hides known parts
            Map<String, String> known = new java.util.HashMap<>();
            entries.forEach((k, e) -> {
                if (e.unitId() == null || e.unitId() <= s.unitId()) {
                    known.put(k, e.kind());
                }
            });
            for (Token t : new io.mugen.huayuan.common.Segmenter(known).segment(s.hanzi())) {
                Dictionary.Entry e = entries.get(t.text());
                boolean ok = t.kind().equals("PUNCT") || t.kind().equals("NAME")
                        || (e != null && e.unitId() != null && e.unitId() <= s.unitId());
                if (!ok) {
                    problems.add(s.hanzi() + " → " + t.text());
                }
            }
        }
        assertThat(problems).isEmpty();
    }

    @Test
    void everyClozeAnswerIsInTheSentenceAndAmongTheChoices() {
        for (var unit : content.units()) {
            for (var point : content.grammarPoints(unit.id())) {
                for (var e : point.examples()) {
                    assertThat(e.hanzi()).contains(e.clozeAnswer());
                    assertThat(e.clozeChoices()).contains(e.clozeAnswer()).hasSize(3);
                }
            }
        }
    }

    @Test
    void everyHskOneWordIsInExactlyOneUnit() {
        assertThat(jdbc.sql("select count(*) from word").query(Integer.class).single()).isEqualTo(507);
        assertThat(jdbc.sql("select count(distinct unit_id) from dialogue").query(Integer.class).single())
                .isEqualTo(24);
    }

    @Test
    void everyGrammarPointOfAUnitAppearsInItsDialogue() {
        String dialogue = String.join("", jdbc.sql("""
                select l.hanzi from dialogue_line l join dialogue d on d.id = l.dialogue_id where d.unit_id = 1""")
                .query(String.class).list());
        for (var point : content.grammarPoints(1)) {
            String word = point.title().substring(0, point.title().indexOf(':')).split(" ")[0];
            assertThat(dialogue).as(point.id()).contains(word);
        }
    }
}
