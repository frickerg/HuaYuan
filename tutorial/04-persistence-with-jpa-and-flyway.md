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

### Quiz 4

1. JPA, Hibernate, Spring Data JPA: Was ist was?
- JPA: Spezifikation für die Abbildung der Datenbankstruktur als Java-Objekte
- Hibernate: Das ORM, welches die Datenbank-Entities auf die JPA Spezifikation mappt und auch SQL effektiv ausführt
- Erzeugt aus einem Repository-Interface die fertige Klasse
2. Was macht `@Transactional`, und wie? Warum startet keine Transaktion, wenn eine `@Transactional`-Methode aus einer anderen Methode derselben Klasse aufgerufen wird?
- Transactional bündelt alle Aktionen als eine einzige Transaktion zusammen und committed sie bei Erfolg, oder macht bei einem unerwarteten Fehler ein rollback
- Wenn wir von Aussen eine Methode aufrufen, die nicht Transactional ist, gibt es auch kein Rollback. Wir müssen also alle Methoden als @Transactional kennzeichnen, wo wir eine Transaktion erwarten und von Aussen ansprechen
- Warum: Spring wrappt beim Starten einen Proxy um die einzelnen Services. Dieser Proxy startet bei jedem Aufruf von aussen die Transaktion. Ein Aufruf innerhalb derselben Klasse geht an ihm vorbei.
3. Was ist das N+1-Problem, und welche drei Lösungen gibt es?
- Eine Abfrage lädt eine Liste mit N Entities. Greift man danach bei jeder Entity auf eine lazy Beziehung (z.B. verknüpfte Entity) zu, folgt pro Entity eine weitere Abfrage (1 + N).
- join fetch in der query, bringt die Daten der Zeilen grad mit
- @EntityGraph für das Mitladen eines Felds (wird gemappt auf Java Entity)
- Frage eine Liste von DTOs ab mit den Daten, die wir effektiv brauchen
4. Lazy und Eager Loading: Was ist der Unterschied? Was ist eine `LazyInitializationException`, und warum taucht sie mit `open-in-view=false` auf?
- Eager: alle Zeilen aus einer verknüpften Tabelle werden mitgeschickt
- Lazy: Zeilen aus einer verknüften Tabelle werden erst beim Aufruf dieser Daten abgeholt
- Bei einer LazyInitializationException werden Daten erst abgerufen, nachdem die Session schon geschlossen wurde. Abhilfe schafft, wenn man z.B. über ein join fetch die verknüpften Entities schon bei der Abfrage mit abholt.
- Mit open-in-view=false schliesst die Session am Ende der Service-Methode. Controller greift dann zu spät.
5. Warum in Produktion Flyway und nicht `ddl-auto=update`?
- Flyway macht geprüfte Migrations, ddl-auto ist hier nichts zu suchen, weil dann Hibernate ohne Prüfung Tabellen kreieren oder löschen kann
6. In einer Transaktion wird eine Entity geladen und ein Setter aufgerufen, aber nie `save`. Wird die Änderung gespeichert? Warum?
- Ja wird sie, weil nach Abschluss der Transactional-Methode ein Update ausgeführt wird, wenn sich was ändert.
- Die Daten sind also gespiegelt
7. Wie gelingt in Produktion der Wechsel von H2 zu PostgreSQL, ohne Code zu ändern?
- SPRING_DATASOURCE_URL, flyway-database-postgresql und entsprechendem pg-Treiber im build.gradle

---

**Vorschau:** «Ein schöner Palast», sagt Kanzler Wu vor versammeltem Hof. «Aber wer beweist, dass er hält?» Stille. Dann tritt Lin Yu vor. «Prüft uns.» Weiter mit [Folge 5: Das Backend testen](05-testing-the-backend.md).
