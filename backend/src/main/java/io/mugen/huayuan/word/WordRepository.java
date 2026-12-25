package io.mugen.huayuan.word;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface WordRepository extends JpaRepository<Word, Long> {
    boolean existsByHanzi(String hanzi);

    @Query("""
        select w from Word w
        where w.hanzi like concat('%', :q, '%')
            or lower(w.pinyin) like lower(concat('%', :q, '%'))
            or lower(w.meaning) like lower(concat('%', :q, '%'))
        order by w.id""")
    List<Word> search(String q);

    @Query("select w from Word w join fetch w.sentences order by w.id")
    List<Word> findAllWithSentences();

    boolean findByPinyinContainingIgnoreCase(String pinyin);
}
