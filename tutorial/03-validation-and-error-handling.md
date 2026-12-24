## Kapitel 3: Validierung und Fehlerbehandlung

*Folge 3: Die falsche Cha*

**Was bisher geschah:** Cha hat einen Platz im Register, Shui wurde verbannt. Dann fragte jemand nach der Nummer 99. Der Service warf eine `WordNotFoundException`, niemand fing sie, und Spring hielt das für einen Absturz: `500`.

Zwei Frauen stehen im Thronsaal. Das gleiche Gesicht, der gleiche Ärmel, das gleiche Zeichen.

«Ich bin Cha», sagt die eine.

«Ich bin Cha», sagt die andere und lächelt zu Kanzler Wu hinüber.

**In dieser Folge:** Der Palast erhält eine Wache, die ungültige Papiere abweist, und eine Richterin, die jeden Fehler in ein ordentliches Urteil verwandelt. Am Ende steht fest, welche Cha gehen muss.

### Kernkonzept: Die Torwache, deklarative Validierung

Mit **Bean Validation** (der API `jakarta.validation`) stehen die Regeln direkt bei den Daten, wie ein zod-Schema aus Annotationen:

```java
public record CreateWordRequest(@NotBlank @Size(max = 20) String hanzi, ...) {}
```

An der Mauer hängen nun Vorschriften. Für sich allein bewirken sie nichts, denn eine Vorschrift hält niemanden auf. Die Wache tritt ihren Dienst erst an, wenn **`@Valid`** vor dem `@RequestBody`-Parameter steht. Dann prüft Spring das Objekt, *bevor* die Methode aufgerufen wird. Ist eine Regel verletzt, wirft Spring eine `MethodArgumentNotValidException`, und daraus wird ein `400 Bad Request`. Der Controller darf sich also darauf verlassen, dass die Eingabe gültig ist.

```
POST /api/words   {"hanzi": ""}
        │
        ▼
DispatcherServlet: JSON → CreateWordRequest, dann prüft @Valid die Regeln
        │
        ├── Regel verletzt ──► MethodArgumentNotValidException ──► 400 Bad Request
        │                      (die Methode wird nie aufgerufen)
        ▼ alle Regeln erfüllt
WordController.create(request)   darf sich auf gültige Daten verlassen
```

Die üblichen Regeln: `@NotNull`, `@NotBlank` (nicht null und nicht nur Leerzeichen), `@Size(min, max)`, `@Min`/`@Max`, `@Email`, `@Pattern(regexp = ...)`.

### Kernkonzept: Die Richterin, zentrale Fehlerbehandlung

«Schuld ist immer der, bei dem es passiert», sagt Wu und zeigt auf den zitternden Controller. Chun schüttelt den Kopf. «Nein. Von heute an gibt es ein Gericht.»

Statt eines try/catch in jeder Controller-Methode urteilt eine einzige Stelle über alle Exceptions, vergleichbar mit einer Error-Middleware in Express (`app.use((err, req, res, next) => ...)`):

- Eine Klasse mit **`@RestControllerAdvice`** gilt für alle Controller.
- Jede Methode darin mit **`@ExceptionHandler(SomeException.class)`** fängt diesen Exception-Typ, egal aus welchem Controller, und liefert die passende Response.

Der Service wirft also einfach eine `WordNotFoundException`, wenn ein Wort fehlt. Von HTTP weiss er nichts. Er meldet die Tat, das Urteil `404` fällt die Advice-Klasse.

```
WordService.findById(99)   throw new WordNotFoundException(99)    weiss nichts von HTTP
      │ die Exception steigt nach oben
      ▼
WordController             fängt sie nicht
      │
      ▼
ApiExceptionHandler        @ExceptionHandler(WordNotFoundException.class)
(@RestControllerAdvice)    macht daraus ein ProblemDetail mit Status 404
      │
      ▼
Client bekommt  404  {"title":"Not Found","status":404,"detail":"Word 99 not found"}
```

Der Response Body ist ein **`ProblemDetail`** (RFC 9457). Das ist das Standardformat für JSON-Fehler, in Spring eingebaut, mit dem Content-Type `application/problem+json`:

  ```json
  {"type":"about:blank","title":"Not Found","status":404,"detail":"Word 99 not found"}
  ```

**`ResponseEntityExceptionHandler`** ist eine Basisklasse, die alle eingebauten Exceptions von Spring MVC (fehlerhaftes JSON, falsche HTTP-Methode, Validierungsfehler und so weiter) bereits in ein `ProblemDetail` umwandelt. Die eigene Klasse erbt davon und überschreibt nur, was anders sein soll.

### Schritte

Bis zum Sonnenuntergang muss das Gericht stehen.

1. In `backend/build.gradle` den Starter ergänzen und Gradle in der IDE neu laden:

   ```groovy
   implementation 'org.springframework.boot:spring-boot-starter-validation'
   ```

2. `CreateWordRequest` erhält seine Regeln:

   ```java
   package io.mugen.huayuan.word;

   import jakarta.validation.constraints.NotBlank;
   import jakarta.validation.constraints.Size;

   public record CreateWordRequest(
   		@NotBlank @Size(max = 20) String hanzi,
   		@NotBlank @Size(max = 60) String pinyin,
   		@NotBlank @Size(max = 255) String meaning) {
   }
   ```

3. Die Wache tritt ihren Dienst an. In `WordController.create` kommt `@Valid` dazu (aus `jakarta.validation.Valid`):

   ```java
   public ResponseEntity<WordResponse> create(@Valid @RequestBody CreateWordRequest request) {
   ```

4. `word/DuplicateWordException.java` anlegen. Es ist die Anklage gegen jede Doppelgängerin:

   ```java
   package io.mugen.huayuan.word;

   public class DuplicateWordException extends RuntimeException {

   	public DuplicateWordException(String hanzi) {
   		super("Word " + hanzi + " already exists");
   	}
   }
   ```

   Geworfen wird sie am Anfang von `WordService.create`:

   ```java
   boolean exists = words.values().stream().anyMatch(w -> w.hanzi().equals(request.hanzi()));
   if (exists) {
   	throw new DuplicateWordException(request.hanzi());
   }
   ```

5. Die Richterin nimmt Platz: `common/ApiExceptionHandler.java`, in einem neuen Package `common`:

   ```java
   package io.mugen.huayuan.common;

   import java.util.Map;
   import java.util.stream.Collectors;

   import io.mugen.huayuan.word.DuplicateWordException;
   import io.mugen.huayuan.word.WordNotFoundException;

   import org.springframework.http.HttpHeaders;
   import org.springframework.http.HttpStatus;
   import org.springframework.http.HttpStatusCode;
   import org.springframework.http.ProblemDetail;
   import org.springframework.http.ResponseEntity;
   import org.springframework.validation.FieldError;
   import org.springframework.web.bind.MethodArgumentNotValidException;
   import org.springframework.web.bind.annotation.ExceptionHandler;
   import org.springframework.web.bind.annotation.RestControllerAdvice;
   import org.springframework.web.context.request.WebRequest;
   import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

   @RestControllerAdvice
   public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

   	@ExceptionHandler(WordNotFoundException.class)
   	ProblemDetail handleNotFound(WordNotFoundException ex) {
   		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
   	}

   	@ExceptionHandler(DuplicateWordException.class)
   	ProblemDetail handleDuplicate(DuplicateWordException ex) {
   		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
   	}

   	// Ergänzt die 400-Response um die fehlerhaften Felder: {"errors": {"hanzi": "must not be blank"}}
   	@Override
   	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
   			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
   		Map<String, String> errors = ex.getBindingResult().getFieldErrors().stream()
   				.collect(Collectors.toMap(FieldError::getField,
   						error -> String.valueOf(error.getDefaultMessage()),
   						(first, second) -> first));
   		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
   		problem.setProperty("errors", errors);
   		return ResponseEntity.badRequest().body(problem);
   	}
   }
   ```

### Check

Drei Fälle werden aufgerufen: eine Bewohnerin, die es nicht gibt, ein Gast ohne Namen und die zweite Cha.

```bash
curl -i localhost:8080/api/words/99                                   # 404 application/problem+json
curl -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"","pinyin":"x","meaning":"y"}'                      # 400 mit "errors": {"hanzi": ...}
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"茶","pinyin":"chá","meaning":"tea"}'                # 409
```

Beim dritten Urteil geht ein Raunen durch den Saal. `409 Conflict`. «Word 茶 already exists.» Die falsche Cha wird bleich, ihre Maske fällt, und darunter kommt nichts zum Vorschein. Kanzler Wu verlässt den Saal, ohne sich umzudrehen.

### Quiz 3

1. Was passiert Schritt für Schritt, wenn ein Request mit ungültigem Body auf einen Parameter mit `@Valid @RequestBody` trifft?
- Der Body wird gegen die Regeln im Record geprüft
- Wenn der Body ungültig ist schmeisst Spring eine entsprechende Exception
- Diese Exception wird dann vom ApiExceptionHandler abgefangen
2. `@ControllerAdvice` und `@RestControllerAdvice`: Was ist der Unterschied? Wie lässt sich eine Advice-Klasse auf bestimmte Controller beschränken?
- Der RestControllerAdvice ist eine Kombi aus @ControllerAdvice + @ResponseBody
- Beschränken kann man über @RestControllerAdvice(assignableTypes = Klasse.class) oder @RestControllerAdvice(basePackages = "com.xyz.word")
3. Was ist `ProblemDetail`, und warum lohnt sich ein Standardformat für Fehler?
- ProblemDetail ist ein definiertes Format für eine Fehlermeldung.
- Ein Standardformat über den ExceptionHandler lohnt sich, da es vom Frontend einheitlich behandelt werden kann
4. Warum Exceptions plus Advice, statt in jeder Controller-Methode `ResponseEntity.notFound()` zurückzugeben?
- Die Übersetzung von allen Fehlern zu entsprechenden Statuscodes stehen an gleicher Stelle.
- Der Service meldet «Wort fehlt» und kümmert sich nicht um die HTTP-Fehler aus dem ExceptionHandler
5. Wohin gehört Validierung: ins DTO, in den Service oder in die Datenbank? Reicht es, doppelte `hanzi` im Service zu prüfen, oder können zwei gleichzeitige Requests trotzdem durchrutschen?
- Validierung kommt an allen drei Orten statt.
  - DTO: die Form (z.B. leer, zu lang)
  - Service: die Businesslogik (z.B. Duplikate)
  - Datenbank: die letzte Garantie, auch bei gleichzeitigen Requests
- Die Prüfung im Service reicht nicht. Ein Unique-Constraint stellt sicher, dass die Datenbank den zweiten Eintrag ablehnt.
6. Welche Informationen dürfen niemals in einer Fehlermeldung an den Client landen?
- Benutzerdaten, welche einen Angreifer dazu ermöglichen würden, Daten abzugreifen
- Server-Spezifische Daten wie Stack-Trances SQL-Abfragen, Code-Details, Tokens etc.

---

**Vorschau:** Am nächsten Morgen startet der Palast neu, und niemand erkennt die neuen Bewohner wieder. Alle, die gestern eingetragen wurden, sind vergessen. «Ein Fluch», flüstern die Diener. «Nein», sagt Lin Yu. «Arbeitsspeicher.» Weiter mit [Folge 4: Persistenz mit JPA und Flyway](04-persistence-with-jpa-and-flyway.md).
