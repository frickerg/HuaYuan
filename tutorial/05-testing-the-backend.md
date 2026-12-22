## Chapter 5: Testing the backend

### Core concept: three kinds of test

Starting the whole Spring app takes a few seconds, so Spring lets you choose how much of it a test starts:

| Kind | What starts | Speed | Use it for |
|------|-------------|-------|------------|
| **Unit test** | nothing from Spring: you call `new` yourself, with mocks | milliseconds | business rules in services |
| **Slice test** | one layer of the app | about a second | a controller's HTTP behaviour, or a repository's queries |
| **`@SpringBootTest`** | the whole app | several seconds | a few end-to-end flows |

This is the **test pyramid**: many unit tests, fewer slice tests, a handful of full tests.

```
                ▲ slower, more of the app
               ╱ ╲
              ╱   ╲          @SpringBootTest   the whole app     a handful
             ╱─────╲
            ╱       ╲        slice tests       one layer         some
           ╱─────────╲       @WebMvcTest, @DataJpaTest
          ╱           ╲
         ╱             ╲     unit tests        no Spring         many
        ╱───────────────╲
                ▼ faster, more of them
```

What each kind of test actually creates:

| | unit test | `@WebMvcTest` | `@DataJpaTest` | `@SpringBootTest` |
|---|---|---|---|---|
| `WordController` + advice + JSON | | real | | real |
| `WordService` | real, built with `new` | `@MockitoBean` fake | | real |
| `WordRepository` | `@Mock` fake | | real | real |
| database + Flyway | | | real, rolled back per test | real |

The tools:
- **JUnit 5** runs the tests: `@Test` marks a test method, like `it(...)`.
- **AssertJ** writes the assertions: `assertThat(x).isEqualTo(y)`, like `expect(x).toBe(y)`.
- **Mockito** creates fake objects, like `jest.fn()` and `jest.mock`:
  - `@Mock` creates a fake;
  - `when(mock.method(...)).thenReturn(...)` programs its answer;
  - `verify(mock).method(...)` checks that it was called.
- **The two slices used here:**
  - **`@WebMvcTest(WordController.class)`** starts only the web layer: the controller, the advice and JSON conversion. Nothing else exists, so the service has to be replaced with a fake, through **`@MockitoBean`**. Requests are sent through **`MockMvc`**. MockMvc sends fake HTTP requests straight to the `DispatcherServlet`, without opening a port, and lets you assert on the status and the JSON.
  - **`@DataJpaTest`** starts only JPA, the repositories and Flyway, on the test database. Each test runs in a transaction that is rolled back at the end, so tests don't affect each other.
- **`@Mock` vs `@MockitoBean`:** `@Mock` is plain Mockito, for unit tests. `@MockitoBean` puts the fake *into the Spring container*, replacing the real bean.

In Spring Boot 4, `@MockBean` is replaced by `@MockitoBean`, and the test annotations moved to new packages. Copy the imports below, not the ones from older tutorials.

### Steps

Create the tests under `src/test/java/io/mugen/huayuan/word/`.

1. `WordServiceTest.java`: a unit test.

   ```java
   package io.mugen.huayuan.word;

   import java.util.Optional;

   import org.junit.jupiter.api.Test;
   import org.junit.jupiter.api.extension.ExtendWith;
   import org.mockito.InjectMocks;
   import org.mockito.Mock;
   import org.mockito.junit.jupiter.MockitoExtension;

   import static org.assertj.core.api.Assertions.assertThat;
   import static org.assertj.core.api.Assertions.assertThatThrownBy;
   import static org.mockito.ArgumentMatchers.any;
   import static org.mockito.Mockito.never;
   import static org.mockito.Mockito.verify;
   import static org.mockito.Mockito.when;

   @ExtendWith(MockitoExtension.class)
   class WordServiceTest {

   	@Mock
   	WordRepository repository;

   	@InjectMocks
   	WordService service;

   	@Test
   	void findByIdThrowsWhenMissing() {
   		when(repository.findById(42L)).thenReturn(Optional.empty());

   		assertThatThrownBy(() -> service.findById(42L))
   				.isInstanceOf(WordNotFoundException.class)
   				.hasMessage("Word 42 not found");
   	}

   	@Test
   	void createRejectsDuplicates() {
   		when(repository.existsByHanzi("茶")).thenReturn(true);

   		assertThatThrownBy(() -> service.create(new CreateWordRequest("茶", "chá", "tea")))
   				.isInstanceOf(DuplicateWordException.class);
   		verify(repository, never()).save(any());
   	}

   	@Test
   	void createSavesNewWord() {
   		when(repository.existsByHanzi("茶")).thenReturn(false);
   		when(repository.save(any(Word.class))).thenAnswer(invocation -> invocation.getArgument(0));

   		WordResponse created = service.create(new CreateWordRequest("茶", "chá", "tea"));

   		assertThat(created.hanzi()).isEqualTo("茶");
   	}
   }
   ```

2. `WordControllerTest.java`: a web slice test.

   ```java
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
   ```

3. `WordRepositoryTest.java`: a JPA slice test, which also tests your migrations.

   ```java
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
   ```

4. `WordApiIntegrationTest.java`: the full app.

   ```java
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
   @Transactional // each test is rolled back, so tests don't affect each other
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
   ```

5. Exercise: write `hello/HelloControllerTest.java` yourself, using `@WebMvcTest(HelloController.class)`. `GreetingService` is not a controller, so you need `@Import(GreetingService.class)` or a `@MockitoBean`.

### Check

```bash
./gradlew test     # BUILD SUCCESSFUL; the report is in build/reports/tests/test/index.html
```

### Quiz 5

1. Unit test vs slice test vs integration test: what does each load, and when do you write which?
2. What does `@WebMvcTest` load, and what doesn't it load? Why do you need `@MockitoBean`?
3. `@Mock` vs `@MockitoBean`?
4. Why does `@DataJpaTest` roll back after each test, and why can that hide bugs?
5. How would you test against a real PostgreSQL instead of H2? (Hint: Testcontainers.)
6. What would you test first in a 2-hour coding task, and what would you skip?

---

