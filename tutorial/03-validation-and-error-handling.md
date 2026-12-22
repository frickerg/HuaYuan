## Kapitel 3: Validierung und Fehlerbehandlung

**Was bisher geschah:** Die API verwaltet Wörter. Wer aber nach einem Wort fragt, das es nicht gibt, erhält einen `500`. Der Service hat eine `WordNotFoundException` geworfen, niemand hat sie gefangen, und Spring hielt das für einen Absturz.

**In dieser Folge:** Ein Türsteher und ein Auffangnetz. Der eine lässt ungültige Daten gar nicht erst herein, das andere macht aus jedem Fehler eine anständige Antwort.

### Kernkonzept: Der Türsteher, deklarative Validierung

Mit **Bean Validation** (der API `jakarta.validation`) stehen die Regeln direkt bei den Daten, wie ein zod-Schema aus Annotationen:

```java
public record CreateWordRequest(@NotBlank @Size(max = 20) String hanzi, ...) {}
```

Für sich allein bewirken diese Annotationen nichts. Sie sind die Hausordnung, nicht der Türsteher. Der tritt seinen Dienst erst an, wenn **`@Valid`** vor dem `@RequestBody`-Parameter steht. Dann prüft Spring das Objekt, *bevor* die Methode aufgerufen wird. Ist eine Regel verletzt, wirft Spring eine `MethodArgumentNotValidException`, und daraus wird ein `400 Bad Request`. Der Controller darf sich also darauf verlassen, dass die Eingabe gültig ist.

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

### Kernkonzept: Das Auffangnetz, zentrale Fehlerbehandlung

Statt eines try/catch in jeder Controller-Methode gibt es eine zentrale Stelle für Exceptions, vergleichbar mit einer Error-Middleware in Express (`app.use((err, req, res, next) => ...)`):

- Eine Klasse mit **`@RestControllerAdvice`** gilt für alle Controller.
- Jede Methode darin mit **`@ExceptionHandler(SomeException.class)`** fängt diesen Exception-Typ, egal aus welchem Controller, und liefert die passende Response.

Der Service wirft also einfach eine `WordNotFoundException`, wenn ein Wort fehlt. Von HTTP weiss er nichts. Dass daraus ein `404` wird, entscheidet die Advice-Klasse.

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

3. Der Türsteher tritt seinen Dienst an. In `WordController.create` kommt `@Valid` dazu (aus `jakarta.validation.Valid`):

   ```java
   public ResponseEntity<WordResponse> create(@Valid @RequestBody CreateWordRequest request) {
   ```

4. `word/DuplicateWordException.java` anlegen:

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

5. Das Auffangnetz spannen: `common/ApiExceptionHandler.java`, in einem neuen Package `common`:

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

```bash
curl -i localhost:8080/api/words/99                                   # 404 application/problem+json
curl -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"","pinyin":"x","meaning":"y"}'                      # 400 mit "errors": {"hanzi": ...}
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"茶","pinyin":"chá","meaning":"tea"}'                # 409
```

Der letzte Aufruf ist der schönste: 茶 gibt es schon, und die API weist nun darauf hin, statt es stillschweigend doppelt zu speichern.

### Quiz 3

1. Was passiert Schritt für Schritt, wenn ein Request mit ungültigem Body auf einen Parameter mit `@Valid @RequestBody` trifft?
2. `@ControllerAdvice` und `@RestControllerAdvice`: Was ist der Unterschied? Wie lässt sich eine Advice-Klasse auf bestimmte Controller beschränken?
3. Was ist `ProblemDetail`, und warum lohnt sich ein Standardformat für Fehler?
4. Warum Exceptions plus Advice, statt in jeder Controller-Methode `ResponseEntity.notFound()` zurückzugeben?
5. Wohin gehört Validierung: ins DTO, in den Service oder in die Datenbank? Reicht es, doppelte `hanzi` im Service zu prüfen, oder können zwei gleichzeitige Requests trotzdem durchrutschen?
6. Welche Informationen dürfen niemals in einer Fehlermeldung an den Client landen?

---

**Nächste Folge:** Ein Wort anlegen, den Server neu starten, das Wort suchen: Es ist weg. Die API ist vergesslich, und in [Kapitel 4](04-persistence-with-jpa-and-flyway.md) erhält sie deshalb eine Datenbank.
