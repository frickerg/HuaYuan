package io.mugen.huayuan.content;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.mugen.huayuan.common.Dictionary;
import io.mugen.huayuan.common.Segmenter;
import io.mugen.huayuan.content.Views.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Loads content (units, words, tones, grammar, dialogues) as read models. */
@Service
public class ContentService {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Dictionary dictionary;

    private final io.mugen.huayuan.common.HuaYuanProperties props;

    public ContentService(JdbcClient jdbc, JsonMapper json, Dictionary dictionary,
                          io.mugen.huayuan.common.HuaYuanProperties props) {
        this.props = props;
        this.jdbc = jdbc;
        this.json = json;
        this.dictionary = dictionary;
    }

    public UnitIntro unitIntro(int unitId) {
        return jdbc.sql("""
                select id, position, title, intro_what as what, intro_culture as culture,
                       intro_pronunciation as pronunciation from unit where id = ?""")
                .param(unitId).query(UnitIntro.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No unit " + unitId));
    }

    /** Units switched off by configuration: the tone unit when huayuan.tone-unit is false. */
    public boolean isEnabled(int unitId) {
        return props.toneUnit() || jdbc.sql("select count(*) from tone_item where unit_id = ?").param(unitId)
                .query(Integer.class).single() == 0;
    }

    /** SQL condition on unit u: true for units that are switched on. */
    public String enabledUnitSql() {
        return props.toneUnit() ? "1 = 1" : "not exists (select 1 from tone_item ti where ti.unit_id = u.id)";
    }

    public List<UnitIntro> units() {
        return jdbc.sql("select u.id, u.position, u.title, u.intro_what as what, u.intro_culture as culture, "
                        + "u.intro_pronunciation as pronunciation from unit u where " + enabledUnitSql()
                        + " order by u.position")
                .query(UnitIntro.class).list();
    }

    public List<WordView> words(int unitId) {
        List<Integer> ids = jdbc.sql("select id from word where unit_id = ? order by frequency_rank")
                .param(unitId).query(Integer.class).list();
        return ids.stream().map(this::word).toList();
    }

    public int wordCount(int unitId) {
        return jdbc.sql("select count(*) from word where unit_id = ?").param(unitId).query(Integer.class).single();
    }

    public int grammarCount(int unitId) {
        return jdbc.sql("select count(*) from grammar_point where unit_id = ?").param(unitId)
                .query(Integer.class).single();
    }

    public WordView word(int id) {
        return jdbc.sql("select id, unit_id, hanzi, pinyin, meaning, part_of_speech, note from word where id = ?")
                .param(id)
                .query((rs, n) -> new WordView(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), exampleFor(rs.getString(3), rs.getInt(2))))
                .single();
    }

    /** The shortest sentence from the word's unit or earlier that contains it as a whole word. */
    private Sentence exampleFor(String hanzi, int unitId) {
        Segmenter segmenter = dictionary.segmenter();
        List<Sentence> candidates = jdbc.sql("""
                select e.hanzi, e.pinyin, e.translation from grammar_example e
                join grammar_point p on p.id = e.grammar_point_id where p.unit_id <= ?
                union all
                select l.hanzi, l.pinyin, l.translation from dialogue_line l
                join dialogue d on d.id = l.dialogue_id where d.unit_id <= ?""")
                .params(unitId, unitId).query(Sentence.class).list();
        return candidates.stream()
                .filter(s -> s.hanzi().length() > hanzi.length() + 1)
                .filter(s -> segmenter.segment(s.hanzi()).stream().anyMatch(t -> t.text().equals(hanzi)))
                .min(Comparator.comparingInt(s -> s.hanzi().length()))
                .orElse(null);
    }

    public List<ToneView> tones(int unitId) {
        return jdbc.sql("select id from tone_item where unit_id = ? order by position").param(unitId)
                .query(String.class).list().stream().map(this::tone).toList();
    }

    public ToneView tone(String id) {
        return jdbc.sql("""
                select id, grp, hanzi, pinyin, spoken_tones, written_tones, meaning, note
                from tone_item where id = ?""")
                .param(id)
                .query((rs, n) -> new ToneView(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        toneList(rs.getString(5)), toneList(rs.getString(6)), rs.getString(7), rs.getString(8)))
                .single();
    }

    private static List<Integer> toneList(String csv) {
        return csv == null ? null : Arrays.stream(csv.split(",")).map(Integer::valueOf).toList();
    }

    public List<GrammarPointView> grammarPoints(int unitId) {
        return jdbc.sql("select id from grammar_point where unit_id = ? order by position").param(unitId)
                .query(String.class).list().stream().map(this::grammarPoint).toList();
    }

    public GrammarPointView grammarPoint(String id) {
        List<ExampleView> examples = jdbc.sql("""
                select id, hanzi, pinyin, translation, note, cloze_answer, cloze_choices
                from grammar_example where grammar_point_id = ? order by position""")
                .param(id)
                .query((rs, n) -> new ExampleView(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), stringList(rs.getString(7))))
                .list();
        return jdbc.sql("""
                select id, unit_id, title, pattern, explanation, contrast_group, introduced_at
                from grammar_point where id = ?""")
                .param(id)
                .query((rs, n) -> new GrammarPointView(rs.getString(1), rs.getInt(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6), rs.getObject(7) != null, examples))
                .optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No grammar point " + id));
    }

    public ExampleCard exampleCard(int exampleId) {
        String pointId = jdbc.sql("select grammar_point_id from grammar_example where id = ?").param(exampleId)
                .query(String.class).single();
        GrammarPointView point = grammarPoint(pointId);
        ExampleView example = point.examples().stream().filter(e -> e.id() == exampleId).findFirst().orElseThrow();
        return new ExampleCard(example, point);
    }

    public LineCard lineCard(int lineId) {
        LineView line = line(lineId).orElseThrow();
        record D(int id, String title) {
        }
        D d = jdbc.sql("select d.id, d.title from dialogue d join dialogue_line l on l.dialogue_id = d.id "
                + "where l.id = ?").param(lineId).query(D.class).single();
        Optional<LineView> previous = jdbc.sql("""
                select id from dialogue_line where dialogue_id = ? and position = ?""")
                .params(d.id(), line.position() - 1).query(Integer.class).optional().flatMap(this::line);
        return new LineCard(line, previous.orElse(null), d.id(), d.title());
    }

    public Optional<LineView> line(int lineId) {
        return jdbc.sql("""
                select l.id, l.position, l.speaker,
                       case l.speaker when 'A' then d.speaker_a else d.speaker_b end as speaker_name,
                       l.hanzi, l.pinyin, l.translation
                from dialogue_line l join dialogue d on d.id = l.dialogue_id where l.id = ?""")
                .param(lineId).query(LineView.class).optional();
    }

    public List<String> stringList(String jsonArray) {
        return json.readValue(jsonArray, new TypeReference<List<String>>() {
        });
    }
}
