## Kapitel 4: Persistenz mit JPA und Flyway

**Was bisher geschah:** Die API ist höflich, prüft ihre Eingaben und vergisst bei jedem Neustart alles, was sie gelernt hat.

**In dieser Folge:** Die Wörter ziehen aus dem Arbeitsspeicher in eine Datenbank um, und der Controller merkt nichts davon. Zu keinem anderen Kapitel gibt es so viele Interviewfragen. Es lohnt sich, langsam vorzugehen und zwischen den Konzepten Pausen einzulegen.

### Kernkonzept: Drei Namen, die zusammengehören

Drei Namen fallen ständig gemeinsam, und im Interview wird gern geprüft, ob der Unterschied klar ist:

- **JPA** (Jakarta Persistence) ist die *Spezifikation*: Interfaces und Annotationen (`@Entity`, `@Id`, `EntityManager`), die beschreiben, wie Java-Objekte auf Tabellen abgebildet werden. Eine Datenbank fragt JPA allein nicht ab.
- **Hibernate** ist die *Implementierung*, die die eigentliche Arbeit erledigt: Es erzeugt das SQL, führt es aus und wandelt Zeilen in Objekte um. Vergleichbar mit der Engine von Prisma oder TypeORM.
- **Spring Data JPA** baut darauf auf und erspart viel Routinecode. Es genügt ein **Repository-Interface**, die Implementierung dazu liefert Spring beim Start.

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

### Kernkonzept: Flyway, das Logbuch der Datenbank

Das Datenbankschema wird versioniert wie Code. In `src/main/resources/db/migration` liegen SQL-Dateien namens `V1__description.sql`, `V2__description.sql` und so weiter. Beim Start prüft Flyway in einer Tabelle, welche davon bereits gelaufen sind, und führt die übrigen der Reihe nach aus. Prisma Migrate und knex arbeiten nach demselben Prinzip.

```
db/migration/ (in Git)            flyway_schema_history (in der Datenbank)
  V1__create_word.sql  ──────────►  1  create word   Checksumme ok   lief schon: überspringen
  V2__seed_words.sql   ──────────►  2  seed words    Checksumme ok   lief schon: überspringen
  V3__add_tags.sql     ── neu ───►  jetzt ausführen, dann Zeile 3 eintragen

V1 nachträglich geändert?  Checksumme passt nicht → Flyway verweigert den Start
```

Zwei Regeln:

- **Eine Migration, die irgendwo gelaufen ist, wird nie wieder geändert.** Flyway merkt sich von jeder eine Checksumme und verweigert den Start, wenn sich eine Datei geändert hat. Für jede Änderung am Schema kommt eine neue Migration hinzu. In einem Logbuch wird nichts ausradiert, es wird fortgeführt.
- **Für das Schema ist Flyway zuständig, nicht Hibernate.** Mit `spring.jpa.hibernate.ddl-auto=validate` *prüft* Hibernate nur, ob Entities und Tabellen zusammenpassen, und bricht andernfalls den Start ab. Hibernate könnte Tabellen auch selbst anlegen oder ändern (`create`, `update`). In Produktion ist das gefährlich: Es kann keine Spalten umbenennen und keine Daten migrieren, und niemand hat das SQL vorher geprüft.

### Kernkonzept: Transaktionen und der Stellvertreter

**`@Transactional`** macht aus allen Datenbankzugriffen einer Methode eine einzige Transaktion. Am Ende wird alles übernommen, oder alles wird zurückgerollt, sobald eine Exception aus der Methode nach aussen dringt. Auf der Klasse gilt die Annotation für alle ihre öffentlichen Methoden.

Im Interview wird vor allem gefragt, wie das funktioniert. Injiziert wird nämlich gar nicht der `WordService` selbst, sondern ein **Proxy**, ein generierter Stellvertreter, der den echten Service umhüllt: Transaktion starten, echte Methode aufrufen, Commit oder Rollback. Das hat Folgen:

- Ruft **eine Methode der Klasse eine andere Methode derselben Klasse** auf, geht der Aufruf direkt ans echte Objekt, am Stellvertreter vorbei. Das `@Transactional` der zweiten Methode wird ignoriert.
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

Während einer Transaktion merkt sich Hibernate jede geladene Entity im **Persistence Context**, einem Cache verwalteter Objekte. Ändert sich ein Feld einer solchen Entity, bemerkt Hibernate das beim Commit und schreibt das `UPDATE` von selbst, ganz ohne `save`. Das nennt sich **Dirty Checking**.

Ein gedachtes Beispiel (die `Word`-Entity dieser App hat keine Setter):

```
in einer @Transactional-Methode        gesendetes SQL    Persistence Context
word = repository.findById(7)...   ──►  SELECT ...        Word 7 + ein Schnappschuss davon
word.setMeaning("green tea")       ──►  noch nichts       Word 7 weicht vom Schnappschuss ab
die Methode endet: Commit          ──►  UPDATE word ...   Dirty Checking hat es bemerkt
```

### Kernkonzept: Lazy Loading und das N+1-Problem

Beziehungen (`@OneToMany`, `@ManyToOne`) können **lazy** sein. Die zugehörigen Zeilen werden dann erst beim ersten Zugriff geladen, mit einer zusätzlichen Abfrage. Das klingt sparsam, führt aber geradewegs zum bekanntesten Performance-Problem von JPA:

```java
List<Dialogue> dialogues = repository.findAll();   // 1 Abfrage
for (Dialogue d : dialogues) {
	d.getLines().size();                            // +1 Abfrage pro Dialog → N zusätzliche Abfragen
}
```

Das gleicht einem Einkauf, bei dem für jede der zehn Zutaten einzeln in den Laden gefahren wird: 1 + N Abfragen, wo eine genügt hätte. Drei Lösungen bieten sich an: ein `join fetch` in einer `@Query`, ein `@EntityGraph` an der Repository-Methode oder eine Abfrage, die genau das benötigte DTO liefert.

```
findAll()          SELECT * FROM dialogue                          1 Abfrage
d1.getLines()      SELECT * FROM line WHERE dialogue_id = 1   ┐
d2.getLines()      SELECT * FROM line WHERE dialogue_id = 2   │    + N Abfragen
...                                                           │
dN.getLines()      SELECT * FROM line WHERE dialogue_id = N   ┘

mit join fetch     SELECT ... FROM dialogue d JOIN line l ...      insgesamt 1 Abfrage
```

`spring.jpa.open-in-view=false` sorgt dafür, dass die Datenbank-Session geschlossen ist, sobald die Service-Methode endet. Lazy Loading kann dann nicht mehr unbemerkt stattfinden, während der Controller das JSON schreibt. Stattdessen gibt es eine `LazyInitializationException`. Das ist lästig, aber heilsam: Alles Nötige muss bereits im Service geladen werden.

### Kernkonzept: Konfiguration und Profile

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

   H2 ist eine In-Memory-Datenbank. Es ist keine Installation nötig, und bei jedem Neustart beginnt sie wieder von vorn, mit dem Stand aus den Migrationen. Zum Lernen ist das ideal. Dauerhaft gespeichert wird später mit PostgreSQL, ohne dass sich dieser Code ändert.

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

   Dazu `V2__seed_words.sql` mit den ersten zehn Wörtern:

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

7. `WordService` durch die Datenbankversion ersetzen. **Der Controller bleibt unverändert.** Hier zahlen sich die Schichten aus Kapitel 2 aus.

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

```bash
./gradlew bootRun     # im Log führt Flyway V1 und V2 aus
curl localhost:8080/api/words              # 10 Wörter
curl "localhost:8080/api/words?q=china"    # 中国
```

### Quiz 4

1. JPA, Hibernate, Spring Data JPA: Was ist was?
2. Was macht `@Transactional`, und wie? Warum startet keine Transaktion, wenn eine `@Transactional`-Methode aus einer anderen Methode derselben Klasse aufgerufen wird?
3. Was ist das N+1-Problem, und welche drei Lösungen gibt es?
4. Lazy und Eager Loading: Was ist der Unterschied? Was ist eine `LazyInitializationException`, und warum taucht sie mit `open-in-view=false` auf?
5. Warum in Produktion Flyway und nicht `ddl-auto=update`?
6. In einer Transaktion wird eine Entity geladen und ein Setter aufgerufen, aber nie `save`. Wird die Änderung gespeichert? Warum?
7. Wie gelingt in Produktion der Wechsel von H2 zu PostgreSQL, ohne Code zu ändern?

---

**Nächste Folge:** Es läuft alles, heisst es. Im Interview zählt aber der Nachweis. Den liefert [Kapitel 5](05-testing-the-backend.md).
