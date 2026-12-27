package io.mugen.huayuan.word;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WordController.class)
class WordControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    WordService wordService;

    @Test
    void listReturnsWords() throws Exception {
        when(wordService.findAll(null)).thenReturn(List.of(new WordResponse(1L, "茶", "chá", "tea")));

        mockMvc.perform(get("/api/words"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].hanzi").value("茶"));
    }

    @Test
    void unknownIdReturns404() throws Exception {
        when(wordService.findById(99L)).thenThrow(new WordNotFoundException(99L));

        mockMvc.perform(get("/api/words/99"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.detail").value("Word 99 not found"));
    }

    @Test
    void invalidBodyReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/words")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"hanzi": "", "pinyin": "chá", "meaning": "tea"}
                        """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.hanzi").exists());
    }
}
