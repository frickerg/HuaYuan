## Kapitel 2: Eine REST API

*Folge 2: Das Mädchen am Tor*

**Was bisher geschah:** Lin Yu, Handwerkerin aus dem Lande React, ist im Frühlingspalast erwacht. Oberhofmeisterin Chun ernennt alle Diener selbst, und ein Server grüsst höflich jeden Gast. Dann klopfte es am Tor.

«Name?», fragt der Torhüter.

«Cha.»

«Anliegen?»

Das Mädchen schweigt. Der Regen tropft von ihren Ärmeln. «Ich möchte gefunden werden», sagt sie schliesslich.

**In dieser Folge:** Aus dem Gruss wird eine echte API. Wörter lassen sich auflisten, suchen, anlegen und löschen. 茶 (chá, Tee) erhält einen Platz im Register. Und ein junger Mann namens 水 (shuǐ, Wasser) bleibt nur für einen Augenblick.

### Kernkonzept: Das Tor, durch das jeder muss

Der Palast hat unzählige Säle, aber nur ein Tor: das **`DispatcherServlet`**. Jeder HTTP-Request an Spring MVC muss hier durch, so wie in Express alles durch den Router der App läuft:

```
Request  ──► Tomcat ──► Filter ──► DispatcherServlet ──► methode(args)
                                                              │ gibt ein Java-Objekt zurück
Response ◄── Tomcat ◄── Filter ◄── Jackson: Objekt → JSON ◄───┘

Filter              Security, Logging: wie Express-Middleware
DispatcherServlet   findet die Methode zu URL und HTTP-Verb und macht aus Pfad,
                    Query-String und JSON-Body Java-Argumente
```

Der Torhüter liest die Papiere, damit im Palast niemand mehr Papiere lesen muss. JSON wird nie von Hand geparst und keine Response selbst geschrieben. Eine Methode mit typisierten Parametern und typisiertem Rückgabewert genügt. Annotationen legen fest, woher welcher Wert kommt:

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

### Kernkonzept: Schichten und DTOs, die Rangordnung bei Hofe

Lin Yu will Cha auf kürzestem Weg zum Archiv bringen. Chun stellt sich ihr in den Weg. «Eine Zeremonienmeisterin betritt das Archiv nicht. Ein Archivar spricht nicht mit Gästen. Wer die Rangordnung bricht, bricht das Haus.»

Drei Ränge, und jeder hat genau eine Aufgabe:

| Schicht | Aufgabe | Kennt |
|---------|-----|-------|
| **Controller** | HTTP: URLs, Statuscodes, JSON | den Service |
| **Service** | Geschäftsregeln («keine doppelten Wörter») | das Repository |
| **Repository** | Daten lesen und schreiben | die Datenbank |

Jede Schicht ruft nur die direkt unter ihr auf. Das klingt nach höfischer Steifheit, rettet aber in Folge 4 den Palast: Dort weicht der Arbeitsspeicher einer echten Datenbank, und der Controller merkt nichts davon.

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

Was im Palast geschieht, bleibt im Palast. Ein **DTO** (Data Transfer Object) beschreibt nur, was das Tor passieren darf. Hier gibt es zwei: `CreateWordRequest` (das schickt der Client) und `WordResponse` (das erhält er zurück). Interne Objekte verlassen die App nie direkt. So kann sich das Datenbankmodell ändern, ohne dass Clients davon betroffen sind, und niemand kann Felder mitschicken, die nicht vorgesehen sind, etwa eine selbst gewählte `id`. Records eignen sich dafür hervorragend.

```
        draussen (JSON)            │  in der App
                                  │
{"hanzi":"...", ...}  ──────────► CreateWordRequest ──► Word (internes Modell, ab Kapitel 4)
{"id":7, "hanzi":...} ◄────────── WordResponse      ◄── Word
                                  │
              Nur DTOs überqueren diese Linie: Sie sind der Vertrag der API.
```

**Die Urteile des Torhüters.** Diese Statuscodes müssen im Interview sitzen:

- `200` OK
- `201` Created, mit einem `Location`-Header
- `204` No Content
- `400` Bad Request: Die Anfrage ist fehlerhaft
- `401` Unauthorized: Es ist nicht bekannt, wer anfragt. `403` Forbidden: Das ist bekannt, aber die Berechtigung fehlt
- `404` Not Found
- `409` Conflict: Die Anfrage widerspricht dem, was bereits vorhanden ist
- `500` Internal Server Error: Der Fehler liegt beim Server

### Schritte

Cha soll einen Platz im Haus bekommen. Dafür braucht es zuerst ein Haus.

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

4. `word/WordService.java` anlegen. Zwei Bewohnerinnen stehen von Anfang an im Register: 你好 erhält die Nummer 1, 茶 die **Nummer 2**. Diese Zahl wird noch wichtig. Aufbewahrt wird das Register vorerst nur im Arbeitsspeicher, in Folge 4 kommt die Datenbank.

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

   Hier taucht die Falle vom Neujahrsempfang wieder auf: Dieser Singleton hat veränderlichen Zustand in seinen Feldern. In diesem Fall ist das gewollt, denn die Wörter gehören allen und keinem einzelnen Request. Genau deshalb braucht es `ConcurrentHashMap` und `AtomicLong`.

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

Während Cha ihren Namen im Register betrachtet, tritt ein junger Mann durchs Tor. 水. Wasser. Ihre Blicke treffen sich, und für einen Moment steht die Zeit still.

Dann nimmt das Schicksal seinen Lauf, nach einem Neustart des Backends:

```bash
curl localhost:8080/api/words
curl "localhost:8080/api/words?q=tea"
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"水","pinyin":"shuǐ","meaning":"water"}'          # 201 + Location-Header
curl -i -X DELETE localhost:8080/api/words/3                         # 204
curl -i localhost:8080/api/words/99                                  # 500, repariert in Kapitel 3
```

`201`, willkommen. `204`, verbannt. Zwischen den beiden Befehlen liegt kaum ein Wimpernschlag. Cha steht noch am Tor, als es sich hinter Shui schliesst. «Tee ohne Wasser», murmelt Chun, «ist nur ein trockenes Blatt.»

### Quiz 2

1. `@Controller` und `@RestController`: Was ist der Unterschied?
- Ein Controller gibt lediglich einen Namen eines HTML-Templates aus, ein RestController ist eine Rest Route die API-Abfragen handled
- @RestController = @Contorller + @ResponseBody
2. `@PathVariable`, `@RequestParam`, `@RequestBody`: Wann passt was?
- Path variable ist direkt im API path (z.B. /api/word/:id)
- Request param ist in der URI als param dabei (z.B. /api/word?q=cha)
- Request body ist ein vollständiges Request-Object (z.B. ein ganzes DTO, welches mit POST erzeugt wird)
3. `PUT`, `PATCH`, `POST`: Welche davon sind idempotent, und was heisst idempotent überhaupt?
- Idempotent bedeutet, dass der Request das Gleiche Ergebnis erzeugt, auch wenn man es mehrmals ausführt
- PUT is idempotent, da es die gesamte Ressource ersetzt
- Bei PATCH und POST muss man das programmatisch lösen
4. Was sollte ein erfolgreicher `POST` zurückgeben, der eine Ressource anlegt? Und ein erfolgreicher `DELETE`?
- Ein 201 (CREATED) + Location Header der neuen Ressource. Meistens wird das DTO, welches erzeugt wurde auch noch mitgegeben
- Bei Delete ein 200 (OK) mit Body, 204 (NO CONTENT) ohne Body
5. Warum gibt ein Controller DTOs zurück und keine Entities? Zwei Gründe.
- Entities sind die Repräsentation einer Datenbank-Entity. Das muss unser Controller nicht wissen
- Ein DTO ist losgekoppelt von der Datenbank. Bei DB-Änderungen muss man das DTO also nirgends anpassen
- Kontrolle über die Felder: Logik wie ein Passwort Hash und automatisch generierte IDs werden vom Service an die Entity geschickt
- Das DTO hat diese Felder nicht. Darum sieht der Client den Hash nie und kann keine eigene id setzen.
6. Warum nutzt `WordService` eine `ConcurrentHashMap` und einen `AtomicLong` statt einer `HashMap` und eines `long`-Zählers?
- Da ein Increment und ein PUT aus mehreren Schritten bestehen, muss das Ganze Thread-Safe sein. Dies ist mit Atomic und Concurrent garantiert.
7. Wie liesse sich `GET /api/words` um Paging erweitern? Welcher Statuscode bedeutet «nicht eingeloggt», welcher «eingeloggt, aber nicht berechtigt»?
- Paging geht im Get-Request, man könnte ein Offset und eine page size in die Query mit einbauen
- nicht eingeloggt 401 Unauthorized
- nicht berechtigt 403 Forbidden

---

**Vorschau:** Am Morgen fragt jemand nach der Bewohnerin Nummer 99. Es gibt keine Nummer 99. Der Palast gibt das nicht zu, er bricht mit einem `500` zusammen. Und während alle zum Tor starren, geht eine zweite Frau hindurch. Auf ihrem Ärmel steht 茶. Weiter mit [Folge 3: Validierung und Fehlerbehandlung](03-validation-and-error-handling.md).
