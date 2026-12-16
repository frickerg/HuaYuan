package io.mugen.huayuan.common;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Words and allowed names, for segmentation and "tap a word" lookups. */
@Service
public class Dictionary {

    public record Entry(String hanzi, String pinyin, String meaning, String kind, Integer unitId, Integer wordId) {
    }

    private final JdbcClient jdbc;

    public Dictionary(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Entry> entries() {
        Map<String, Entry> map = new HashMap<>();
        jdbc.sql("select hanzi, pinyin, note as meaning from name_entry")
                .query((rs, n) -> new Entry(rs.getString(1), rs.getString(2), rs.getString(3), "NAME", null, null))
                .list().forEach(e -> map.put(e.hanzi(), e));
        jdbc.sql("select hanzi, pinyin, meaning, unit_id, id from word")
                .query((rs, n) -> new Entry(rs.getString(1), rs.getString(2), rs.getString(3), "WORD",
                        rs.getInt(4), rs.getInt(5)))
                .list().forEach(e -> map.put(e.hanzi(), e));
        return map;
    }

    public Segmenter segmenter() {
        Map<String, String> kinds = new HashMap<>();
        entries().forEach((k, v) -> kinds.put(k, v.kind()));
        return new Segmenter(kinds);
    }

    public Optional<Entry> lookup(String hanzi) {
        return Optional.ofNullable(entries().get(hanzi));
    }

    public List<Segmenter.Token> segment(String text) {
        return segmenter().segment(text);
    }
}
