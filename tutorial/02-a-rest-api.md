## Chapter 2: A REST API

### Core concept: how a request reaches your method

Spring MVC has one central entry point, the **`DispatcherServlet`**. Every HTTP request goes through it, the way every request in Express goes through the app's router:

```
request  ──► Tomcat ──► filters ──► DispatcherServlet ──► your method(args)
                                                              │ returns a Java object
response ◄── Tomcat ◄── filters ◄── Jackson: object → JSON ◄──┘

filters             security, logging: like Express middleware
DispatcherServlet   finds the method for the URL and HTTP verb, then turns
                    the path, query string and JSON body into Java arguments
```

So you never parse JSON or write responses by hand. You write a method with typed parameters and a typed return value, and annotations describe where each value comes from:

- **`@RestController`** marks a class whose methods handle requests and whose return values become the response body (as JSON). It's `@Controller` + `@ResponseBody`; a plain `@Controller` would instead return the name of an HTML template.
- **`@RequestMapping("/api/words")`** on the class sets a URL prefix for all its methods.
- **`@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`** map a method to an HTTP method and path.
- **Where arguments come from:**
  - `@PathVariable Long id` ← `/api/words/{id}`, like `req.params.id`.
  - `@RequestParam String q` ← `?q=tea`, like `req.query.q`.
  - `@RequestBody CreateWordRequest r` ← the JSON body, parsed into the record, like `req.body`.
- **The return value:** return an object for a `200`. Return a **`ResponseEntity`** when you need to control the status code and headers (for example `201 Created` with a `Location` header). `@ResponseStatus` on the method sets a fixed status.

```
PUT /api/words/7?dryRun=true    body: {"hanzi": "...", "pinyin": "...", "meaning": "..."}
               │ │                     │
               │ │                     └─► @RequestBody CreateWordRequest r   (req.body)
               │ └───────────────────────► @RequestParam boolean dryRun       (req.query.dryRun)
               └─────────────────────────► @PathVariable Long id              (req.params.id)
```

### Core concept: layers and DTOs

The code is split into three layers, each with one job:

| Layer | Job | Knows about |
|-------|-----|-------------|
| **Controller** | HTTP: URLs, status codes, JSON | the service |
| **Service** | business rules ("no duplicate words") | the repository |
| **Repository** | reading and writing data | the database |

Each layer only calls the one below it. That's why, in chapter 4, the in-memory storage can be swapped for a real database without touching the controller.

```
            chapter 2                                   chapter 4
client ─JSON─► WordController                client ─JSON─► WordController   unchanged
                  │                                            │
                  ▼                                            ▼
               WordService                                  WordService      unchanged
                  │                                            │
                  ▼                                            ▼
               in-memory Map                                WordRepository ──► database
```

A **DTO** (data transfer object) is a class that only describes what goes over the wire: here `CreateWordRequest` (what clients send) and `WordResponse` (what they get back). The API never exposes internal objects directly, so the database model can change without breaking clients, and clients can't send fields they shouldn't, such as an `id`. Records are a perfect fit for DTOs.

```
        outside (JSON)            │  inside the app
                                  │
{"hanzi":"...", ...}  ──────────► CreateWordRequest ──► Word (internal model)
{"id":7, "hanzi":...} ◄────────── WordResponse      ◄── Word
                                  │
              only DTOs cross this line: it's the API's contract
```

**REST status codes to know:**

- `200` OK
- `201` Created, with a `Location` header
- `204` No Content
- `400` Bad Request
- `401` Unauthorized vs `403` Forbidden
- `404` Not Found
- `409` Conflict
- `500` Internal Server Error

### Steps

Create a `word` package next to `hello`.

1. `word/WordResponse.java`: what the API returns.

   ```java
   package io.mugen.huayuan.word;

   public record WordResponse(Long id, String hanzi, String pinyin, String meaning) {
   }
   ```

2. `word/CreateWordRequest.java`: what the API accepts.

   ```java
   package io.mugen.huayuan.word;

   public record CreateWordRequest(String hanzi, String pinyin, String meaning) {
   }
   ```

3. `word/WordNotFoundException.java`:

   ```java
   package io.mugen.huayuan.word;

   public class WordNotFoundException extends RuntimeException {

   	public WordNotFoundException(Long id) {
   		super("Word " + id + " not found");
   	}
   }
   ```

4. `word/WordService.java`: an in-memory version for now; chapter 4 replaces it with a database.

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

   	// Singleton bean shared by all requests, so the collections must be thread-safe.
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

5. `word/WordController.java`:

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

```bash
curl localhost:8080/api/words
curl "localhost:8080/api/words?q=tea"
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"水","pinyin":"shuǐ","meaning":"water"}'          # 201 + Location header
curl -i -X DELETE localhost:8080/api/words/3                         # 204
curl -i localhost:8080/api/words/99                                  # 500, fixed in chapter 3
```

### Quiz 2

1. `@Controller` vs `@RestController`?
2. `@PathVariable` vs `@RequestParam` vs `@RequestBody`: when do you use each?
3. `PUT` vs `PATCH` vs `POST`. Which are idempotent, and what does idempotent mean?
4. What should a successful `POST` that creates a resource return? And a successful `DELETE`?
5. Why return DTOs instead of entities from a controller? Give two reasons.
6. Why does `WordService` use `ConcurrentHashMap` and `AtomicLong` instead of `HashMap` and a `long` counter?
7. How would you add paging to `GET /api/words`? Which status code means "you are not logged in", and which means "you are logged in but not allowed"?

---

