## Kapitel 5: Das Backend testen

**Was bisher geschah:** Die API spricht HTTP, prüft Eingaben und arbeitet mit einer Datenbank. Dass sie das richtig macht, belegen bisher nur ein paar `curl`-Aufrufe.

**In dieser Folge:** Das Finale von Teil 1. Tests prüfen all das in Sekunden nach. Dabei zeigt sich, wie viel Spring ein Test wirklich braucht, nämlich meist weniger als gedacht.

### Kernkonzept: Drei Arten von Tests

Der Start der ganzen Spring-App dauert ein paar Sekunden. Deshalb lässt sich wählen, wie viel davon ein Test hochfährt:

| Art | Was startet | Tempo | Wofür |
|-----|-------------|-------|-------|
| **Unit-Test** | nichts von Spring: Der Test ruft selbst `new` auf, mit Mocks | Millisekunden | Geschäftsregeln in Services |
| **Slice-Test** | eine Schicht der App | etwa eine Sekunde | HTTP-Verhalten eines Controllers oder Abfragen eines Repositorys |
| **`@SpringBootTest`** | die ganze App | mehrere Sekunden | einige wenige Abläufe von vorn bis hinten |

Zusammen ergibt das die **Testpyramide**: viele Unit-Tests, weniger Slice-Tests, eine Handvoll vollständiger Tests.

```
                ▲ langsamer, mehr von der App
               ╱ ╲
              ╱   ╲          @SpringBootTest   die ganze App     eine Handvoll
             ╱─────╲
            ╱       ╲        Slice-Tests       eine Schicht      einige
           ╱─────────╲       @WebMvcTest, @DataJpaTest
          ╱           ╲
         ╱             ╲     Unit-Tests        ohne Spring       viele
        ╱───────────────╲
                ▼ schneller, mehr davon
```

Was in welchem Test echt ist und was nur eine Attrappe:

| | Unit-Test | `@WebMvcTest` | `@DataJpaTest` | `@SpringBootTest` |
|---|---|---|---|---|
| `WordController` + Advice + JSON | | echt | | echt |
| `WordService` | echt, mit `new` gebaut | Fake per `@MockitoBean` | | echt |
| `WordRepository` | Fake per `@Mock` | | echt | echt |
| Datenbank + Flyway | | | echt, Rollback nach jedem Test | echt |

**Das Werkzeug:**

- **JUnit** führt die Tests aus. `@Test` markiert eine Testmethode, wie `it(...)`. Spring Boot 4 bringt JUnit 6 mit, Anleitungen zu JUnit 5 gelten für alles in diesem Kapitel weiterhin.
- **AssertJ** schreibt die Assertions: `assertThat(x).isEqualTo(y)`, wie `expect(x).toBe(y)`.
- **Mockito** erzeugt die Attrappen, wie `jest.fn()` und `jest.mock`:
  - `@Mock` erzeugt einen Fake,
  - `when(mock.method(...)).thenReturn(...)` legt seine Antwort fest,
  - `verify(mock).method(...)` prüft, ob er aufgerufen wurde.

**Die zwei Slices:**

- **`@WebMvcTest(WordController.class)`** startet nur die Web-Schicht: Controller, Advice und JSON-Umwandlung. Einen Service gibt es dort nicht, deshalb tritt über **`@MockitoBean`** ein Fake an seine Stelle. Die Requests laufen über **`MockMvc`**. Es übergibt sie direkt dem `DispatcherServlet`, ohne einen Port zu öffnen, und macht Status und JSON überprüfbar.
- **`@DataJpaTest`** startet nur JPA, die Repositories und Flyway, auf der Testdatenbank. Jeder Test läuft in einer Transaktion, die am Ende zurückgerollt wird. So kommen sich die Tests nicht in die Quere.

**`@Mock` oder `@MockitoBean`?** `@Mock` ist reines Mockito, für Unit-Tests. `@MockitoBean` setzt den Fake *in den Spring-Container*, an die Stelle der echten Bean.

Vorsicht bei älteren Anleitungen: In Spring Boot 4 ist `@MockBean` durch `@MockitoBean` ersetzt, und die Test-Annotationen liegen in neuen Packages. Massgebend sind die Imports in den folgenden Beispielen.

### Schritte

Die Tests liegen unter `src/test/java/io/mugen/huayuan/word/`.

1. `WordServiceTest.java`, ein Unit-Test. Bemerkenswert ist der zweite Test: 茶 ist schon da, also darf `save` nie aufgerufen werden.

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

2. `WordControllerTest.java`, ein Slice-Test für die Web-Schicht:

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

3. `WordRepositoryTest.java`, ein Slice-Test für JPA. Nebenbei prüft er auch die Migrationen.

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

4. `WordApiIntegrationTest.java`, ein Test der ganzen App:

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
   ```

5. **Zum Selbermachen:** `hello/HelloControllerTest.java` ohne Vorlage schreiben, mit `@WebMvcTest(HelloController.class)`. Ein Hinweis: `GreetingService` ist kein Controller und wird vom Slice deshalb nicht geladen. Nötig ist `@Import(GreetingService.class)` oder eine `@MockitoBean`.

### Check

```bash
./gradlew test     # BUILD SUCCESSFUL, der Report liegt in build/reports/tests/test/index.html
```

### Quiz 5

1. Unit-Test, Slice-Test, Integrationstest: Was lädt jeder, und wann passt welcher?
2. Was lädt `@WebMvcTest`, und was nicht? Wozu braucht es `@MockitoBean`?
3. `@Mock` und `@MockitoBean`: Was ist der Unterschied?
4. Warum macht `@DataJpaTest` nach jedem Test ein Rollback, und warum bleiben dadurch manche Bugs unentdeckt?
5. Wie liesse sich gegen ein echtes PostgreSQL statt gegen H2 testen? (Tipp: Testcontainers.)
6. Für eine Programmieraufgabe stehen 2 Stunden zur Verfügung. Was wird zuerst getestet, was weggelassen?

---

**Ende von Teil 1.** Das Backend steht: Es hat Schichten, eine Datenbank, gute Manieren und Tests. Nur zu sehen ist davon noch nichts. **Nächste Folge:** Szenenwechsel ins Frontend, mit [Kapitel 6: Components und Signals](06-components-and-signals.md).
