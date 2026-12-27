## Kapitel 5: Das Backend testen

*Folge 5: Die kaiserliche Prüfung*

**Was bisher geschah:** Der Palast hat ein Archiv, einen unbestechlichen Chronisten und einen Minister mit Maske. Cha steht in der Chronik. Dass alles richtig funktioniert, belegen bisher aber nur ein paar `curl`-Aufrufe.

Gongschlag. Die Tore der Prüfungshalle schliessen sich. Kanzler Wu nimmt in der ersten Reihe Platz und schlägt langsam seinen Fächer auf.

«Ein einziger Fehler», sagt er, «und das Mädchen verlässt den Palast.»

**In dieser Folge:** Das Finale von Teil 1. Tests prüfen in Sekunden nach, was der Palast verspricht. Dabei zeigt sich, wie viel Spring ein Test wirklich braucht, nämlich meist weniger als gedacht.

### Kernkonzept: Die drei Prüfungen

Für jede Prüfung den ganzen Hofstaat zu wecken, dauert zu lang. Der Start der ganzen Spring-App braucht ein paar Sekunden. Deshalb lässt sich wählen, wie viel davon ein Test hochfährt:

| Art | Was startet | Tempo | Wofür |
|-----|-------------|-------|-------|
| **Unit-Test** | nichts von Spring: Der Test ruft selbst `new` auf, mit Mocks | Millisekunden | Geschäftsregeln in Services |
| **Slice-Test** | eine Schicht der App | etwa eine Sekunde | HTTP-Verhalten eines Controllers oder Abfragen eines Repositorys |
| **`@SpringBootTest`** | die ganze App | mehrere Sekunden | einige wenige Abläufe von vorn bis hinten |

Zusammen ergibt das die **Testpyramide**: viele Unit-Tests, weniger Slice-Tests, eine Handvoll vollständiger Tests.

```
                  ▲ langsamer, mehr von der App
                  ┌───────────────────────────┐
                  │      @SpringBootTest      │
                  │  ganze App, eine Handvoll │
         ┌────────┴───────────────────────────┴────────┐
         │    Slice-Tests: @WebMvcTest, @DataJpaTest   │
         │             eine Schicht, einige            │
┌────────┴─────────────────────────────────────────────┴────────┐
│                           Unit-Tests                          │
│                       ohne Spring, viele                      │
└───────────────────────────────────────────────────────────────┘
                     ▼ schneller, mehr Tests
```

Nicht jeder in der Halle ist, wer er zu sein scheint. Was in welchem Test echt ist, was nur ein Double ist und was gar nicht erst startet:

| Baustein | Unit-Test | `@WebMvcTest` | `@DataJpaTest` | `@SpringBootTest` |
|---|---|---|---|---|
| `WordController` + Advice + JSON | ❌ keine | ✅ echt | ❌ keine | ✅ echt |
| `WordService` | ✅ echt, mit `new` gebaut | ⚠️ Fake per `@MockitoBean` | ❌ keine | ✅ echt |
| `WordRepository` | ⚠️ Fake per `@Mock` | ❌ keine | ✅ echt | ✅ echt |
| Datenbank + Flyway | ❌ keine | ❌ keine | ✅ echt, Rollback nach jedem Test | ✅ echt |

**Das Werkzeug:**

- **JUnit** führt die Tests aus. `@Test` markiert eine Testmethode, wie `it(...)`. Spring Boot 4 bringt JUnit 6 mit, Anleitungen zu JUnit 5 gelten für alles in diesem Kapitel weiterhin.
- **AssertJ** schreibt die Assertions: `assertThat(x).isEqualTo(y)`, wie `expect(x).toBe(y)`.
- **Mockito** stellt die Doubles, wie `jest.fn()` und `jest.mock`:
  - `@Mock` erzeugt einen Fake,
  - `when(mock.method(...)).thenReturn(...)` legt seine Antwort fest,
  - `verify(mock).method(...)` prüft, ob er aufgerufen wurde.

**Die zwei Slices:**

- **`@WebMvcTest(WordController.class)`** startet nur die Web-Schicht: Controller, Advice und JSON-Umwandlung. Einen Service gibt es dort nicht, deshalb tritt über **`@MockitoBean`** ein Fake an seine Stelle. Die Requests laufen über **`MockMvc`**. Es übergibt sie direkt dem `DispatcherServlet`, ohne einen Port zu öffnen, und macht Status und JSON überprüfbar.
- **`@DataJpaTest`** startet nur JPA, die Repositories und Flyway, auf der Testdatenbank. Jeder Test läuft in einer Transaktion, die am Ende zurückgerollt wird. So kommen sich die Tests nicht in die Quere.

**`@Mock` oder `@MockitoBean`?** Das eine Double spielt im Hinterhof, das andere schleicht sich in den Palast ein. `@Mock` ist reines Mockito, für Unit-Tests. `@MockitoBean` setzt den Fake *in den Spring-Container*, an die Stelle der echten Bean.

Vorsicht bei älteren Anleitungen: In Spring Boot 4 ist `@MockBean` durch `@MockitoBean` ersetzt, und die Test-Annotationen liegen in neuen Packages. Massgebend sind die Imports in den folgenden Beispielen.

### Schritte

Die Tests liegen unter `src/test/java/io/mugen/huayuan/word/`.

1. `WordServiceTest.java`, die Prüfung des Ministers, ein Unit-Test. Im zweiten Test kehrt die Doppelgängerin zurück: 茶 ist schon da, also darf `save` nie aufgerufen werden.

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

2. `WordControllerTest.java`, die Prüfung am Tor, ein Slice-Test für die Web-Schicht:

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

3. `WordRepositoryTest.java`, die Prüfung im Archiv, ein Slice-Test für JPA. Nebenbei prüft er auch die Migrationen.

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

4. `WordApiIntegrationTest.java`, die Prüfung des ganzen Hofes. Für die Dauer eines Tests steht 水 im Archiv, gleich neben 茶. Danach kommt das Rollback, und er ist wieder fort:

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

Der letzte Pinselstrich trocknet. Der Kanzler beugt sich vor.

```bash
./gradlew test     # BUILD SUCCESSFUL, der Report liegt in build/reports/tests/test/index.html
```

`BUILD SUCCESSFUL`. Der Hof jubelt, und Wus Fächer zerbricht mit einem trockenen Knacken. Cha jubelt nicht. Sie schaut auf die leere Stelle im Archiv, an der einen Test lang ein Name stand.

### Quiz 5

1. Unit-Test, Slice-Test, Integrationstest: Was lädt jeder, und wann passt welcher?
- Unit-Test: einfacher Test für die programmlogik, testet nur die kleinstmögliche Unit
- Slice-Test: lädt nur eine Schicht (z.B. nur Web oder nur JPA). Passt für HTTP-Verhalten vom Controller oder für Queries im Repository
- Integrationstest: @SpringBootTest lädt die ganze App. Ist am langsamsten, sollte für komplette Routen verwendet werden
2. Was lädt `@WebMvcTest`, und was nicht? Wozu braucht es `@MockitoBean`?
- Ladet nur die Web-Schicht: Controller, ApiExceptionHandler und die JSON-Umwandlung
- Alles DB-Seitige wird nicht geladen (Services, Repositories, DB)
- Controller braucht im Constructor einen Service, damit der Test startet. `@MockitoBean` mockt den Service
3. `@Mock` und `@MockitoBean`: Was ist der Unterschied?
- @Mock ist reines Mockito ohne Spring, für Unit-Tests (z.B. für fixtures)
- @MockitoBean ersetzt die echte Bean im Spring-Container durch einen Fake, für Slice-Tests oder SpringBootTest
4. Warum macht `@DataJpaTest` nach jedem Test ein Rollback, und warum bleiben dadurch manche Bugs unentdeckt?
- Damit jeder Test mit den gleichen Daten startet und sich die Tests nicht gegenseitig beeinflussen
- Ein JpaTest schreibt nichts in die echte Datenbank (nur H2), deshalb bleiben Constraints von der echten DB unentdeckt
- Es findet bei einem JpaTest kein commit statt, d.h. ein constraint bug, der nur bei einem UPDATE erkennbar wäre, geht hier ungesehen an uns vorbei
5. Wie liesse sich gegen ein echtes PostgreSQL statt gegen H2 testen? (Tipp: Testcontainers.)
- Testcontainers startet für die Tests ein echtes PostgreSQL in einem Docker-Container und räumt es danach wieder weg
- Lohnt sich als Systemtest, weil sich H2 nicht überall gleich verhält wie PostgreSQL
6. Für eine Programmieraufgabe stehen 2 Stunden zur Verfügung. Was wird zuerst getestet, was weggelassen?
- Zuerst die BusinessRules im Service mit Unit-Tests, die sind schnell geschrieben
- Dann ein @WebMvcTest für die Statuscodes (400, 404) und ein Integrationstest für den wichtigsten Ablauf
- Weglassen würde ich Getter/Setter DTOs und Records sowie Framework-Code (z.B. `findAll()`)

---

**Ende von Teil 1.** Der Frühlingspalast steht: mit Rangordnung, Archiv, Gericht und bestandener Prüfung. Nur sehen kann ihn von aussen niemand.

**Vorschau:** Jenseits des Flusses, auf der Seite mit dem Port 4200, gehen in einem Palast aus Spiegeln die Lichter an. Ein Mann tritt auf den Balkon. Er kennt weder Chun noch Cha, und trotzdem steht auf seiner Leinwand schon ihr Zeichen. Weiter mit [Folge 6: Components und Signals](06-components-and-signals.md).
