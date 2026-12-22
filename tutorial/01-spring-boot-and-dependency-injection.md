# Teil 1: Der Frühlingspalast (Backend)

## Kapitel 1: Spring Boot und Dependency Injection

*Folge 1: Das Erwachen*

Lin Yu schlägt die Augen auf. Über ihr geschnitzte Balken, vor dem Fenster Pflaumenblüten. Eben noch sass sie in ihrer Werkstatt im Lande React und reparierte einen `useEffect`. Nun steht eine Frau in grünem Brokat an ihrem Bett.

«Endlich wach», sagt Oberhofmeisterin Chun. «Im Palast wartet Arbeit.»

«Ich brauche Werkzeug. Ich mache mir schnell ein `new`...»

Die Dienerinnen erstarren. Irgendwo zerspringt eine Teeschale.

«In diesem Haus», sagt Chun sehr ruhig, «ruft niemand selbst `new`.»

**In dieser Folge:** Zwei kleine Klassen treten in den Dienst des Palastes. Nirgends steht ein `new`, das sie erzeugt, und trotzdem antwortet am Ende ein laufender Webserver mit einem persönlichen Gruss. Woher kommen die Objekte? Wer hat den Server gestartet? Hinter beidem steckt Chun, ausserhalb der Palastmauern besser bekannt als **Spring**. Ihr Prinzip ist das wichtigste im ganzen Backend.

Keine andere Folge enthält so viel Theorie. Wer lieber zuerst etwas laufen sieht, beginnt bei den **Schritten**, baut die zwei Klassen und liest danach, was dabei geschehen ist.

### Spring und Spring Boot: Die Herrin und ihr Haushalt

**Spring** ist ein umfangreiches Framework für Java-Anwendungen. Sein Kern ist ein *Container*, der Objekte erzeugt und miteinander verbindet. Rundherum gibt es Module: Spring MVC für Web-Requests, Spring Data für Datenbanken, Spring Security und viele mehr.

Früher war der Dienst bei Hofe eine Qual. Klassisches Spring verlangte Berge von Papier: XML-Dateien, eine `web.xml` und eine WAR-Datei, die in einen separat installierten Tomcat kopiert wurde. **Spring Boot** ist eine Schicht über Spring, die diese Vorarbeit übernimmt:

- **Sinnvolle Voreinstellungen:** Das Web-Modul genügt, und auf Port 8080 läuft ein Webserver, ohne eine Zeile Konfiguration.
- **Ein eingebauter Server:** Tomcat läuft *innerhalb* der App. Diese ist eine normale `main`-Methode und startet wie `node server.js`.
- **Starter:** Eine einzige Dependency bringt ein ganzes Feature mit, in Versionen, die zusammenpassen. `spring-boot-starter-webmvc` liefert Spring MVC, Jackson (die JSON-Library) und Tomcat.

Dazu kommen einige Neuerungen im modernen Java, die im Tutorial eine Rolle spielen:

- Die alten `javax.*`-Packages dieser APIs heissen jetzt **`jakarta.*`** (`jakarta.persistence`, `jakarta.validation`).
- **Records** (`record Point(int x, int y) {}`) sind unveränderliche Datenklassen. Konstruktor, Zugriffsmethoden, `equals` und `hashCode` werden automatisch erzeugt. Sie übernehmen die Rolle, die in TypeScript ein `type` für Daten hat.
- Auch `var`, Text Blocks (`"""`), Switch Expressions und `stream().toList()` sind verfügbar.

### Kernkonzept: Inversion of Control und Dependency Injection

Lin Yu versteht die Aufregung nicht. In ihrer alten Werkstatt nahm sich jeder, was er brauchte. Chun führt sie wortlos in eine Kammer voller identischer, verstaubter Diener. «Jeder Minister hat sich seinen eigenen mitgebracht», sagt sie. «Niemand weiss mehr, welcher der echte ist.»

So sieht eine Klasse aus, die sich ohne Framework selbst besorgt, was sie braucht:

```java
class HelloController {
	private final GreetingService service = new GreetingService("Hello"); // fest verdrahtet
}
```

Damit bestimmt der `HelloController`, *welcher* `GreetingService` verwendet und wie er gebaut wird. Im Test lässt er sich nicht durch eine Attrappe ersetzen, und jede weitere Klasse mit demselben Bedarf baut sich ihre eigene Kopie.

Chuns Hausordnung heisst **Dependency Injection**. Die Klasse meldet nur ihren Bedarf an, und zwar über die Parameter ihres Konstruktors. Für die Lieferung ist jemand anderes zuständig:

```java
class HelloController {
	private final GreetingService service;

	HelloController(GreetingService service) { // «Ich brauche einen GreetingService»
		this.service = service;
	}
}
```

Dieser Jemand ist Chun selbst, technisch gesprochen der **Spring-Container**, auch `ApplicationContext` genannt. Jeden Morgen beim Start erledigt sie drei Dinge. Der Container

1. **findet** alle Klassen, die mit `@Component`, `@Service`, `@RestController` und Ähnlichem markiert sind. Das heisst *Component Scanning*. Die Annotation ist das Siegel, ohne das niemand in den Dienst aufgenommen wird.
2. **erzeugt** von jeder eine Instanz. Diese verwalteten Objekte heissen **Beans**.
3. liest die Parameter jedes Konstruktors und **übergibt** die passenden Beans. Um die richtige Reihenfolge kümmert er sich selbst.

```
Ohne DI                                  Mit DI
                                         ┌─ Spring-Container ───────────────┐
HelloController                          │                                  │
  └─ new GreetingService("Hello")        │  GreetingService (Bean)          │
     innen gebaut: nicht austauschbar,   │        │ wird in den Konstruktor │
     jede Klasse baut eine eigene Kopie  │        ▼ hineingereicht          │
                                         │  HelloController (Bean)          │
                                         └──────────────────────────────────┘
```

Das ist **Inversion of Control**, die Umkehrung der Kontrolle: Nicht der eigene Code ruft `new` auf und verknüpft die Objekte, sondern das Framework. In ASP.NET Core entspricht das `builder.Services.AddScoped<...>()`, nur findet Spring die Klassen über Annotationen statt über eine Registrierungsliste. In React kommt Context dem Prinzip am nächsten: Eine Component erhält einen Wert, ohne ihn selbst zu erzeugen.

**Vier Begriffe, die bei Hofe ständig verwechselt werden.** Jeder beantwortet eine *andere* Frage:

| Begriff | Die Frage | Kurze Antwort |
|---|---|---|
| **Bean** | *Was* verwaltet Spring? | Jedes Objekt, das der Container erzeugt hat und behält. `GreetingService` und `HelloController` sind Beans. Ein `String`, der in einer Methode entsteht, ist keine. |
| **Dependency Injection** | *Wie* kommt eine Klasse an die Objekte, die sie braucht? | Sie werden von aussen hineingereicht, meist über den Konstruktor. Die Klasse ruft nicht selbst `new` auf. |
| **Inversion of Control** | *Wer* hat das Sagen? | Das Framework, nicht der eigene Code. Es erzeugt die Objekte, verbindet sie und ruft den eigenen Code im richtigen Moment auf. |
| **Singleton-Scope** | *Wie viele* Instanzen gibt es? | Eine pro Bean, die sich alle teilen. Das ist eine eigene Entscheidung: DI würde genauso funktionieren, wenn jede Klasse eine frische Instanz bekäme. |

IoC ist das allgemeine Prinzip, DI sein bekanntestes Beispiel. Ein zweites folgt in den Schritten: Die Methode `hello(...)` wird im eigenen Code nirgends aufgerufen. Das übernimmt Spring, sobald ein Request eintrifft. Bei Hofe spricht niemand ungefragt, es wird gerufen.

Der Satz «Ein Objekt wird herumgereicht, statt es ständig neu zu erzeugen» vermischt also zwei Dinge. Das *Herumreichen* ist DI, dass es *nur eines davon* gibt, ist Singleton-Scope. Im Interview lohnt es sich, beides sauber zu trennen.

**Das Wichtigste in Kürze:**

- **Stereotype-Annotationen:** `@Component` ist die allgemeine. `@Service`, `@Repository` und `@Controller`/`@RestController` leisten dasselbe, teils noch etwas mehr, und zeigen zusätzlich, wozu die Klasse dient. Der Vergleich folgt weiter unten.
- **Constructor Injection** ist der Standard. Hat eine Klasse genau einen Konstruktor, verwendet Spring ihn automatisch, `@Autowired` ist überflüssig. Felder können `final` sein, und Tests rufen den Konstruktor direkt auf.
- **`@Bean`** ist für fremde Klassen gedacht, die sich nicht annotieren lassen, etwa den Client eines Drittanbieters. Eine Methode in einer `@Configuration`-Klasse baut das Objekt, und Spring registriert den Rückgabewert als Bean.
- **Scope:** Standardmässig ist jede Bean ein **Singleton**, also eine Instanz für die ganze App und für alle Requests gleichzeitig. Daten eines einzelnen Requests haben in ihren Feldern nichts verloren, sonst überschreiben sich zwei Benutzer gegenseitig.

```
Request von User A ──┐
Request von User B ──┼──► die eine GreetingService-Instanz (geteilt, also keine Felder pro User)
Request von User C ──┘
```

**Die Stereotype-Annotationen im Vergleich.** Alle fünf machen eine Klasse zur Bean, die beim Component Scanning gefunden wird. Sie unterscheiden sich darin, was Spring zusätzlich tut:

| Annotation | Gehört auf | Was sie über `@Component` hinaus tut | In dieser App |
|---|---|---|---|
| `@Component` | jede Klasse, die Spring verwalten soll und die in keine andere Rolle passt: Helfer, Mapper, geplante Jobs | nichts, sie ist die Basis der anderen | nicht verwendet |
| `@Service` | Geschäftslogik, also die Regeln («keine doppelten Wörter») | am Verhalten nichts. Sie benennt nur die Schicht, für Menschen und für Tools | `GreetingService`, `WordService` |
| `@Repository` | eine Klasse, die selbst mit der Datenbank spricht | **Exception Translation**: Datenbankfehler (`SQLException`, Hibernate-Exceptions) kommen als `DataAccessException`-Typen von Spring heraus. Der aufrufende Code bleibt so unabhängig von der Datenbank-Library | nicht nötig: Spring Data erzeugt `WordRepository` aus dem Interface (Kapitel 4) und übersetzt die Exceptions selbst |
| `@Controller` | einen Web-Controller, der **HTML-Seiten** liefert | Spring MVC registriert die `@GetMapping`- und `@PostMapping`-Methoden als Routen. Der Rückgabewert ist der **Name eines Templates** (`"words/list"`) | nicht verwendet, die App rendert keine Seiten auf dem Server |
| `@RestController` | einen Web-Controller für eine **JSON API** | `@Controller` + `@ResponseBody`: Der Rückgabewert ist der **Response Body**, den Jackson in JSON umwandelt | `HelloController`, `WordController` |

In der IDE lässt sich das nachprüfen: Über der Definition von `@Service` steht tatsächlich `@Component`. Deshalb findet der Scan sie alle. Auch mit `@Component` auf jeder Klasse würde fast alles funktionieren, nur die Zusatzfunktionen von `@Repository` und `@Controller` gingen verloren. Die genaueren Namen zeigen beim Lesen aber sofort, zu welcher Schicht eine Klasse gehört.

### Kernkonzept: Constructor Injection oder Field Injection?

In der Nacht klopft es. Ein hagerer Mann in Grau steht vor der Tür, das Gesicht im Schatten: Kanzler Wu. Sein Name schreibt sich 无, «nichts».

«Warum so umständlich, Meisterin Lin?», flüstert er. «Lasst den Konstruktor leer. Ich lege die Diener später hinein. Bestimmt.»

Für die Übergabe gibt es zwei gängige Wege. Bei der **Field Injection** steht `@Autowired` auf einem Feld:

```java
@RestController
public class HelloController {

	@Autowired
	private GreetingService greetingService; // setzt Spring erst, wenn das Objekt schon existiert
}
```

Bei der **Constructor Injection**, die dieses Tutorial verwendet, kommt alles über den Konstruktor:

```java
@RestController
public class HelloController {

	private final GreetingService greetingService;

	public HelloController(GreetingService greetingService) {
		this.greetingService = greetingService;
	}
}
```

Das ist Wus Angebot. Field Injection braucht weniger Code und wirkt deshalb verlockend. Trotzdem spricht fast alles für den Konstruktor:

| | Field Injection | Constructor Injection |
|---|---|---|
| **`final`-Felder** | unmöglich: Java verlangt, dass ein `final`-Feld im Konstruktor gesetzt wird, und Spring kommt hier erst *danach* | ja, das Feld kann nie neu belegt werden oder leer bleiben |
| **Tests ohne Spring** | `new HelloController()` liefert ein Objekt, dessen Feld `null` ist. Zum Füllen sind Spring oder Reflection nötig | `new HelloController(new FakeGreetingService())`: pures Java, kein Container, schnell |
| **Sichtbare Abhängigkeiten** | versteckt zwischen den anderen Feldern | der Konstruktor listet alles auf, was die Klasse braucht. Stehen dort 8 Parameter, ist sie offensichtlich für zu vieles zuständig |
| **Fehlende Abhängigkeit** | das Objekt kann unvollständig existieren, der Fehler durch `null` zeigt sich erst später | ohne Abhängigkeiten entsteht das Objekt gar nicht erst |

Lin Yu erinnert sich an ihr altes Handwerk und durchschaut den Kanzler. Constructor Injection gleicht einer Funktion, die alles Nötige als Parameter erhält. Field Injection gleicht einer Funktion, die globale Variablen liest und darauf vertraut, dass sie jemand rechtzeitig gesetzt hat. Bleibt dieser Jemand aus, steht dort `null`. Wus wahrer Name.

### Kernkonzept: `@Component` oder `@Bean`?

«Und Gäste aus fremden Reichen?», fragt Lin Yu am nächsten Morgen. «Sie tragen unser Siegel nicht.» Chun lächelt zum ersten Mal. «Für Gäste schreiben wir eine Einladung.»

Das Siegel ist `@Component`, die Einladung ist `@Bean`. In beiden Fällen entsteht eine Bean. Der Unterschied liegt darin, **wo die Annotation steht**, und das hängt davon ab, ob sich die Klasse bearbeiten lässt.

**`@Component` (oder `@Service` usw.) steht auf einer selbst geschriebenen Klasse.** Der Scan findet sie, Spring ruft ihren Konstruktor auf.

**`@Bean` steht auf einer Methode** in einer `@Configuration`-Klasse. Dieser Weg ist für Objekte gedacht, deren Klasse sich *nicht* annotieren lässt, weil sie aus dem JDK oder einer Library stammt. Die Methode baut das Objekt, Spring ruft sie einmal auf und behält das Ergebnis als Bean.

```java
package io.mugen.huayuan.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

	@Bean
	public Clock clock() { // java.time.Clock gehört zum JDK, @Component geht dort nicht
		return Clock.systemDefaultZone();
	}
}
```

Jede Bean kann nun in ihrem Konstruktor eine `Clock` verlangen, genau wie einen `GreetingService`. Später wird das nützlich: Der Spaced-Repetition-Teil muss die aktuelle Zeit kennen, um fällige Karten zu finden. Im Test tritt eine `Clock` an ihre Stelle, die stillsteht.

```
@Component / @Service                     @Bean
──────────────────────                    ─────────────────────────────
steht auf: einer eigenen Klasse           steht auf: einer Methode in @Configuration
gefunden:  per Component Scanning         gefunden:  Spring ruft die Methode auf
gebaut:    Spring ruft den Konstruktor    gebaut:    eigener Code in der Methode
für:       Services, Controller, ...      für:       Klassen aus JDK und Libraries oder
                                                     Objekte mit eigenem Setup-Code
```

`@Bean`-Methoden eignen sich auch, wenn ein blosser Konstruktoraufruf nicht genügt: wenn mehrere Properties zu lesen sind, zwischen Implementierungen gewählt oder ein Library-Client eingestellt werden muss.

### Kernkonzept: Bean-Scopes und die vertauschten Gäste

Skandal beim Neujahrsempfang. Lady Anna verneigt sich, und der Herold ruft laut in den Saal: «Willkommen, Ben!» Entsetztes Schweigen hinter den Fächern. War es Verrat?

Der **Scope** einer Bean legt fest, wie viele Instanzen Spring erzeugt und wie lange sie leben:

| Scope | Instanzen | Einstellung |
|---|---|---|
| **singleton** (Standard) | eine für die ganze Anwendung | keine nötig |
| **prototype** | jedes Mal eine neue, wenn die Bean injiziert oder angefordert wird | `@Scope("prototype")` |
| **request** | eine pro HTTP-Request | `@RequestScope` |
| **session** | eine pro HTTP-Session eines Users | `@SessionScope` |

Kein Verrat, nur ein schlechtes Gedächtnis zur falschen Zeit. Fast immer ist Singleton richtig, auch diese App braucht nichts anderes. Tomcat bearbeitet Requests aber auf vielen Threads gleichzeitig, und alle verwenden *dieselbe* Instanz. Ein einziger Herold begrüsst also alle Gäste. Wehe, er notiert sich den Namen auf einem gemeinsamen Zettel:

```java
@Service
public class GreetingService {

	private String currentName; // ❌ ein Feld, das sich alle Requests teilen

	public String greet(String name) {
		this.currentName = name;
		// ... ein paar Mikrosekunden vergehen ...
		return "Hello, " + currentName + "!";
	}
}
```

```
Zeit ──────────────────────────────────────────────────────────────►
Thread A:  currentName = "Anna" ............ return "Hello, " + currentName  →  "Hello, Ben!" ❌
Thread B:            currentName = "Ben" ... return "Hello, " + currentName  →  "Hello, Ben!"
```

Bens Name wird genau zwischen Annas Schreib- und Lesezugriff gespeichert, und schon wird Anna als Ben begrüsst. Hier kostet das nur das Gesicht. Bei echten Daten (wessen Karten sind fällig, wessen Antwort wird bewertet) geraten die Konten zweier Menschen durcheinander. Besonders tückisch: Solange nur eine Person die App benutzt, fällt der Fehler praktisch nie auf.

Chuns Regel, in Stein gemeisselt: In die Felder eines Singletons gehört nur, **was sich von Request zu Request nicht ändert**, also andere Beans oder Konfiguration wie `greeting`, am besten `final`. Alles, was zu einem einzelnen Request gehört, steht in Parametern und lokalen Variablen. Davon hat jeder Thread seine eigenen.

### Kernkonzept: Zwei Beans für denselben Typ

Zwei Männer knien vor dem Thron, in der gleichen Robe, mit dem gleichen Siegel. «Ich bin der Greeter», sagt der eine. «Ich bin der Greeter», sagt der andere auf Chinesisch.

Injiziert wird **nach Typ**: `HelloController(GreetingService s)` verlangt die Bean vom Typ `GreetingService`. Solange es genau eine gibt, ist die Sache klar. Was aber, wenn ein Interface zwei Implementierungen hat?

```java
public interface Greeter { String greet(String name); }

@Service public class EnglishGreeter implements Greeter { ... } // "Hello, Anna!"
@Service public class ChineseGreeter implements Greeter { ... } // "你好, Anna!"

@RestController
public class HelloController {
	public HelloController(Greeter greeter) { ... } // welcher denn?
}
```

Chun rät nicht. Sie schliesst das Tor. **Die App bricht den Start ab** und meldet:

```
Parameter 0 of constructor in io.mugen.huayuan.hello.HelloController required a single bean, but 2 were found:
	- chineseGreeter: defined in file [.../ChineseGreeter.class]
	- englishGreeter: defined in file [.../EnglishGreeter.class]
```

Das ist Absicht und durchaus ein Vorteil: Die Mehrdeutigkeit fällt schon beim Start auf und nicht erst beim ersten Request. Drei Urteile sind möglich:

1. **`@Primary`** kennzeichnet eine Implementierung als Standard, der überall gilt, wo nichts anderes verlangt wird.

   ```java
   @Primary
   @Service public class EnglishGreeter implements Greeter { ... }
   ```

2. **`@Qualifier`** an der Stelle, an der injiziert wird, wählt über den **Bean-Namen**. Ohne eigene Angabe ist das der Klassenname mit kleinem Anfangsbuchstaben (`chineseGreeter`).

   ```java
   public HelloController(@Qualifier("chineseGreeter") Greeter greeter) { ... }
   ```

3. **Alle nehmen:** `List<Greeter> greeters` erhält sämtliche Implementierungen. Das ist praktisch, wenn wirklich alle gebraucht werden, zum Beispiel eine Liste von Prüfregeln, die nacheinander laufen.

`@Primary` gilt für die ganze App. `@Qualifier` gilt an einer einzelnen Stelle und hat dort Vorrang.

*Am Rande:* Heisst der Konstruktorparameter zufällig wie eine Bean (`Greeter chineseGreeter`), entscheidet Spring anhand dieses Namens, und der Fehler verschwindet. Verlässlich ist das nicht, denn dann ändert schon das Umbenennen einer Variable das Verhalten. Ein ausdrückliches `@Primary` oder `@Qualifier` ist die bessere Wahl.

### Kernkonzept: Auto-Configuration

Eines beschäftigt Lin Yu noch immer. Die Lampen brennen, bevor jemand sie anzündet. Der Tee steht bereit, bevor jemand danach fragt. «Wer macht das alles?» Chun reicht ihr eine Schriftrolle. Darauf stehen Hunderte Sätze, und jeder beginnt mit «Falls».

`HuaYuanApplication` trägt eine einzige Annotation, `@SpringBootApplication`. In ihr stecken drei:

- `@ComponentScan` durchsucht dieses Package (`io.mugen.huayuan`) **und alle Unterpackages** nach Components.
- `@Configuration` erlaubt der Klasse, selbst `@Bean`-Methoden zu enthalten. (Genau genommen steht dort `@SpringBootConfiguration`, eine Spezialform davon.)
- `@EnableAutoConfiguration` schaltet die Voreinstellungen von Spring Boot ein.

Die Annotation umhüllt die anderen Klassen nicht, sie fasst nur drei Annotationen zusammen. Entscheidend ist das **Package**, in dem die Klasse liegt. Es ist die Palastmauer, denn nur innerhalb wird gesucht:

```
io.mugen.huayuan                     ← hier wohnt HuaYuanApplication: hier beginnt der Scan
├── HuaYuanApplication
├── hello
│   ├── GreetingService              ✅ gefunden (Unterpackage)
│   └── HelloController              ✅ gefunden
└── word
    └── WordService                  ✅ gefunden
io.mugen.tools
└── PinyinHelper (@Component)        ❌ nie gescannt: keine Bean
```

Eine Klasse ausserhalb der Mauer löst für sich genommen keinen Fehler aus. Spring bemerkt sie schlicht nicht. Zum Fehler kommt es erst, wenn eine andere Bean sie im Konstruktor verlangt:

```
Parameter 0 of constructor in io.mugen.huayuan.hello.HelloController
required a bean of type 'io.mugen.tools.PinyinHelper' that could not be found.
```

Importieren und mit `new` erzeugen lässt sich die Klasse weiterhin wie jede andere. Sie wird nur nicht verwaltet und nicht injiziert. Aus demselben Grund muss die `package`-Zeile zum Ordner passen, sonst landet ein `GreetingService` unbemerkt am falschen Ort.

**Und woher kommt nun der Webserver?** Das steht auf der Schriftrolle. Auto-Configuration ist eine grosse Sammlung von Konfigurationen, die an Bedingungen geknüpft sind. Falls Tomcat auf dem Classpath liegt und noch kein Webserver definiert ist, wird einer erzeugt. Falls ein Datenbanktreiber vorhanden ist, wird ein Connection Pool angelegt. Eine neue Dependency in `build.gradle` schaltet deshalb ein ganzes Feature ein. Gibt es bereits eine eigene Bean desselben Typs, verwendet Boot in aller Regel diese.

```
auf dem Classpath (build.gradle)    Regel                                   Ergebnis
spring-boot-starter-webmvc     ──►  «Tomcat da, kein Server definiert?» ──► Tomcat auf :8080
ein Datenbanktreiber (H2)      ──►  «Treiber da, kein Pool definiert?»  ──► ein Connection Pool
eigene @Bean dieses Typs       ──►  «Bean gibt es schon»                ──► Boot erzeugt keine
```

Boot stützt sich also auf zwei Fragen: Was liegt auf dem Classpath? Welche Beans gibt es schon? Daraus ergeben sich zwei Möglichkeiten, einzugreifen:

| Möglichkeit | Was er bewirkt | Beispiel |
|---|---|---|
| **Properties** (`application.properties`) | sie *justieren* die Bean von Boot. Boot baut sie weiterhin, aber mit den eigenen Werten | `server.port=9090` behält Boots Tomcat, nur auf einem anderen Port |
| **Eigene Bean** (`@Bean` oder `@Component`) | sie *ersetzt* Boots Bean. Die Regel sieht, dass es schon eine gibt, und überspringt | eine eigene `JsonMapper`-Bean ersetzt die JSON-Einstellungen von Boot |

Um ein Feature ganz auszuschalten, wird seine Dependency aus `build.gradle` entfernt. Ohne Library auf dem Classpath ist die Bedingung nie erfüllt.

Wie Boot entschieden hat, zeigt ein Start mit `--debug` (`./gradlew bootRun --args='--debug'`). Im Log steht dann der *Condition Evaluation Report*: jede Auto-Configuration, ob ihre Bedingungen erfüllt waren und warum.

**Konfigurationswerte** stehen in `src/main/resources/application.properties`. Spring liest sie beim Start, und `@Value("${some.key}")` übergibt einen davon an eine Bean. Jeder Wert lässt sich per Umgebungsvariable (`HUAYUAN_GREETING=Hi`) oder Kommandozeilenargument überschreiben, ganz ähnlich wie mit `process.env`.

### Schritte

Chun legt einen Pinsel auf den Tisch. «Genug geredet. Zeigt, was Ihr gelernt habt.»

1. `backend/src/main/java/io/mugen/huayuan/HuaYuanApplication.java` öffnen und lesen. Das ist die ganze App.
2. In `backend/src/main/resources/application.properties` eine Property ergänzen:

   ```properties
   spring.application.name=huayuan
   huayuan.greeting=Hello
   ```

3. `hello/GreetingService.java` anlegen, in einem neuen Package `hello` neben `HuaYuanApplication.java`:

   ```java
   package io.mugen.huayuan.hello;

   import org.springframework.beans.factory.annotation.Value;
   import org.springframework.stereotype.Service;

   @Service
   public class GreetingService {

   	private final String greeting;

   	public GreetingService(@Value("${huayuan.greeting}") String greeting) {
   		this.greeting = greeting;
   	}

   	public String greet(String name) {
   		return greeting + ", " + name + "!";
   	}
   }
   ```

4. `hello/HelloController.java` anlegen:

   ```java
   package io.mugen.huayuan.hello;

   import org.springframework.web.bind.annotation.GetMapping;
   import org.springframework.web.bind.annotation.RequestParam;
   import org.springframework.web.bind.annotation.RestController;

   @RestController
   public class HelloController {

   	private final GreetingService greetingService;

   	public HelloController(GreetingService greetingService) { // liefert Spring
   		this.greetingService = greetingService;
   	}

   	@GetMapping("/api/hello")
   	public Greeting hello(@RequestParam(defaultValue = "World") String name) {
   		return new Greeting(greetingService.greet(name));
   	}

   	public record Greeting(String message) {
   	}
   }
   ```

   Den Record wandelt Jackson automatisch in JSON um.

### Was beim Start passiert

Damit ist das Rätsel vom Anfang gelöst. So verläuft ein Morgen im Palast:

1. `./gradlew bootRun` kompiliert den Code und ruft `main` auf, und `main` ruft `SpringApplication.run(...)` auf.
2. Spring durchsucht `io.mugen.huayuan` und findet `GreetingService` (`@Service`) und `HelloController` (`@RestController`).
3. Zuerst entsteht der `GreetingService`, mit `huayuan.greeting` aus den Properties. Danach entsteht der `HelloController` und erhält den Service über den Konstruktor.
4. Die Auto-Configuration findet Spring MVC und Tomcat auf dem Classpath, startet Tomcat auf Port 8080 und registriert die Routen des Controllers.
5. Ein Request an `/api/hello?name=Guillaume` landet bei `hello(...)`. Spring füllt `name` aus dem Query-String und wandelt den zurückgegebenen `Greeting`-Record in JSON um.

**Kurz zu Gradle:** `build.gradle` ist die `package.json` des Backends, mit Dependencies und Build-Plugins. `./gradlew` ist ein kleines Skript, das mit im Repo liegt. Es lädt die passende Gradle-Version und führt sie aus, so wie `npx` ein Tool in fester Version startet. Die üblichen Tasks sind `bootRun` (starten), `test` und `build` (erzeugt ein lauffähiges JAR in `build/libs/`). Nach jeder Änderung an `build.gradle` muss das Gradle-Projekt in der IDE neu geladen werden, damit sie die neuen Dependencies kennt.

**Warum bleibt der Fortschritt bei etwa 80 % stehen?** Das ist kein Fehler. Gradle zählt *Tasks*, und `bootRun` ist die laufende App selbst. Dieser Task endet also erst mit der App. Solange der Server läuft, steht dort etwa `80% EXECUTING > :bootRun`, so wie auch `npm start` das Terminal belegt. Bereit ist die App, sobald im Log `Started HuaYuanApplication` erscheint. Mit Ctrl+C wird sie beendet.

```
./gradlew bootRun
  compileJava ─► processResources ─► classes ─► bootRun ════════════════════════► Ctrl+C
  └──────────── ein paar Sekunden ─────────┘    └───────── hier läuft die App ────────┘
                                                Gradle zeigt "80% EXECUTING > :bootRun"
```

### Check

Der Moment der Wahrheit. Der ganze Hof hält den Atem an.

Der `curl` gehört in ein zweites Terminal, das erste ist mit dem Server beschäftigt.

```bash
cd backend && ./gradlew bootRun
curl "localhost:8080/api/hello?name=Guillaume"    # {"message":"Hello, Guillaume!"}
```

«Hello, Guillaume!», ruft der Herold. Diesmal stimmt der Name. Chun nickt kaum merklich, doch vor der Beförderung steht das Verhör.

### Quiz 1

1. Was ist Dependency Injection, und was bedeutet Inversion of Control?
   - Dependency injection is an initialized object passed from outside
   - Inversion of Control is when the Components are not in charge of themselves. In Spring it means the Framework is in charge of initializing
2. Warum ist Constructor Injection der Field Injection (`@Autowired` auf einem Feld) vorzuziehen? Mindestens zwei Gründe.
   - The constructor is clearly passed on in the code and has the option to initialize itself. Also seeing the constructor means more control over the object.
   - Less boilerplate and Spring magic
3. Was macht `@SpringBootApplication`? Was passiert mit einer Klasse, die *ausserhalb* ihres Packages liegt?
   - It puts all Components into a Wrapper. Putting it outside would not allow me to access the other classes
4. Wie entscheidet die Auto-Configuration, was sie konfiguriert? Wie lässt sich das übersteuern?
   - What is configured in application.properties overwrites the spring boot defaults
5. `@Component` oder `@Bean`: Wann passt was?
   - Component is on Class level, Beans can be used on Method level where it keeps the return value as Instance
6. Welchen Scope hat eine Bean standardmässig, und welche gibt es sonst noch? Warum sollte ein Singleton-Service keine veränderlichen Felder haben?
   - Default scope is the entire spring context (so the whole application)
   - Singleton should not be mutable because that makes testing harder and can bring instability
7. Zwei Beans implementieren dasselbe Interface. Was passiert, wenn dieses Interface injiziert wird, und welche zwei Lösungen gibt es?
   - This wouldn't work because Spring is looking for an unique identifier
   - Fixable by using @Primary on the default or @Qualifier to give an unique name

---

**Vorschau:** Es ist Mitternacht, als jemand ans Palasttor schlägt. Draussen steht ein Mädchen im Regen, ohne Gepäck, ohne Erinnerung. Auf ihrem Ärmel ist ein einziges Zeichen gestickt: 茶. Kanzler Wu sieht es vom Turm aus und wird bleich. Weiter mit [Folge 2: Eine REST API](02-a-rest-api.md).
