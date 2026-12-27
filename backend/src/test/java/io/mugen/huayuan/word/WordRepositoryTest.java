package io.mugen.huayuan.word;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class WordRepositoryTest {

    @Autowired
    WordRepository repository;

    @Test
    void migrationsSeedTenWords() {
        assertThat(repository.count()).isEqualTo(10);
    }

    @Test
    void searchIgnoresCase() {
        assertThat(repository.search("CHINA"))
            .extracting(Word::getHanzi)
            .containsExactly("中国");
    }
}
