package io.mugen.huayuan.content;

import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import io.mugen.huayuan.content.ContentJson.*;
import io.mugen.huayuan.review.CardType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Loads content/units.json into the database and creates every card. Runs at every start: units, names and
 * cards that are already in the database are kept as they are, so new units can be added without losing progress.
 */
@Component
public class ContentImporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ContentImporter.class);

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public ContentImporter(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        ContentJson content;
        try (InputStream in = new ClassPathResource("content/units.json").getInputStream()) {
            content = json.readValue(in, ContentJson.class);
        }
        for (NameJson n : content.names()) {
            if (count("select count(*) from name_entry where hanzi = ?", n.hanzi()) == 0) {
                jdbc.sql("insert into name_entry (hanzi, pinyin, note) values (?, ?, ?)")
                        .params(n.hanzi(), n.pinyin(), n.note()).update();
            }
        }
        int rank = count("select coalesce(max(frequency_rank), 0) from word") + 1;
        int added = 0;
        for (UnitJson u : content.units()) {
            int unitId = u.position();
            if (count("select count(*) from unit where id = ?", unitId) > 0) {
                continue;
            }
            added++;
            jdbc.sql("""
                    insert into unit (id, position, title, intro_what, intro_culture, intro_pronunciation)
                    values (?, ?, ?, ?, ?, ?)""")
                    .params(unitId, u.position(), u.title(), u.intro().what(), u.intro().culture(),
                            u.intro().pronunciation())
                    .update();
            int pos = 0;
            for (ToneJson t : nullSafe(u.toneItems())) {
                jdbc.sql("""
                        insert into tone_item (id, unit_id, position, grp, hanzi, pinyin, spoken_tones,
                                               written_tones, meaning, note)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                        .params(t.id(), unitId, pos++, t.group(), t.hanzi(), t.pinyin(), tones(t.spokenTones()),
                                t.writtenTones() == null ? null : tones(t.writtenTones()), t.meaning(), t.note())
                        .update();
                card(CardType.TONE_LISTEN, "MAIN", unitId, "tone:" + t.id(), "tone:" + t.id(),
                        "tone_item_id", t.id());
            }
            for (WordJson w : nullSafe(u.words())) {
                int wordId = insert("""
                        insert into word (unit_id, hanzi, pinyin, pinyin_numbered, meaning, part_of_speech,
                                          note, frequency_rank)
                        values (?, ?, ?, ?, ?, ?, ?, ?)""",
                        unitId, w.hanzi(), w.pinyin(), w.pinyinNumbered(), w.meaning(), w.partOfSpeech(), w.note(),
                        rank++);
                for (CardType type : List.of(CardType.HANZI_TO_MEANING, CardType.AUDIO_TO_HANZI,
                        CardType.MEANING_TO_HANZI)) {
                    card(type, "MAIN", unitId, "word:" + wordId, "word:" + wordId, "word_id", wordId);
                }
            }
            pos = 0;
            for (GrammarJson g : nullSafe(u.grammar())) {
                jdbc.sql("""
                        insert into grammar_point (id, unit_id, position, title, pattern, explanation, contrast_group)
                        values (?, ?, ?, ?, ?, ?, ?)""")
                        .params(g.id(), unitId, pos++, g.title(), g.pattern(), g.explanation(), g.contrastGroup())
                        .update();
                int expos = 0;
                for (ExampleJson e : g.examples()) {
                    int exampleId = insert("""
                            insert into grammar_example (grammar_point_id, position, hanzi, pinyin, translation, note,
                                                         cloze_answer, cloze_choices)
                            values (?, ?, ?, ?, ?, ?, ?, ?)""",
                            g.id(), expos++, e.hanzi(), e.pinyin(), e.translation(), e.note(), e.cloze().answer(),
                            json.writeValueAsString(e.cloze().choices()));
                    for (CardType type : List.of(CardType.GRAMMAR_MEANING, CardType.GRAMMAR_CLOZE,
                            CardType.GRAMMAR_PRODUCE)) {
                        card(type, "MAIN", unitId, "gp:" + g.id(), "ex:" + exampleId, "grammar_example_id",
                                exampleId);
                    }
                }
            }
            DialogueJson d = u.dialogue();
            if (d != null) {
                int dialogueId = insert("""
                        insert into dialogue (unit_id, title, topic, setting, speaker_a, speaker_b)
                        values (?, ?, ?, ?, ?, ?)""",
                        unitId, d.title(), d.topic(), d.setting(), d.speakers().get("A"), d.speakers().get("B"));
                for (LineJson l : d.lines()) {
                    int lineId = insert("""
                            insert into dialogue_line (dialogue_id, position, speaker, hanzi, pinyin, translation)
                            values (?, ?, ?, ?, ?, ?)""",
                            dialogueId, l.position(), l.speaker(), l.hanzi(), l.pinyin(), l.translation());
                    String key = "line:" + lineId;
                    card(CardType.LINE_LISTEN, "PRACTICE", unitId, key, key, "dialogue_line_id", lineId);
                    if (l.position() > 1) {
                        card(CardType.LINE_RESPOND, "PRACTICE", unitId, key, key, "dialogue_line_id", lineId);
                    }
                    card(CardType.LINE_PRODUCE, "PRACTICE", unitId, key, key, "dialogue_line_id", lineId);
                }
                int qpos = 0;
                for (QuestionJson q : d.questions()) {
                    jdbc.sql("""
                            insert into dialogue_question (dialogue_id, position, question, choices, answer_index)
                            values (?, ?, ?, ?, ?)""")
                            .params(dialogueId, qpos++, q.question(), json.writeValueAsString(q.choices()),
                                    q.answerIndex())
                            .update();
                }
            }
        }
        if (count("select count(*) from learning_progress") == 0) {
            int first = content.units().getFirst().position();
            jdbc.sql("""
                    insert into learning_progress (id, current_unit_id, current_step, intro_seen, day_offset)
                    values (1, ?, ?, false, 0)""")
                    .params(first, firstStep(first)).update();
        } else {
            resumeAfterNewUnits();
        }
        if (added > 0) {
            log.info("Imported {} new units", added);
        }
    }

    /** A learner who had finished every unit moves on to the first new unit. */
    private void resumeAfterNewUnits() {
        record P(int currentUnitId, String currentStep) {
        }
        P p = jdbc.sql("select current_unit_id, current_step from learning_progress where id = 1")
                .query(P.class).single();
        if (!p.currentStep().equals("DONE")) {
            return;
        }
        jdbc.sql("""
                select id from unit where position > (select position from unit where id = ?)
                order by position limit 1""")
                .param(p.currentUnitId()).query(Integer.class).optional()
                .ifPresent(next -> jdbc.sql("""
                        update learning_progress set current_unit_id = ?, current_step = ?, intro_seen = false
                        where id = 1""").params(next, firstStep(next)).update());
    }

    private int count(String sql, Object... params) {
        return jdbc.sql(sql).params(params).query(Integer.class).single();
    }

    /** The first step of a unit: TONES when it has tone items, otherwise VOCABULARY. */
    public String firstStep(int unitId) {
        int tones = jdbc.sql("select count(*) from tone_item where unit_id = ?").param(unitId)
                .query(Integer.class).single();
        return tones > 0 ? "TONES" : "VOCABULARY";
    }

    private void card(CardType type, String queue, int unitId, String itemKey, String sourceKey, String column,
                      Object sourceId) {
        int cardId = insert("insert into card (type, queue, unit_id, item_key, source_key, " + column
                + ") values (?, ?, ?, ?, ?, ?)", type.name(), queue, unitId, itemKey, sourceKey, sourceId);
        jdbc.sql("insert into review_state (card_id) values (?)").param(cardId).update();
    }

    private int insert(String sql, Object... params) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql(sql).params(params).update(keys, "id");
        return keys.getKey().intValue();
    }

    private static String tones(List<Integer> tones) {
        return tones.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
