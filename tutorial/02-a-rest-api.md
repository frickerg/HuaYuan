## Kapitel 2: Eine REST API

**Was bisher geschah:** Spring erzeugt die Objekte, verbindet sie und startet einen Webserver, der höflich grüsst.

**In dieser Folge:** Aus dem Gruss wird eine echte API. Wörter lassen sich auflisten, suchen, anlegen und löschen. Und 茶 hat seinen ersten Auftritt.

### Kernkonzept: Die Reise eines Requests

Spring MVC hat einen einzigen Haupteingang, das **`DispatcherServlet`**. Jeder HTTP-Request muss hier durch, so wie in Express alles durch den Router der App läuft:

```
Request  ──► Tomcat ──► Filter ──► DispatcherServlet ──► methode(args)
                                                              │ gibt ein Java-Objekt zurück
Response ◄── Tomcat ◄── Filter ◄── Jackson: Objekt → JSON ◄───┘

Filter              Security, Logging: wie Express-Middleware
DispatcherServlet   findet die Methode zu URL und HTTP-Verb und macht aus Pfad,
                    Query-String und JSON-Body Java-Argumente
```

JSON muss also nie von Hand geparst und keine Response selbst geschrieben werden. Eine Methode mit typisierten Parametern und typisiertem Rückgabewert genügt. Annotationen legen fest, woher welcher Wert kommt:

- **`@RestController`** markiert eine Klasse, deren Methoden Requests bearbeiten und deren Rückgabewerte als JSON im Response Body landen. Sie entspricht `@Controller` + `@ResponseBody`. Ein einfacher `@Controller` würde stattdessen den Namen eines HTML-Templates zurückgeben.
- **`@RequestMapping("/api/words")`** auf der Klasse ist das URL-Präfix für alle ihre Methoden.
- **`@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`** verbinden eine Methode mit HTTP-Verb und Pfad.
- **Woher die Argumente kommen:**
  - `@PathVariable Long id` ← `/api/words/{id}`, wie `req.params.id`
  - `@RequestParam String q` ← `?q=tea`, wie `req.query.q`
  - `@RequestBody CreateWordRequest r` ← der JSON-Body, fertig in den Record geparst, wie `req.body`
- **Was zurückgeht:** Gibt die Methode ein Objekt zurück, wird daraus ein `200`. Sollen Statuscode und Header selbst bestimmt werden (etwa `201 Created` mit `Location`-Header), dient dazu eine **`ResponseEntity`**. Für einen festen Status genügt `@ResponseStatus` auf der Methode.

Hier alle drei Quellen in einem einzigen Request (ein erfundenes Beispiel, ein `PUT` gibt es in dieser App nicht):

```
PUT /api/words/7?dryRun=true    body: {"hanzi": "...", "pinyin": "...", "meaning": "..."}
               │ │                     │
               │ │                     └─► @RequestBody CreateWordRequest r   (req.body)
               │ └───────────────────────► @RequestParam boolean dryRun       (req.query.dryRun)
               └─────────────────────────► @PathVariable Long id              (req.params.id)
```

### Kernkonzept: Schichten und DTOs

Der Code besteht aus drei Schichten, und jede hat genau eine Aufgabe:

| Schicht | Aufgabe | Kennt |
|---------|-----|-------|
| **Controller** | HTTP: URLs, Statuscodes, JSON | den Service |
| **Service** | Geschäftsregeln («keine doppelten Wörter») | das Repository |
| **Repository** | Daten lesen und schreiben | die Datenbank |

Jede Schicht ruft nur die direkt unter ihr auf. Das klingt nach Bürokratie, zahlt sich aber in Kapitel 4 aus: Dort weicht der Arbeitsspeicher einer echten Datenbank, und der Controller merkt nichts davon:

```
            Kapitel 2                                   Kapitel 4
Client ─JSON─► WordController                Client ─JSON─► WordController   unverändert
                  │                                            │
                  ▼                                            ▼
               WordService                                  WordService      neues Innenleben,
                  │                                            │             gleiche Methoden
                  ▼                                            ▼
               Map im Arbeitsspeicher                       WordRepository ──► Datenbank
```

Ein **DTO** (Data Transfer Object) beschreibt nur, was zwischen Client und Server ausgetauscht wird. Hier gibt es zwei: `CreateWordRequest` (das schickt der Client) und `WordResponse` (das erhält er zurück). Interne Objekte verlassen die App nie direkt. So kann sich das Datenbankmodell ändern, ohne dass Clients davon betroffen sind, und niemand kann Felder mitschicken, die nicht vorgesehen sind, etwa eine `id`. Records eignen sich dafür hervorragend.

```
        draussen (JSON)            │  in der App
                                  │
{"hanzi":"...", ...}  ──────────► CreateWordRequest ──► Word (internes Modell, ab Kapitel 4)
{"id":7, "hanzi":...} ◄────────── WordResponse      ◄── Word
                                  │
              Nur DTOs überqueren diese Linie: Sie sind der Vertrag der API.
```

**Statuscodes, die im Interview sitzen müssen:**

- `200` OK
- `201` Created, mit einem `Location`-Header
- `204` No Content
- `400` Bad Request: Die Anfrage ist fehlerhaft
- `401` Unauthorized: Es ist nicht bekannt, wer anfragt. `403` Forbidden: Das ist bekannt, aber die Berechtigung fehlt
- `404` Not Found
- `409` Conflict: Die Anfrage widerspricht dem, was bereits vorhanden ist
- `500` Internal Server Error: Der Fehler liegt beim Server

### Schritte

Neben `hello` kommt ein neues Package `word` hinzu.

1. `word/WordResponse.java` anlegen. So sieht die Antwort der API aus:

   ```java
   package io.mugen.huayuan.word;

   public record WordResponse(Long id, String hanzi, String pinyin, String meaning) {
   }
   ```

2. `word/CreateWordRequest.java` anlegen. Das nimmt sie entgegen:

   ```java
   package io.mugen.huayuan.word;

   public record CreateWordRequest(String hanzi, String pinyin, String meaning) {
   }
   ```

3. `word/WordNotFoundException.java` anlegen:

   ```java
   package io.mugen.huayuan.word;

   public class WordNotFoundException extends RuntimeException {

   	public WordNotFoundException(Long id) {
   		super("Word " + id + " not found");
   	}
   }
   ```

4. `word/WordService.java` anlegen. Die Wörter liegen vorerst nur im Arbeitsspeicher, in Kapitel 4 kommt die Datenbank.

   ```java
   package io.mugen.huayuan.word;

   import java.util.Comparator;
   import java.util.List;
   import java.util.Map;
   import java.util.concurrent.ConcurrentHashMap;
   import java.util.concurrent.atomic.AtomicLong;

   import org.springframework.stereotype.Service;

   @Service
   public class WordService {

   	// Singleton, das sich alle Requests teilen: Die Collections müssen thread-safe sein.
   	private final Map<Long, WordResponse> words = new ConcurrentHashMap<>();
   	private final AtomicLong nextId = new AtomicLong(1);

   	public WordService() {
   		create(new CreateWordRequest("你好", "nǐ hǎo", "hello"));
   		create(new CreateWordRequest("茶", "chá", "tea"));
   	}

   	public List<WordResponse> findAll(String query) {
   		return words.values().stream()
   				.filter(w -> query == null || query.isBlank() || w.meaning().contains(query))
   				.sorted(Comparator.comparing(WordResponse::id))
   				.toList();
   	}

   	public WordResponse findById(Long id) {
   		WordResponse word = words.get(id);
   		if (word == null) {
   			throw new WordNotFoundException(id);
   		}
   		return word;
   	}

   	public WordResponse create(CreateWordRequest request) {
   		long id = nextId.getAndIncrement();
   		WordResponse word = new WordResponse(id, request.hanzi(), request.pinyin(), request.meaning());
   		words.put(id, word);
   		return word;
   	}

   	public void delete(Long id) {
   		if (words.remove(id) == null) {
   			throw new WordNotFoundException(id);
   		}
   	}
   }
   ```

   Hier taucht die Falle aus Kapitel 1 wieder auf: Dieser Singleton hat veränderlichen Zustand in seinen Feldern. In diesem Fall ist das gewollt, denn die Wörter gehören allen und keinem einzelnen Request. Genau deshalb braucht es `ConcurrentHashMap` und `AtomicLong`.

5. `word/WordController.java` anlegen:

   ```java
   package io.mugen.huayuan.word;

   import java.net.URI;
   import java.util.List;

   import org.springframework.http.HttpStatus;
   import org.springframework.http.ResponseEntity;
   import org.springframework.web.bind.annotation.DeleteMapping;
   import org.springframework.web.bind.annotation.GetMapping;
   import org.springframework.web.bind.annotation.PathVariable;
   import org.springframework.web.bind.annotation.PostMapping;
   import org.springframework.web.bind.annotation.RequestBody;
   import org.springframework.web.bind.annotation.RequestMapping;
   import org.springframework.web.bind.annotation.RequestParam;
   import org.springframework.web.bind.annotation.ResponseStatus;
   import org.springframework.web.bind.annotation.RestController;

   @RestController
   @RequestMapping("/api/words")
   public class WordController {

   	private final WordService wordService;

   	public WordController(WordService wordService) {
   		this.wordService = wordService;
   	}

   	@GetMapping
   	public List<WordResponse> list(@RequestParam(required = false) String q) {
   		return wordService.findAll(q);
   	}

   	@GetMapping("/{id}")
   	public WordResponse get(@PathVariable Long id) {
   		return wordService.findById(id);
   	}

   	@PostMapping
   	public ResponseEntity<WordResponse> create(@RequestBody CreateWordRequest request) {
   		WordResponse created = wordService.create(request);
   		return ResponseEntity.created(URI.create("/api/words/" + created.id())).body(created);
   	}

   	@DeleteMapping("/{id}")
   	@ResponseStatus(HttpStatus.NO_CONTENT)
   	public void delete(@PathVariable Long id) {
   		wordService.delete(id);
   	}
   }
   ```

### Check

Nach einem Neustart des Backends:

```bash
curl localhost:8080/api/words
curl "localhost:8080/api/words?q=tea"
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"水","pinyin":"shuǐ","meaning":"water"}'          # 201 + Location-Header
curl -i -X DELETE localhost:8080/api/words/3                         # 204
curl -i localhost:8080/api/words/99                                  # 500, repariert in Kapitel 3
```

### Quiz 2

1. `@Controller` und `@RestController`: Was ist der Unterschied?
2. `@PathVariable`, `@RequestParam`, `@RequestBody`: Wann passt was?
3. `PUT`, `PATCH`, `POST`: Welche davon sind idempotent, und was heisst idempotent überhaupt?
4. Was sollte ein erfolgreicher `POST` zurückgeben, der eine Ressource anlegt? Und ein erfolgreicher `DELETE`?
5. Warum gibt ein Controller DTOs zurück und keine Entities? Zwei Gründe.
6. Warum nutzt `WordService` eine `ConcurrentHashMap` und einen `AtomicLong` statt einer `HashMap` und eines `long`-Zählers?
7. Wie liesse sich `GET /api/words` um Paging erweitern? Welcher Statuscode bedeutet «nicht eingeloggt», welcher «eingeloggt, aber nicht berechtigt»?

---

**Nächste Folge:** Der letzte `curl` hat eine Schwachstelle aufgedeckt. Das Wort 99 gibt es nicht, und der Server tut, als wäre er abgestürzt. In [Kapitel 3](03-validation-and-error-handling.md) lernt er Manieren.
