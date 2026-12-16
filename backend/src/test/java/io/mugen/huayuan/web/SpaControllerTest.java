package io.mugen.huayuan.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** The packaged app: page routes get index.html (never cached), files and the API are left alone. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:spa")
@AutoConfigureMockMvc
class SpaControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void pageRoutesServeIndexHtmlWithoutCaching() throws Exception {
        for (String path : new String[] {"/", "/path", "/units/3", "/conversation/12"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("<app-root>")))
                    .andExpect(header().string("Cache-Control", "no-cache"));
        }
    }

    @Test
    void hashedFilesAreCachedForAYear() throws Exception {
        mvc.perform(get("/main-TEST.js")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("max-age=31536000")));
    }

    @Test
    void apiRoutesAreNotSwallowed() throws Exception {
        mvc.perform(get("/api/path")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
        mvc.perform(get("/api/nothing-here")).andExpect(status().isNotFound());
    }

    @Test
    void demoToolsAreOffByDefault() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/demo/next-day"))
                .andExpect(status().is4xxClientError());
    }
}
