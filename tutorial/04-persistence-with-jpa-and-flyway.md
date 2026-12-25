## Kapitel 4: Persistenz mit JPA und Flyway

*Folge 4: Der Palast, der jeden Morgen vergisst*

**Was bisher geschah:** Die Doppelgängerin ist entlarvt, das Gericht spricht Recht. Doch mit jedem Neustart verliert der Palast sein Gedächtnis.

«Wer seid Ihr?», fragt der Diener, der Lin Yu gestern noch Tee gebracht hat.

Sie legt eine Hand an die kalte Wand. In diesem Haus wurde nie etwas aufgeschrieben. Alles, was der Palast wusste, wusste er nur bis zum Abend.

Tief unter dem Hof öffnet Chun eine Tür, die seit Jahren niemand geöffnet hat. Dahinter liegen Regale bis in die Dunkelheit. «Das Archiv», sagt sie. «Es wird Zeit.»

**In dieser Folge:** Die Wörter ziehen in eine Datenbank um, und der Controller merkt nichts davon. Zu keiner anderen Folge gibt es so viele Interviewfragen. Es lohnt sich, langsam vorzugehen und zwischen den Konzepten Pausen einzulegen.

### Kernkonzept: Die drei Hüter des Archivs

Drei Namen stehen über der Tür. Sie fallen ständig gemeinsam, und im Interview wird gern geprüft, ob der Unterschied klar ist:

- **JPA** (Jakarta Persistence) ist *das Gesetz*, also die Spezifikation: Interfaces und Annotationen (`@Entity`, `@Id`, `EntityManager`), die beschreiben, wie Java-Objekte auf Tabellen abgebildet werden. Ein Gesetz arbeitet nicht, eine Datenbank fragt JPA allein nicht ab.
- **Hibernate** ist *der Archivar*, also die Implementierung, die die eigentliche Arbeit erledigt: Es erzeugt das SQL, führt es aus und wandelt Zeilen in Objekte um. Vergleichbar mit der Engine von Prisma oder TypeORM.
- **Spring Data JPA** ist *die Sekretärin*. Sie baut darauf auf und erspart viel Routinecode. Es genügt ein **Repository-Interface**, die Implementierung dazu liefert Spring beim Start.

Eine **Entity** ist eine Klasse, die zu einer Tabelle gehört: ein Objekt pro Zeile, ein Feld pro Spalte.

```
eigener Code      wordRepository.existsByHanzi(h)
    │
    ▼
Spring Data JPA   liefert beim Start die Repository-Klasse      die Komfortschicht
    │ benutzt
    ▼
JPA               @Entity, @Id, EntityManager: nur der Vertrag  die Spezifikation
    │ implementiert von
    ▼
Hibernate         schreibt das SQL, macht aus Zeilen Objekte    die Engine
    │
    ▼
JDBC-Treiber ──► Datenbank (jetzt H2, später PostgreSQL)
```

```java
public interface WordRepository extends JpaRepository<Word, Long> { // <Typ der Entity, Typ der Id>
	boolean existsByHanzi(String hanzi);
}
```

Mehr als dieses Interface ist nicht nötig. Dafür gibt es:

- **CRUD-Methoden:** `findAll()`, `findById(id)`, `save(entity)`, `deleteById(id)`, `count()` und mehr.
- **Derived Queries:** Spring liest den *Namen* der Methode. Aus `existsByHanzi` wird sinngemäss die Abfrage «Gibt es in `word` eine Zeile mit `hanzi = ?`». Auch `findByPinyinContainingIgnoreCase` funktioniert.
- **`@Query`:** Für kompliziertere Fälle wird die Abfrage selbst geschrieben, und zwar in **JPQL**. Das sieht aus wie SQL, verwendet aber die Namen von Entities und Feldern (`Word`, `w.meaning`) statt die von Tabellen und Spalten.

### Kernkonzept: Flyway, der unbestechliche Chronist

An einem niedrigen Pult sitzt ein alter Mann und schreibt. Kanzler Wu legt einen Beutel Gold neben das Tintenfass. «Nur eine Zeile, Meister Flyway. Auf Seite eins. Niemand wird es merken.»

Der Alte blickt nicht einmal auf. «Die Checksumme merkt es.»

Das Datenbankschema wird versioniert wie Code. In `src/main/resources/db/migration` liegen SQL-Dateien namens `V1__description.sql`, `V2__description.sql` und so weiter. Beim Start prüft Flyway in einer Tabelle, welche davon bereits gelaufen sind, und führt die übrigen der Reihe nach aus. Prisma Migrate und knex arbeiten nach demselben Prinzip.

```
db/migration/ (in Git)            flyway_schema_history (in der Datenbank)
  V1__create_word.sql  ──────────►  1  create word   Checksumme ok   lief schon: überspringen
  V2__seed_words.sql   ──────────►  2  seed words    Checksumme ok   lief schon: überspringen
  V3__add_tags.sql     ── neu ───►  jetzt ausführen, dann Zeile 3 eintragen

V1 nachträglich geändert?  Checksumme passt nicht → Flyway verweigert den Start
```

Zwei Regeln:

- **Eine Migration, die irgendwo gelaufen ist, wird nie wieder geändert.** Flyway merkt sich von jeder eine Checksumme und verweigert den Start, wenn sich eine Datei geändert hat. Für jede Änderung am Schema kommt eine neue Migration hinzu. Eine Chronik wird fortgeschrieben, nicht umgeschrieben.
- **Für das Schema ist Flyway zuständig, nicht Hibernate.** Mit `spring.jpa.hibernate.ddl-auto=validate` *prüft* Hibernate nur, ob Entities und Tabellen zusammenpassen, und bricht andernfalls den Start ab. Hibernate könnte Tabellen auch selbst anlegen oder ändern (`create`, `update`). In Produktion ist das gefährlich: Es kann keine Spalten umbenennen und keine Daten migrieren, und niemand hat das SQL vorher geprüft.

### Kernkonzept: Transaktionen und der maskierte Doppelgänger

Lin Yu eilt durch den Gang und hält den Minister `WordService` am Ärmel fest. Er dreht sich um, und sie weicht zurück. Er trägt eine Maske. Seine Haltung stimmt, seine Stimme stimmt, doch er ist es nicht.

«Wie lange schon?», flüstert sie.

«Von Anfang an», sagt die Maske. «Dem echten Minister seid Ihr nie begegnet.»

**`@Transactional`** macht aus allen Datenbankzugriffen einer Methode eine einzige Transaktion. Am Ende wird alles übernommen, oder alles wird zurückgerollt, sobald eine Exception aus der Methode nach aussen dringt. Auf der Klasse gilt die Annotation für alle ihre öffentlichen Methoden.

Im Interview wird vor allem gefragt, wer hinter der Maske steckt. Injiziert wird nämlich gar nicht der `WordService` selbst, sondern ein **Proxy**, ein generierter Doppelgänger, der den echten Service umhüllt: Transaktion starten, echte Methode aufrufen, Commit oder Rollback. Das hat Folgen:

- Ruft **eine Methode der Klasse eine andere Methode derselben Klasse** auf, geht der Aufruf direkt ans echte Objekt, am Doppelgänger vorbei. Das `@Transactional` der zweiten Methode wird ignoriert. Wer mit sich selbst spricht, braucht keinen Boten.
- Es funktioniert nur bei Spring-Beans und nur bei Methoden, die der Proxy überschreiben kann, also nie bei `private`. Mit `public` funktioniert es immer. (In älteren Texten steht «nur `public`». Seit Spring 6 gehen bei Klassen-Proxies auch `protected` und package-private.)
- Zurückgerollt wird standardmässig bei Unchecked Exceptions (`RuntimeException`) und `Error`, **nicht** bei Checked Exceptions.
- `readOnly = true` teilt Hibernate und der Datenbank mit, dass nichts geschrieben wird, und erspart ihnen damit Arbeit. Hier ist es der Standard für die ganze Klasse, schreibende Methoden überschreiben ihn mit `@Transactional`.

```
                   ┌─ Proxy, von Spring erzeugt ──┐
WordController ──► │ Transaktion starten          │
                   │ echte Methode aufrufen ──────┼──► WordService.create()
                   │ Commit oder Rollback         │          │
                   └──────────────────────────────┘          │ this.helper()
                                                             ▼
                                                     WordService.helper()
                                                     direkter Aufruf, am Proxy vorbei:
                                                     das eigene @Transactional bleibt wirkungslos
```

Der Archivar hat noch ein Talent: Ihm entgeht nichts. Während einer Transaktion merkt sich Hibernate jede geladene Entity im **Persistence Context**, einem Cache verwalteter Objekte. Ändert sich ein Feld einer solchen Entity, bemerkt Hibernate das beim Commit und schreibt das `UPDATE` von selbst, ganz ohne `save`. Das nennt sich **Dirty Checking**.

Ein gedachtes Beispiel (die `Word`-Entity dieser App hat keine Setter):

```
in einer @Transactional-Methode        gesendetes SQL    Persistence Context
word = repository.findById(7)...   ──►  SELECT ...        Word 7 + ein Schnappschuss davon
word.setMeaning("green tea")       ──►  noch nichts       Word 7 weicht vom Schnappschuss ab
die Methode endet: Commit          ──►  UPDATE word ...   Dirty Checking hat es bemerkt
```

### Kernkonzept: Lazy Loading und der Bote, der N-mal ritt

Ein Bote bricht im Hof zusammen, sein Pferd zittert. «Hundert Schriftrollen», keucht er. «Der Kanzler liess mich jede einzeln holen.»

Beziehungen (`@OneToMany`, `@ManyToOne`) können **lazy** sein. Die zugehörigen Zeilen werden dann erst beim ersten Zugriff geladen, mit einer zusätzlichen Abfrage. Das klingt sparsam, führt aber geradewegs zum bekanntesten Performance-Problem von JPA:

```java
List<Dialogue> dialogues = repository.findAll();   // 1 Abfrage
for (Dialogue d : dialogues) {
	d.getLines().size();                            // +1 Abfrage pro Dialog → N zusätzliche Abfragen
}
```

Ein Ritt für die Liste und danach für jede Rolle ein weiterer: 1 + N Abfragen, wo eine genügt hätte. Drei Lösungen retten das Pferd: ein `join fetch` in einer `@Query`, ein `@EntityGraph` an der Repository-Methode oder eine Abfrage, die genau das benötigte DTO liefert.

```
findAll()          SELECT * FROM dialogue                          1 Abfrage
d1.getLines()      SELECT * FROM line WHERE dialogue_id = 1   ┐
d2.getLines()      SELECT * FROM line WHERE dialogue_id = 2   │    + N Abfragen
...                                                           │
dN.getLines()      SELECT * FROM line WHERE dialogue_id = N   ┘

mit join fetch     SELECT ... FROM dialogue d JOIN line l ...      insgesamt 1 Abfrage
```

`spring.jpa.open-in-view=false` schliesst das Archiv ab, genauer die Datenbank-Session, sobald die Service-Methode endet. Lazy Loading kann dann nicht mehr unbemerkt stattfinden, während der Controller das JSON schreibt. Stattdessen gibt es eine `LazyInitializationException`. Das ist lästig, aber heilsam: Alles Nötige muss bereits im Service geladen werden.

### Kernkonzept: Konfiguration und Profile, wessen Befehl gilt?

- Ein **Profil** ist eine benannte Gruppe von Einstellungen. `application-dev.properties` wird zusätzlich zu `application.properties` geladen, wenn das Profil `dev` aktiv ist (`--spring.profiles.active=dev`). So läuft lokal H2 und in Produktion PostgreSQL, ohne Änderung am Code.
- Für mehrere zusammengehörige Einstellungen ist ein Record mit **`@ConfigurationProperties`** übersichtlicher als viele `@Value`-Felder: Er bündelt alle Keys unter einem Präfix in einem typisierten Objekt.

Was überschreibt was? Je weiter unten, desto höher der Vorrang:

```
application.properties              gemeinsame Standardwerte
      + application-dev.properties  nur mit dem Profil dev, hat bei gleichem Key Vorrang
      + Umgebungsvariablen          haben Vorrang vor beiden Dateien
      + Kommandozeilenargumente     haben Vorrang vor allem anderen
      = die Werte, die bei den Beans ankommen
```

### Schritte

Die Regale sind leer, die Tinte ist angerührt. Zeit für den Umzug.

1. In `build.gradle` diese Dependencies eintragen:

   ```groovy
   dependencies {
   	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
   	implementation 'org.springframework.boot:spring-boot-starter-validation'
   	implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
   	implementation 'org.springframework.boot:spring-boot-starter-flyway'
   	runtimeOnly 'com.h2database:h2'
   	testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
   	testImplementation 'org.springframework.boot:spring-boot-starter-data-jpa-test'
   	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
   }
   ```

   H2 ist eine In-Memory-Datenbank. Es ist keine Installation nötig, und bei jedem Neustart beginnt sie wieder von vorn, mit dem Stand aus den Migrationen. Wer in der Chronik steht, kehrt also jeden Morgen zurück. Wer erst später dazukam, wird weiterhin vergessen. Ganz gebrochen ist der Fluch erst mit PostgreSQL, ohne dass sich dieser Code ändert.

2. `application.properties` ergänzen:

   ```properties
   spring.datasource.url=jdbc:h2:mem:huayuan
   spring.jpa.hibernate.ddl-auto=validate
   spring.jpa.open-in-view=false
   ```

3. `src/main/resources/db/migration/V1__create_word.sql` anlegen:

   ```sql
   CREATE TABLE word (
       id      BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
       hanzi   VARCHAR(20)  NOT NULL UNIQUE,
       pinyin  VARCHAR(60)  NOT NULL,
       meaning VARCHAR(255) NOT NULL
   );
   ```

   Dazu `V2__seed_words.sql` mit den ersten zehn Wörtern. Der Chronist schreibt 茶 als Letzte ein. Im alten Register war sie die Nummer 2, im neuen Archiv trägt sie die **Nummer 10**. Meister Flyway bemerkt es wohl und sagt nichts:

   ```sql
   INSERT INTO word (hanzi, pinyin, meaning) VALUES
       ('你好', 'nǐ hǎo', 'hello'),
       ('谢谢', 'xièxie', 'thank you'),
       ('我', 'wǒ', 'I, me'),
       ('你', 'nǐ', 'you'),
       ('是', 'shì', 'to be'),
       ('不', 'bù', 'not, no'),
       ('人', 'rén', 'person'),
       ('中国', 'Zhōngguó', 'China'),
       ('喝', 'hē', 'to drink'),
       ('茶', 'chá', 'tea');
   ```

4. Die Entity `word/Word.java` anlegen:

   ```java
   package io.mugen.huayuan.word;

   import jakarta.persistence.Column;
   import jakarta.persistence.Entity;
   import jakarta.persistence.GeneratedValue;
   import jakarta.persistence.GenerationType;
   import jakarta.persistence.Id;

   @Entity
   public class Word {

   	@Id
   	@GeneratedValue(strategy = GenerationType.IDENTITY)
   	private Long id;

   	@Column(nullable = false, unique = true)
   	private String hanzi;

   	@Column(nullable = false)
   	private String pinyin;

   	@Column(nullable = false)
   	private String meaning;

   	protected Word() {
   		// braucht JPA
   	}

   	public Word(String hanzi, String pinyin, String meaning) {
   		this.hanzi = hanzi;
   		this.pinyin = pinyin;
   		this.meaning = meaning;
   	}

   	public Long getId() { return id; }
   	public String getHanzi() { return hanzi; }
   	public String getPinyin() { return pinyin; }
   	public String getMeaning() { return meaning; }
   }
   ```

   Warum kein Record? Hibernate braucht einen Konstruktor ohne Argumente, um Objekte aus Zeilen zu erzeugen, und Klassen, die nicht `final` sind, damit es fürs Lazy Loading Unterklassen bilden kann. Der Konstruktor ist `protected`, damit der übrige Code den öffentlichen verwendet. `IDENTITY` bedeutet, dass die Datenbank die Id beim Einfügen vergibt.

5. `word/WordRepository.java` anlegen:

   ```java
   package io.mugen.huayuan.word;

   import java.util.List;

   import org.springframework.data.jpa.repository.JpaRepository;
   import org.springframework.data.jpa.repository.Query;

   public interface WordRepository extends JpaRepository<Word, Long> {

   	boolean existsByHanzi(String hanzi); // Derived Query

   	@Query("""
   			select w from Word w
   			where w.hanzi like concat('%', :q, '%')
   			   or lower(w.pinyin) like lower(concat('%', :q, '%'))
   			   or lower(w.meaning) like lower(concat('%', :q, '%'))
   			order by w.id""")
   	List<Word> search(String q);
   }
   ```

6. `WordResponse` erhält einen Mapper:

   ```java
   public record WordResponse(Long id, String hanzi, String pinyin, String meaning) {

   	static WordResponse from(Word word) {
   		return new WordResponse(word.getId(), word.getHanzi(), word.getPinyin(), word.getMeaning());
   	}
   }
   ```

7. `WordService` durch die Datenbankversion ersetzen. **Der Controller bleibt unverändert.** Hier zahlt sich die strenge Rangordnung aus Folge 2 aus.

   ```java
   package io.mugen.huayuan.word;

   import java.util.List;

   import org.springframework.data.domain.Sort;
   import org.springframework.stereotype.Service;
   import org.springframework.transaction.annotation.Transactional;

   @Service
   @Transactional(readOnly = true)
   public class WordService {

   	private final WordRepository repository;

   	public WordService(WordRepository repository) {
   		this.repository = repository;
   	}

   	public List<WordResponse> findAll(String query) {
   		List<Word> words = (query == null || query.isBlank())
   				? repository.findAll(Sort.by("id"))
   				: repository.search(query.trim());
   		return words.stream().map(WordResponse::from).toList();
   	}

   	public WordResponse findById(Long id) {
   		return repository.findById(id)
   				.map(WordResponse::from)
   				.orElseThrow(() -> new WordNotFoundException(id));
   	}

   	@Transactional
   	public WordResponse create(CreateWordRequest request) {
   		if (repository.existsByHanzi(request.hanzi())) {
   			throw new DuplicateWordException(request.hanzi());
   		}
   		Word saved = repository.save(new Word(request.hanzi(), request.pinyin(), request.meaning()));
   		return WordResponse.from(saved);
   	}

   	@Transactional
   	public void delete(Long id) {
   		if (!repository.existsById(id)) {
   			throw new WordNotFoundException(id);
   		}
   		repository.deleteById(id);
   	}
   }
   ```

### Check

Chun lässt den Palast schliessen und wieder öffnen. Alle warten.

```bash
./gradlew bootRun     # im Log führt Flyway V1 und V2 aus
curl localhost:8080/api/words              # 10 Wörter
curl "localhost:8080/api/words?q=china"    # 中国
```

Zehn Namen, und alle sind noch da. Cha liest ihren eigenen, einmal, zweimal, und presst die Hand vor den Mund. Nur einer fehlt: 水 stand nie in der Chronik.

### Übung: Dem Boten hinterherreiten

«Elf Ritte für zehn Namen?» Lin Yu glaubt es erst, wenn sie es selbst gezählt hat. Chun reicht ihr wortlos die Zügel.

`Word` hat bisher keine Beziehungen, deshalb blieben Lazy Loading und N+1 graue Theorie. Hier bekommt jedes Wort **Beispielsätze** in einer zweiten Tabelle, und jedes der Probleme tritt einmal wirklich auf.

Die folgenden Kapitel bauen nicht auf dieser Übung auf. Sie gehört deshalb auf einen eigenen Branch. Vorher den Stand von Kapitel 4 auf `main` committen, sonst vermischt sich beides:

```bash
git switch -c uebung-lazy-loading
```

#### 1. Die zweite Tabelle

`db/migration/V3__create_example_sentence.sql` anlegen. Die Spalte `word_id` sagt, zu welchem Wort ein Satz gehört:

```sql
CREATE TABLE example_sentence (
    id      BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    word_id BIGINT       NOT NULL REFERENCES word (id) ON DELETE CASCADE,
    hanzi   VARCHAR(100) NOT NULL,
    meaning VARCHAR(255) NOT NULL
);

INSERT INTO example_sentence (word_id, hanzi, meaning) VALUES
    ((SELECT id FROM word WHERE hanzi = '茶'), '我喝茶。', 'I drink tea.'),
    ((SELECT id FROM word WHERE hanzi = '茶'), '你喝茶吗？', 'Do you drink tea?'),
    ((SELECT id FROM word WHERE hanzi = '人'), '我是中国人。', 'I am Chinese.');
```

Dazu die Entity `word/ExampleSentence.java`:

```java
package io.mugen.huayuan.word;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class ExampleSentence {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY) // ohne Angabe wäre @ManyToOne eager
	@JoinColumn(name = "word_id", nullable = false)
	private Word word;

	private String hanzi;

	private String meaning;

	protected ExampleSentence() {
		// braucht JPA
	}

	public String getHanzi() { return hanzi; }
}
```

In `Word` kommt die Gegenseite dazu (mit Imports für `OneToMany`, `List` und `ArrayList`). `mappedBy` nennt das Java-Feld in `ExampleSentence`, das den Foreign Key verwaltet:

```java
@OneToMany(mappedBy = "word") // ohne Angabe lazy
private List<ExampleSentence> sentences = new ArrayList<>();

public List<ExampleSentence> getSentences() { return sentences; }
```

#### 2. N+1 mit eigenen Augen sehen

Ein DTO für die Antwort, `word/WordWithSentences.java`:

```java
package io.mugen.huayuan.word;

import java.util.List;

public record WordWithSentences(String hanzi, List<String> sentences) {

	static WordWithSentences from(Word word) {
		return new WordWithSentences(word.getHanzi(),
				word.getSentences().stream().map(ExampleSentence::getHanzi).toList());
	}
}
```

In `WordService`:

```java
public List<WordWithSentences> findAllWithSentences() {
	return repository.findAll(Sort.by("id")).stream().map(WordWithSentences::from).toList();
}
```

In `WordController`:

```java
@GetMapping("/with-sentences")
public List<WordWithSentences> listWithSentences() {
	return wordService.findAllWithSentences();
}
```

Damit jeder Ritt des Boten sichtbar wird, schreibt Hibernate sein SQL ins Log. In `application.properties`:

```properties
logging.level.org.hibernate.SQL=debug
```

Backend neu starten, einmal aufrufen und im Log die Zeilen mit `org.hibernate.SQL` zählen:

```bash
curl localhost:8080/api/words/with-sentences
```

**Zu sehen sind 11 Abfragen:** eine für die Wörter, danach zehnmal `from example_sentence ... where word_id=?`. Der Bote reitet auch für Wörter, die gar keine Sätze haben, denn das weiss er erst, wenn er im Archiv steht.

#### 3. Ein einziger Ritt

In `WordRepository`:

```java
@Query("select w from Word w left join fetch w.sentences order by w.id")
List<Word> findAllWithSentences();
```

Im Service ersetzt diese Methode das `findAll`:

```java
return repository.findAllWithSentences().stream().map(WordWithSentences::from).toList();
```

Neu starten, gleicher `curl`, gleiche Antwort. **Im Log steht noch 1 Abfrage.**

Zum Ausprobieren: Was ändert sich an der Antwort, wenn `left` wegfällt?

#### 4. Vor verschlossener Tür

Jetzt wird absichtlich ein Fehler eingebaut. Der Service gibt die Entities heraus, ohne die Sätze zu laden, und erst der Controller greift darauf zu.

```java
// WordService
public List<Word> findAllWithSentences() {
	return repository.findAll(Sort.by("id"));
}

// WordController
@GetMapping("/with-sentences")
public List<WordWithSentences> listWithSentences() {
	return wordService.findAllWithSentences().stream().map(WordWithSentences::from).toList();
}
```

**Der `curl` liefert `500`, und im Log steht:**

```
org.hibernate.LazyInitializationException: Cannot lazily initialize collection of role
'io.mugen.huayuan.word.Word.sentences' with key '1' (no session)
```

`no session` ist der entscheidende Teil: Die Wörter sind da, aber das Archiv hat geschlossen, als die Service-Methode endete. Die Sätze lassen sich nicht mehr holen.

#### 5. Das Archiv bleibt offen

In `application.properties` den Wert umstellen und neu starten:

```properties
spring.jpa.open-in-view=true
```

**Die Exception ist weg, aber im Log stehen wieder 11 Abfragen.** Die Einstellung löst das Problem nicht, sie versteckt es. Danach zurück auf `false`.

#### 6. Hinter die Maske schauen

Im Konstruktor von `WordController`:

```java
System.out.println(wordService.getClass());
```

**Beim Start erscheint:**

```
class io.mugen.huayuan.word.WordService$$SpringCGLIB$$0
```

Diese Klasse steht in keiner Datei des Projekts. Es ist der Proxy, den Spring wegen `@Transactional` erzeugt hat.

#### Was gezeigt wurde

| Versuch | Abfragen | Ergebnis |
|---|---|---|
| lazy, Zugriff im Service | 11 | funktioniert, aber N+1 |
| `join fetch` | 1 | so ist es richtig |
| lazy, Zugriff im Controller | 1 | `LazyInitializationException` |
| dasselbe mit `open-in-view=true` | 11 | funktioniert, N+1 bleibt verborgen |

Lin Yu steigt vom Pferd. «Elf», sagt sie. Chun nickt. «Ich weiss.»

### Quiz 4

1. JPA, Hibernate, Spring Data JPA: Was ist was?
2. Was macht `@Transactional`, und wie? Warum startet keine Transaktion, wenn eine `@Transactional`-Methode aus einer anderen Methode derselben Klasse aufgerufen wird?
3. Was ist das N+1-Problem, und welche drei Lösungen gibt es?
4. Lazy und Eager Loading: Was ist der Unterschied? Was ist eine `LazyInitializationException`, und warum taucht sie mit `open-in-view=false` auf?
5. Warum in Produktion Flyway und nicht `ddl-auto=update`?
6. In einer Transaktion wird eine Entity geladen und ein Setter aufgerufen, aber nie `save`. Wird die Änderung gespeichert? Warum?
7. Wie gelingt in Produktion der Wechsel von H2 zu PostgreSQL, ohne Code zu ändern?

---

**Vorschau:** «Ein schöner Palast», sagt Kanzler Wu vor versammeltem Hof. «Aber wer beweist, dass er hält?» Stille. Dann tritt Lin Yu vor. «Prüft uns.» Weiter mit [Folge 5: Das Backend testen](05-testing-the-backend.md).
