package io.mugen.huayuan.word;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional // Rollback nach jedem Test, so beeinflussen sie sich nicht
class WordApiIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void createThenFetch() throws Exception {
        mockMvc.perform(post("/api/words")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"hanzi": "水", "pinyin": "shuǐ", "meaning": "water"}
                        """))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"));

        mockMvc.perform(get("/api/words").param("q", "water"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].hanzi").value("水"));
    }

    @Test
    void duplicateReturns409() throws Exception {
        mockMvc.perform(post("/api/words")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"hanzi": "茶", "pinyin": "chá", "meaning": "tea"}
                        """))
            .andExpect(status().isConflict());
    }
}
