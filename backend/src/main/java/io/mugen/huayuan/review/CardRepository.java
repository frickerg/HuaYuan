package io.mugen.huayuan.review;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CardRepository {

    private static final String SELECT = """
            select c.id, c.type, c.queue, c.unit_id, c.item_key, c.source_key, c.word_id, c.tone_item_id,
                   c.grammar_example_id, c.dialogue_line_id, s.due_at, s.interval_days, s.ease, s.repetitions,
                   s.lapses, s.introduced_at
            from card c join review_state s on s.card_id = c.id
            """;

    private final JdbcClient jdbc;

    public CardRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<CardRow> queue(String queue) {
        return jdbc.sql(SELECT + " where c.queue = ? order by c.id").param(queue).query(CardRow.class).list();
    }

    public List<CardRow> practiceForDialogue(int dialogueId) {
        return jdbc.sql(SELECT + """
                 join dialogue_line l on l.id = c.dialogue_line_id
                 where c.queue = 'PRACTICE' and l.dialogue_id = ? order by c.id""")
                .param(dialogueId).query(CardRow.class).list();
    }

    public Optional<CardRow> find(int id) {
        return jdbc.sql(SELECT + " where c.id = ?").param(id).query(CardRow.class).optional();
    }

    public void save(int cardId, ReviewState s, Long introducedAt) {
        jdbc.sql("""
                update review_state set due_at = ?, interval_days = ?, ease = ?, repetitions = ?, lapses = ?,
                       introduced_at = ? where card_id = ?""")
                .params(s.dueAt(), s.intervalDays(), s.ease(), s.repetitions(), s.lapses(), introducedAt, cardId)
                .update();
    }

    public void log(int cardId, Grade grade, long at, String previousState) {
        jdbc.sql("insert into review_log (card_id, grade, reviewed_at, previous_state) values (?, ?, ?, ?)")
                .params(cardId, grade.name(), at, previousState).update();
    }
}
