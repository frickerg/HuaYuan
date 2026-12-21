# Spring Boot + Angular tutorial

A hands-on refresher of the core concepts of Spring Boot and modern Angular, for a developer with a TypeScript and React background. Each core concept is explained where you first meet it, in a **Core concept** section, with React or TypeScript comparisons where they help. Over 10 chapters you build a small vocabulary app: a REST API for Chinese words, and an Angular UI to list, search, view, add and delete them. Two shorter chapters then swap in a component library and add end-to-end tests. That app is the foundation for HuaYuan, a spaced-repetition app for Chinese (see [TODO.md](TODO.md)).

**How to use this guide**

1. Do one chapter at a time. Type the code yourself instead of copy-pasting; that's how it sticks.
2. Run the **Check** at the end of each chapter.
3. Answer the **Quiz** out loud or in writing, then go through your answers with Claude.
4. The quizzes are pitched at technical-interview level. If you can explain an answer in two sentences, you know it.

**Everyday commands**

```bash
cd backend  && ./gradlew bootRun    # API on http://localhost:8080
cd frontend && npm start            # UI on http://localhost:4200
cd backend  && ./gradlew test
cd frontend && npm test
```

**Plan**

| Part | Chapter | You learn |
|------|---------|-----------|
| Backend | 1. Spring Boot and dependency injection | starters, auto-configuration, beans, injection, configuration |
| | 2. A REST API | controllers, DTOs as records, HTTP verbs and status codes |
| | 3. Validation and errors | Bean Validation, `@RestControllerAdvice`, `ProblemDetail` |
| | 4. Persistence | JPA entities, Spring Data, Flyway, transactions |
| | 5. Testing | unit tests, `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest` |
| Frontend | 6. Components and signals | standalone components, signals, `@if`/`@for`, inputs and outputs |
| | 7. Services and HTTP | `inject()`, `HttpClient`, the dev proxy, interceptors, RxJS |
| | 8. Routing | lazy routes, route parameters as inputs, `httpResource` |
| | 9. Forms | typed reactive forms, validation, server errors, guards |
| | 10. Testing | Vitest, `TestBed`, `HttpTestingController` |
| | 11. Interview prep | a checklist and a game plan for a timed task |
| Going further | 12. DevExtreme | wrapper components, `CustomStore`, `ControlValueAccessor` |
| | 13. Playwright | e2e tests, locators, auto-waiting, mocking the API (you write the test) |

## The big picture

Two programs run side by side during development:

```
Browser ──► Angular dev server (:4200) ──/api/*──► Spring Boot app (:8080) ──► Database
            serves the UI, forwards /api            JSON REST API
```

- **Angular** is a single-page app, like a React app: the browser downloads JavaScript once, and that code draws every page and calls the API with `fetch`.
- **Spring Boot** is the server. Think of an Express or NestJS app written in Java: it receives HTTP requests, runs your code, talks to the database and answers with JSON.
- They only talk to each other through HTTP and JSON. Neither knows how the other is built.

**Mapping to what you know**

| You know | Here |
|----------|------|
| `package.json` + `npm` scripts | `build.gradle` + `./gradlew` (backend) |
| Express or NestJS routes | Spring `@RestController` |
| Prisma or TypeORM | Spring Data JPA + Hibernate |
| zod or class-validator | Bean Validation (`@NotBlank`, `@Size`) |
| Jest or Vitest, `jest.fn()` / `vi.fn()` | JUnit + AssertJ (assertions) + Mockito (mocks) |
| React components, `useState`, `useMemo` | Angular components, `signal`, `computed` |
| React Router | Angular Router |
| react-hook-form | Angular reactive forms |

These are analogies to get you started, not exact equivalents. The differences are explained where they matter.

---

# Part 1: Backend

## Chapter 1: Spring Boot and dependency injection

### Spring vs Spring Boot

**Spring** is a large framework for Java applications. Its heart is a *container* that creates your objects and connects them to each other (more on that below). Around it sit modules: Spring MVC for web requests, Spring Data for databases, Spring Security, and more.

Classic Spring needed a lot of setup: XML files, a `web.xml`, and a WAR file deployed into a separately installed Tomcat server. **Spring Boot** is a layer on top of Spring that removes that setup:

- **Sensible defaults:** if you add the web module, you get a working web server on port 8080 without writing any configuration.
- **An embedded server:** Tomcat runs *inside* your app. The app is a normal `main` method, and you run it like `node server.js`.
- **Starters:** one dependency brings a whole feature with compatible versions. `spring-boot-starter-webmvc` brings Spring MVC, Jackson (the JSON library) and Tomcat.

Modern Java features used in this tutorial:
- `javax.*` packages are now **`jakarta.*`** (`jakarta.persistence`, `jakarta.validation`).
- **Records** (`record Point(int x, int y) {}`) are immutable data classes with a constructor, accessors, `equals` and `hashCode` generated. They play the role of a TypeScript `type` for data.
- `var`, text blocks (`"""`), switch expressions and `stream().toList()` are all available.

### Core concept: Inversion of Control and dependency injection

Without a framework, a class creates what it needs:

```java
class HelloController {
	private final GreetingService service = new GreetingService("Hello"); // tightly coupled
}
```

`HelloController` now decides *which* `GreetingService` exists and how it's built. You can't swap it for a fake one in a test, and every class that needs the service builds its own copy.

With **dependency injection**, the class only *declares* what it needs, as constructor parameters, and someone else provides it:

```java
class HelloController {
	private final GreetingService service;

	HelloController(GreetingService service) { // "I need a GreetingService"
		this.service = service;
	}
}
```

That "someone else" is the **Spring container**, also called the `ApplicationContext`. At startup it:

1. **finds** your classes marked with `@Component`, `@Service`, `@RestController` and similar (this is called *component scanning*);
2. **creates** one instance of each. Those managed objects are called **beans**;
3. looks at each constructor and **passes in** the beans it asks for, creating them in the right order.

```
Without DI                               With DI
                                         ┌─ Spring container ───────────────┐
HelloController                          │                                  │
  └─ new GreetingService("Hello")        │  GreetingService (bean)          │
     built inside: can't be swapped,     │        │ passed to the           │
     every class builds its own copy     │        ▼ constructor             │
                                         │  HelloController (bean)          │
                                         └──────────────────────────────────┘
```

This is **Inversion of Control**: you don't call `new` and wire things together; the framework does, and your code receives ready-made objects. If you've used C# ASP.NET Core, it's the same idea as `builder.Services.AddScoped<...>()`, except Spring finds the classes through annotations instead of a registration list. In React terms, it's a little like Context: components get a value without creating it themselves.

Things to remember:
- **Stereotype annotations:** `@Component` is the generic one. `@Service`, `@Repository` and `@Controller`/`@RestController` do the same thing (and a bit more), and they also say what the class is for. The table below compares them.
- **Constructor injection** is the standard. When a class has exactly one constructor, Spring uses it automatically; `@Autowired` isn't needed. Fields can be `final`, and tests can call the constructor directly.
- **`@Bean`:** for classes you didn't write and can't annotate (a third-party client, for example), write a method in a `@Configuration` class that builds the object. Spring registers what it returns as a bean.
- **Scope:** by default each bean is a **singleton**: one instance shared by the whole app and by every request at the same time. Don't keep per-request data in a bean's fields, or two users will overwrite each other.

```
request from user A ──┐
request from user B ──┼──► the one GreetingService instance (shared, so no per-user fields)
request from user C ──┘
```

**The stereotype annotations compared.** All five make a class a bean that component scanning finds. They differ in what Spring adds on top:

| Annotation | Put it on | What it adds to `@Component` | In this app |
|---|---|---|---|
| `@Component` | any class Spring should manage that fits no other role: a helper, a mapper, a scheduled job | nothing: it's the base the others are built on | not used |
| `@Service` | business logic: the rules ("no duplicate words") | nothing in behaviour. It only documents the layer, for readers and for tools | `GreetingService`, `WordService` |
| `@Repository` | a class that talks to the database itself | **exception translation**: database errors (`SQLException`, Hibernate exceptions) are rethrown as Spring's `DataAccessException` types, so callers don't depend on the database library | none needed: Spring Data creates `WordRepository` from the interface (chapter 4) and adds the translation itself |
| `@Controller` | a web controller that returns **HTML pages** | Spring MVC registers its `@GetMapping`/`@PostMapping` methods as routes. A method's return value is the **name of a template** to render (`"words/list"`) | not used: this app has no server-rendered pages |
| `@RestController` | a web controller for a **JSON API** | `@Controller` + `@ResponseBody`: the return value is the **response body**, turned into JSON by Jackson | `HelloController`, `WordController` |

In code, each one is literally annotated with the one above it: open `@Service` in your IDE and you'll see `@Component` on it. That's why `@ComponentScan` finds all of them. Using `@Component` everywhere would still work, except for the `@Repository` and `@Controller` features, but the specific names tell the reader which layer a class belongs to.

### Core concept: auto-configuration

`HuaYuanApplication` has one annotation, `@SpringBootApplication`, which combines three:

- `@ComponentScan`: scan this package (`io.mugen.huayuan`) **and its sub-packages** for components. A class outside that package tree is never found.
- `@Configuration`: this class may declare `@Bean` methods.
- `@EnableAutoConfiguration`: turn on Spring Boot's defaults.

**Auto-configuration** is how Boot sets things up without your help. It's a large set of conditional configurations, each with a rule such as "if Tomcat is on the classpath and nobody has defined a web server yet, create one" or "if a database driver is on the classpath, create a connection pool". Adding a dependency to `build.gradle` is therefore what switches a feature on. If you define your own bean of the same type, Boot backs off and uses yours.

```
on the classpath (build.gradle)     auto-configuration rule              result
spring-boot-starter-webmvc     ──►  "Tomcat here, no server defined?" ──► Tomcat on :8080
a database driver (H2)         ──►  "driver here, no pool defined?"   ──► a connection pool
your own @Bean of that type    ──►  "a bean already exists"           ──► Boot backs off
```

**Configuration values** live in `src/main/resources/application.properties`. Spring reads them at startup, and `@Value("${some.key}")` injects one into a bean. Any value can be overridden by an environment variable (`HUAYUAN_GREETING=Hi`) or a command-line argument, much like `process.env`.

### Steps

1. Open `backend/src/main/java/io/mugen/huayuan/HuaYuanApplication.java` and read it. It's the whole app.
2. Add a property to `backend/src/main/resources/application.properties`:

   ```properties
   spring.application.name=huayuan
   huayuan.greeting=Hello
   ```

3. Create `hello/GreetingService.java` (next to `HuaYuanApplication.java`, in a new `hello` package):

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

4. Create `hello/HelloController.java`:

   ```java
   package io.mugen.huayuan.hello;

   import org.springframework.web.bind.annotation.GetMapping;
   import org.springframework.web.bind.annotation.RequestParam;
   import org.springframework.web.bind.annotation.RestController;

   @RestController
   public class HelloController {

   	private final GreetingService greetingService;

   	public HelloController(GreetingService greetingService) { // injected by Spring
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

   The record is turned into JSON automatically by Jackson.

### What happens when you run it

1. `./gradlew bootRun` compiles the code and calls `main`, which calls `SpringApplication.run(...)`.
2. Spring scans `io.mugen.huayuan` and finds `GreetingService` (`@Service`) and `HelloController` (`@RestController`).
3. It creates `GreetingService` first, reading `huayuan.greeting` from the properties. Then it creates `HelloController` and passes the service into its constructor.
4. Auto-configuration sees Spring MVC and Tomcat on the classpath, so it starts Tomcat on port 8080 and registers your controller's routes.
5. A request to `/api/hello?name=Guillaume` reaches `hello(...)`. Spring fills `name` from the query string and converts the returned `Greeting` record to JSON.

**About Gradle:** `build.gradle` is the backend's `package.json`. It lists the dependencies and the build plugins. `./gradlew` is a small script committed with the project that downloads the right Gradle version and runs it, the way `npx` runs a pinned tool. Common tasks: `bootRun` (start), `test`, `build` (creates a runnable jar in `build/libs/`). After you edit `build.gradle`, reload the Gradle project in your IDE so it sees the new dependencies.

**Why the progress bar stops at about 80%:** Gradle counts *tasks*. Compiling finishes in seconds, but `bootRun` is the task that *is* your running app, so it only ends when the app stops. While the server is up, Gradle shows something like `80% EXECUTING > :bootRun`. That's normal, like `npm start` keeping the terminal busy. The app is ready once the log shows `Started HuaYuanApplication`; stop it with Ctrl+C.

```
./gradlew bootRun
  compileJava ─► processResources ─► classes ─► bootRun ════════════════════════► Ctrl+C
  └──────────── a few seconds ─────────────┘    └───────── your app runs here ─────────┘
                                                Gradle shows "80% EXECUTING > :bootRun"
```

### Check

```bash
cd backend && ./gradlew bootRun
curl "localhost:8080/api/hello?name=Guillaume"    # {"message":"Hello, Guillaume!"}
```

### Quiz 1

1. What is dependency injection, and what does Inversion of Control mean?
2. Why is constructor injection preferred over field injection (`@Autowired` on a field)? Give at least two reasons.
3. What does `@SpringBootApplication` do? What happens to a class placed *outside* its package?
4. How does auto-configuration decide what to configure? How do you override it?
5. `@Component` vs `@Bean`: when do you use which?
6. What is the default scope of a bean? Name another scope. Why must a singleton service avoid mutable fields?
7. Two beans implement the same interface. What happens when you inject the interface, and what are two ways to fix it?

---

## Chapter 2: A REST API

### Core concept: how a request reaches your method

Spring MVC has one central entry point, the **`DispatcherServlet`**. Every HTTP request goes through it, the way every request in Express goes through the app's router:

```
HTTP request
  → Tomcat
  → filters (security, logging; like Express middleware)
  → DispatcherServlet: finds the controller method whose mapping matches the URL and HTTP method
  → converts the request into method arguments (path, query string, JSON body → Java objects)
  → calls your method
  → converts the return value into the response (Java object → JSON, through Jackson)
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

### Core concept: layers and DTOs

The code is split into three layers, each with one job:

| Layer | Job | Knows about |
|-------|-----|-------------|
| **Controller** | HTTP: URLs, status codes, JSON | the service |
| **Service** | business rules ("no duplicate words") | the repository |
| **Repository** | reading and writing data | the database |

Each layer only calls the one below it. That's why, in chapter 4, the in-memory storage can be swapped for a real database without touching the controller.

A **DTO** (data transfer object) is a class that only describes what goes over the wire: here `CreateWordRequest` (what clients send) and `WordResponse` (what they get back). The API never exposes internal objects directly, so the database model can change without breaking clients, and clients can't send fields they shouldn't, such as an `id`. Records are a perfect fit for DTOs.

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

## Chapter 3: Validation and error handling

At the end of chapter 2, asking for a word that doesn't exist returned a `500`. The service threw `WordNotFoundException`, nothing caught it, and Spring treated it as a server crash. This chapter turns errors into proper responses.

### Core concept: declarative validation

**Bean Validation** (the `jakarta.validation` API) lets you describe the rules on the data itself, like a zod schema written as annotations:

```java
public record CreateWordRequest(@NotBlank @Size(max = 20) String hanzi, ...) {}
```

The annotations don't do anything on their own. Validation runs when you put **`@Valid`** in front of the `@RequestBody` parameter. Spring then checks the object *before* calling your method. If a rule fails, your method is never called: Spring throws `MethodArgumentNotValidException`, which becomes a `400 Bad Request`. Your controller code can assume the input is valid.

Common constraints: `@NotNull`, `@NotBlank` (not null and not just spaces), `@Size(min, max)`, `@Min`/`@Max`, `@Email`, `@Pattern(regexp = ...)`.

### Core concept: central error handling

Instead of a try/catch in every controller method, Spring lets you handle exceptions in one place, like an Express error middleware (`app.use((err, req, res, next) => ...)`):

- A class marked **`@RestControllerAdvice`** applies to every controller.
- Each **`@ExceptionHandler(SomeException.class)`** method in it catches that exception type, from any controller, and returns the response to send.

So the service simply throws `WordNotFoundException` when a word is missing. It knows nothing about HTTP, and the advice decides that this exception means `404`.

The response body uses **`ProblemDetail`** (RFC 9457), the standard JSON error format, built into Spring, with the content type `application/problem+json`:

  ```json
  {"type":"about:blank","title":"Not Found","status":404,"detail":"Word 99 not found"}
  ```

**`ResponseEntityExceptionHandler`** is a base class that already turns every built-in Spring MVC exception (bad JSON, wrong HTTP method, validation errors and so on) into a `ProblemDetail`. Your advice extends it and overrides only what it needs.

### Steps

1. Add the starter to `backend/build.gradle`, then reload Gradle in your IDE:

   ```groovy
   implementation 'org.springframework.boot:spring-boot-starter-validation'
   ```

2. Add constraints to `CreateWordRequest`:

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

3. In `WordController.create`, add `@Valid` (from `jakarta.validation.Valid`):

   ```java
   public ResponseEntity<WordResponse> create(@Valid @RequestBody CreateWordRequest request) {
   ```

4. Add `word/DuplicateWordException.java`:

   ```java
   package io.mugen.huayuan.word;

   public class DuplicateWordException extends RuntimeException {

   	public DuplicateWordException(String hanzi) {
   		super("Word " + hanzi + " already exists");
   	}
   }
   ```

   Throw it at the start of `WordService.create`:

   ```java
   boolean exists = words.values().stream().anyMatch(w -> w.hanzi().equals(request.hanzi()));
   if (exists) {
   	throw new DuplicateWordException(request.hanzi());
   }
   ```

5. Create `common/ApiExceptionHandler.java` (a new `common` package):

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

   	// Adds the failing fields to the 400 response: {"errors": {"hanzi": "must not be blank"}}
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
     -d '{"hanzi":"","pinyin":"x","meaning":"y"}'                      # 400 with "errors": {"hanzi": ...}
curl -i -X POST localhost:8080/api/words -H 'Content-Type: application/json' \
     -d '{"hanzi":"茶","pinyin":"chá","meaning":"tea"}'                # 409
```

### Quiz 3

1. What happens, step by step, when a request with an invalid body reaches a `@Valid @RequestBody` parameter?
2. `@ControllerAdvice` vs `@RestControllerAdvice`? How would you limit an advice to some controllers only?
3. What is `ProblemDetail`, and why use a standard error format?
4. Why use exceptions plus an advice instead of returning `ResponseEntity.notFound()` from every controller method?
5. Where should validation live: in the DTO, in the service, or in the database? Is checking for a duplicate `hanzi` in the service enough, or can two requests still race past it?
6. What information should never leak into an error response?

---

## Chapter 4: Persistence with JPA and Flyway

This chapter has the most interview questions, so take your time with it.

### Core concept: the ORM stack

Three names come up together, and interviewers like to check that you can tell them apart:

- **JPA** (Jakarta Persistence) is a *specification*: a set of interfaces and annotations (`@Entity`, `@Id`, `EntityManager`) describing how Java objects map to tables. It contains no working code.
- **Hibernate** is the *implementation* of JPA that does the actual work: it generates the SQL, runs it, and turns rows into objects. Think of Prisma's or TypeORM's engine.
- **Spring Data JPA** sits on top and removes the boilerplate. You write a **repository interface**, and Spring generates the class that implements it at startup.

An **entity** is a class mapped to a table: one object per row, one field per column.

```java
public interface WordRepository extends JpaRepository<Word, Long> { // <entity type, id type>
	boolean existsByHanzi(String hanzi);
}
```

From that interface alone you get:
- **CRUD methods:** `findAll()`, `findById(id)`, `save(entity)`, `deleteById(id)`, `count()` and more.
- **Derived queries:** Spring reads the method *name*. `existsByHanzi` becomes `select count(*) > 0 from word where hanzi = ?`. `findByPinyinContainingIgnoreCase` works too.
- **`@Query`:** for anything more complex, write the query yourself in **JPQL**, a SQL dialect that uses entity and field names (`Word`, `w.meaning`) instead of table and column names.

### Core concept: migrations with Flyway

The database schema is versioned like code. SQL files in `src/main/resources/db/migration` are named `V1__description.sql`, `V2__description.sql` and so on. At startup Flyway checks a history table and runs, in order, the ones that haven't run yet. It's the same idea as Prisma Migrate or knex migrations.

Two rules:
- **Never edit a migration that has already run** anywhere. Flyway stores a checksum of each one and refuses to start if a file changes. To change the schema, add a new migration.
- **Flyway owns the schema, not Hibernate.** `spring.jpa.hibernate.ddl-auto=validate` makes Hibernate only *check* that the entities match the tables, and fail at startup if they don't. Hibernate can also create or update tables itself (`create`, `update`), but that's unsafe in production: it can't rename columns or migrate data, and nobody reviews the SQL.

### Core concept: transactions and the persistence context

**`@Transactional`** on a method makes all of its database work one transaction: everything is committed at the end, or everything is rolled back if an exception escapes. On the class, it applies to every public method.

How it works matters, because it's a classic interview question. Spring doesn't inject your `WordService` directly. It injects a **proxy**: a generated object that wraps the service and does `begin transaction → call the real method → commit (or rollback)`. Consequences:
- A call from **one method of the class to another method of the same class** goes straight to the real object, not through the proxy, so the second method's `@Transactional` is ignored.
- It only works on public methods of Spring beans.
- By default it rolls back on unchecked exceptions (`RuntimeException`), **not** on checked ones.
- `readOnly = true` tells Hibernate and the database that nothing will be written, which lets them skip some work. Here it's the class default, and write methods override it with `@Transactional`.

During a transaction, Hibernate keeps every entity it has loaded in the **persistence context**, a cache of managed objects. If you change a field of a managed entity, Hibernate notices at commit and writes an `UPDATE` itself (**dirty checking**), without any `save` call.

### Core concept: lazy loading and the N+1 problem

Relationships (`@OneToMany`, `@ManyToOne`) can be **lazy**: the related rows are loaded only when you first touch them, with an extra query. That causes the most common JPA performance bug:

```java
List<Dialogue> dialogues = repository.findAll();   // 1 query
for (Dialogue d : dialogues) {
	d.getLines().size();                            // +1 query per dialogue → N extra queries
}
```

That's 1 + N queries where 1 would do. Fixes: a `join fetch` in a `@Query`, an `@EntityGraph` on the repository method, or a query that returns exactly the DTO you need.

`spring.jpa.open-in-view=false` keeps the database session closed once the service method returns. Lazy loading can then no longer happen silently while the controller writes the JSON. Instead you get a `LazyInitializationException`, which forces you to load what you need inside the service.

### Configuration and profiles

- A **profile** is a named set of settings. `application-dev.properties` is loaded on top of `application.properties` when the `dev` profile is active (`--spring.profiles.active=dev`). That's how you use H2 locally and PostgreSQL in production without changing code.
- For a group of related settings, a **`@ConfigurationProperties`** record is cleaner than many `@Value` fields: it binds every key under a prefix into one typed object.

### Steps

1. In `build.gradle`, use these dependencies:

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

   H2 is an in-memory database: no install needed, and it resets on every restart. The real app moves to PostgreSQL later.

2. Add to `application.properties`:

   ```properties
   spring.datasource.url=jdbc:h2:mem:huayuan
   spring.jpa.hibernate.ddl-auto=validate
   spring.jpa.open-in-view=false
   ```

3. Create `src/main/resources/db/migration/V1__create_word.sql`:

   ```sql
   CREATE TABLE word (
       id      BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
       hanzi   VARCHAR(20)  NOT NULL UNIQUE,
       pinyin  VARCHAR(60)  NOT NULL,
       meaning VARCHAR(255) NOT NULL
   );
   ```

   And `V2__seed_words.sql`:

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

4. Create the entity `word/Word.java`:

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
   		// required by JPA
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

   Entities are not records: Hibernate needs a no-argument constructor to create objects from rows, and non-final classes it can subclass for lazy loading. The constructor is `protected` so your own code uses the public one. `IDENTITY` means the database generates the id when the row is inserted.

5. Create `word/WordRepository.java`:

   ```java
   package io.mugen.huayuan.word;

   import java.util.List;

   import org.springframework.data.jpa.repository.JpaRepository;
   import org.springframework.data.jpa.repository.Query;

   public interface WordRepository extends JpaRepository<Word, Long> {

   	boolean existsByHanzi(String hanzi); // derived query

   	@Query("""
   			select w from Word w
   			where w.hanzi like concat('%', :q, '%')
   			   or lower(w.pinyin) like lower(concat('%', :q, '%'))
   			   or lower(w.meaning) like lower(concat('%', :q, '%'))
   			order by w.id""")
   	List<Word> search(String q);
   }
   ```

6. Add a mapper to `WordResponse`:

   ```java
   public record WordResponse(Long id, String hanzi, String pinyin, String meaning) {

   	static WordResponse from(Word word) {
   		return new WordResponse(word.getId(), word.getHanzi(), word.getPinyin(), word.getMeaning());
   	}
   }
   ```

7. Replace `WordService` with the database version. **The controller doesn't change**: that's the payoff of layering.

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
./gradlew bootRun     # the log shows Flyway applying V1 and V2
curl localhost:8080/api/words              # 10 words
curl "localhost:8080/api/words?q=china"    # 中国
```

### Quiz 4

1. JPA vs Hibernate vs Spring Data JPA: what is each one?
2. What does `@Transactional` do, and how? Why does calling a `@Transactional` method from another method of the same class not start a transaction?
3. What is the N+1 problem? Describe it and give three ways to fix it.
4. Lazy vs eager loading. What is `LazyInitializationException`, and why does `open-in-view=false` make it show up?
5. Why use Flyway instead of `ddl-auto=update` in production?
6. An entity is loaded in a transaction and a setter is called, but `save` is never called. Is the change saved? Why?
7. How do you switch from H2 to PostgreSQL in production without changing code?

---

## Chapter 5: Testing the backend

### Core concept: three kinds of test

Starting the whole Spring app takes a few seconds, so Spring lets you choose how much of it a test starts:

| Kind | What starts | Speed | Use it for |
|------|-------------|-------|------------|
| **Unit test** | nothing from Spring: you call `new` yourself, with mocks | milliseconds | business rules in services |
| **Slice test** | one layer of the app | about a second | a controller's HTTP behaviour, or a repository's queries |
| **`@SpringBootTest`** | the whole app | several seconds | a few end-to-end flows |

This is the **test pyramid**: many unit tests, fewer slice tests, a handful of full tests.

The tools:
- **JUnit 5** runs the tests: `@Test` marks a test method, like `it(...)`.
- **AssertJ** writes the assertions: `assertThat(x).isEqualTo(y)`, like `expect(x).toBe(y)`.
- **Mockito** creates fake objects, like `jest.fn()` and `jest.mock`:
  - `@Mock` creates a fake;
  - `when(mock.method(...)).thenReturn(...)` programs its answer;
  - `verify(mock).method(...)` checks that it was called.
- **The two slices used here:**
  - **`@WebMvcTest(WordController.class)`** starts only the web layer: the controller, the advice and JSON conversion. Nothing else exists, so the service has to be replaced with a fake, through **`@MockitoBean`**. Requests are sent through **`MockMvc`**. MockMvc sends fake HTTP requests straight to the `DispatcherServlet`, without opening a port, and lets you assert on the status and the JSON.
  - **`@DataJpaTest`** starts only JPA, the repositories and Flyway, on the test database. Each test runs in a transaction that is rolled back at the end, so tests don't affect each other.
- **`@Mock` vs `@MockitoBean`:** `@Mock` is plain Mockito, for unit tests. `@MockitoBean` puts the fake *into the Spring container*, replacing the real bean.

In Spring Boot 4, `@MockBean` is replaced by `@MockitoBean`, and the test annotations moved to new packages. Copy the imports below, not the ones from older tutorials.

### Steps

Create the tests under `src/test/java/io/mugen/huayuan/word/`.

1. `WordServiceTest.java`: a unit test.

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

2. `WordControllerTest.java`: a web slice test.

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

3. `WordRepositoryTest.java`: a JPA slice test, which also tests your migrations.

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

4. `WordApiIntegrationTest.java`: the full app.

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
   @Transactional // each test is rolled back, so tests don't affect each other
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

5. Exercise: write `hello/HelloControllerTest.java` yourself, using `@WebMvcTest(HelloController.class)`. `GreetingService` is not a controller, so you need `@Import(GreetingService.class)` or a `@MockitoBean`.

### Check

```bash
./gradlew test     # BUILD SUCCESSFUL; the report is in build/reports/tests/test/index.html
```

### Quiz 5

1. Unit test vs slice test vs integration test: what does each load, and when do you write which?
2. What does `@WebMvcTest` load, and what doesn't it load? Why do you need `@MockitoBean`?
3. `@Mock` vs `@MockitoBean`?
4. Why does `@DataJpaTest` roll back after each test, and why can that hide bugs?
5. How would you test against a real PostgreSQL instead of H2? (Hint: Testcontainers.)
6. What would you test first in a 2-hour coding task, and what would you skip?

---

# Part 2: Frontend

## Chapter 6: Components and signals

### Classic Angular vs modern Angular

A quick map. Each item is explained below or in later chapters.

| Classic Angular | Modern Angular |
|-----------|-----|
| `NgModule` declares components | **Standalone components** import what they use directly |
| `@Input() word: Word` | **`word = input.required<Word>()`**, a signal |
| `@Output() deleted = new EventEmitter<Word>()` | **`deleted = output<Word>()`** |
| Two-way `@Input` + `@Output` pair | **`model()`** |
| `*ngIf`, `*ngFor`, `ngSwitch` | **`@if`, `@for` (with `track`), `@switch`**; `@defer` for lazy chunks; `@let` for local variables |
| State in fields; zone.js triggers change detection | **Signals** (`signal`, `computed`, `effect`); this app runs **without zone.js** |
| Constructor injection | **`inject()`** |
| `AppModule` providers | `app.config.ts` with `provideRouter()`, `provideHttpClient()` |
| Karma + Jasmine | **Vitest** |
| `ng build` with webpack | esbuild + Vite (much faster) |

### Core concept: an Angular component, seen from React

An Angular component is a **TypeScript class** with a `@Component` decorator. The decorator gives the class:
- a **`selector`**: the HTML tag that uses it, such as `<app-word-card />`;
- a **template**: HTML with Angular syntax, inline (`template`) or in a separate file (`templateUrl`);
- styles that apply to this component only;
- **`imports`**: the other components and directives its template uses. A component can't use `<app-word-card>` unless `WordCard` is in its `imports`.

The big difference from React: **the class is created once and lives as long as the component is on screen**. There's no render function that runs again on every change, and so no hooks rules, no dependency arrays and no stale closures. Fields hold the state, methods handle events, and the template reads both.

Template syntax, compared with JSX:

| Angular template | React JSX | Meaning |
|------------------|-----------|---------|
| `{{ word().hanzi }}` | `{word.hanzi}` | show a value |
| `[value]="query()"` | `value={query}` | bind a property (one way, into the element) |
| `(click)="remove(w)"` | `onClick={() => remove(w)}` | listen to an event; `$event` is the event object |
| `@if (cond) { ... } @else { ... }` | `{cond ? ... : ...}` | conditional |
| `@for (w of words(); track w.id) { ... }` | `{words.map(w => <X key={w.id} />)}` | list; `track` is React's `key` |

**Standalone components:** classic Angular grouped components into `NgModule`s, and a component could only be used where its module was imported. Today every component is standalone and lists its own `imports`, like ES module imports in React. `NgModule` is legacy.

### Core concept: signals

A **signal** is a value wrapper that knows who reads it:

```ts
const count = signal(0);   // create
count();                   // read: call it like a function
count.set(5);              // replace
count.update((n) => n + 1);   // derive the new value from the old one
```

When the template reads `count()`, Angular records the dependency. When `count` changes, Angular updates **exactly the parts of the DOM that read it**: there's no virtual DOM diff and no re-render of the whole component.

- **`computed(() => ...)`** is a read-only signal derived from others, like `useMemo` with automatic dependencies: it tracks every signal it reads, caches the result, and recalculates only when one of them changes.
- **`effect(() => ...)`** runs code when the signals it reads change, like `useEffect`, again with automatic dependencies. Use it for side effects (logging, `localStorage`, a third-party library), never to compute one signal from another: that's what `computed` is for.
- **Signals compare by reference**, like React state. `words().push(x)` changes the array without Angular knowing. Always produce a new value: `words.update((ws) => [...ws, x])`.

### Core concept: inputs, outputs and data flow

Data goes **down** through inputs and events go **up** through outputs, as with props and callback props in React:

- **`word = input.required<Word>()`** declares a prop. It's a signal, so the template reads `word()`. The parent binds it with `[word]="..."`.
- **`deleted = output<Word>()`** declares an event. The child calls `this.deleted.emit(word)`, and the parent listens with `(deleted)="remove($event)"`, where `$event` is the emitted value.
- **`model()`** declares a two-way binding, the replacement for an `@Input`/`@Output` pair.

Components that aren't parent and child share state through a **service** (chapter 7), roughly where React would use Context or a store.

### Core concept: change detection

**Change detection** is how Angular decides when to update the DOM.

- **Classic Angular** used **zone.js**, a library that patches every browser async API (clicks, timers, HTTP). After any of them, Angular re-checked the bindings of every component, everywhere. It worked automatically but did a lot of unnecessary work.
- **`ChangeDetectionStrategy.OnPush`** told Angular to skip a component unless one of its inputs changed (by reference), an event fired inside it, or it was explicitly marked. All components in this guide use it.
- **Today**, signals tell Angular precisely what changed, so zone.js isn't needed anymore. This app is **zoneless**: there is no `zone.js` in `package.json`. In practice, state the template displays should live in signals, or the view won't update.

**`track` in `@for`** gives each item a stable identity (`word.id`), like React's `key`. When the list changes, Angular moves, adds and removes only the DOM nodes it needs to instead of rebuilding them all.

### Steps

1. Delete everything in `frontend/src/app/app.html` (it's the placeholder page). Delete `app.spec.ts` too; you'll write a new one in chapter 10.
2. Create `src/app/words/word.ts`:

   ```ts
   export interface Word {
     id: number;
     hanzi: string;
     pinyin: string;
     meaning: string;
   }

   export type CreateWord = Omit<Word, 'id'>;
   ```

3. Create `src/app/words/word-card.ts`, a presentational component:

   ```ts
   import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
   import { Word } from './word';

   @Component({
     selector: 'app-word-card',
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <article>
         <span class="hanzi">{{ word().hanzi }}</span>
         <span class="pinyin">{{ word().pinyin }}</span>
         <span>{{ word().meaning }}</span>
         <button type="button" (click)="deleted.emit(word())">Delete</button>
       </article>
     `,
     styles: `
       article { display: flex; align-items: baseline; gap: 1rem; padding: 0.5rem 0; }
       .hanzi { font-size: 1.5rem; }
       .pinyin { color: #666; }
     `,
   })
   export class WordCard {
     readonly word = input.required<Word>();
     readonly deleted = output<Word>();
   }
   ```

4. Create `src/app/words/word-list.ts`, which holds the state for now:

   ```ts
   import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
   import { WordCard } from './word-card';
   import { Word } from './word';

   @Component({
     selector: 'app-word-list',
     imports: [WordCard],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <input type="search" placeholder="Search" [value]="query()" (input)="onSearch($event)" />
       <p>{{ count() }} words</p>

       @for (word of filtered(); track word.id) {
         <app-word-card [word]="word" (deleted)="remove($event)" />
       } @empty {
         <p>No words found.</p>
       }
     `,
   })
   export class WordList {
     protected readonly words = signal<Word[]>([
       { id: 1, hanzi: '你好', pinyin: 'nǐ hǎo', meaning: 'hello' },
       { id: 2, hanzi: '茶', pinyin: 'chá', meaning: 'tea' },
     ]);
     protected readonly query = signal('');
     protected readonly filtered = computed(() =>
       this.words().filter((w) => w.meaning.includes(this.query())),
     );
     protected readonly count = computed(() => this.filtered().length);

     protected onSearch(event: Event): void {
       this.query.set((event.target as HTMLInputElement).value);
     }

     protected remove(word: Word): void {
       this.words.update((words) => words.filter((w) => w.id !== word.id));
     }
   }
   ```

5. Show it from the root component. In `app.ts`, replace the `imports` and the class body:

   ```ts
   import { Component } from '@angular/core';
   import { WordList } from './words/word-list';

   @Component({
     selector: 'app-root',
     imports: [WordList],
     templateUrl: './app.html',
     styleUrl: './app.css',
   })
   export class App {}
   ```

   And in `app.html`:

   ```html
   <h1>话园 HuaYuan</h1>
   <app-word-list />
   ```

### What happens when the app starts

1. `index.html` contains an empty `<app-root>` tag.
2. `main.ts` calls `bootstrapApplication(App, appConfig)`, like `createRoot(...).render(<App />)` in React.
3. `appConfig` (in `app.config.ts`) lists the app-wide **providers**: the router, and the HTTP client from chapter 7.
4. Angular creates `App` inside `<app-root>`. Its template contains `<app-word-list>`, so Angular creates `WordList`, which creates one `WordCard` per word.

About the modifiers in the components:
- `readonly` stops a field from being reassigned. The signal itself still changes through `set` and `update`.
- `protected` members are visible to the template but not to other classes. Use it for what only the template needs.
- `private` members are for the class's own code.

### Check

Run `npm start` and open <http://localhost:4200>. Typing "tea" filters the list, the count updates, and Delete removes a card.

### Quiz 6

1. What is a standalone component? What replaced `NgModule` declarations?
2. `signal` vs `computed` vs `effect`: when do you use each? Why shouldn't an `effect` set another signal?
3. Why does `words().push(w)` fail to update the view while `words.update(...)` works?
4. What does `OnPush` change? Which three things trigger a re-render of an `OnPush` component?
5. What is `track` in `@for` for? What goes wrong if you track by index on a list that gets reordered?
6. How does a child send data to its parent? How do two sibling components share state?
7. What did zone.js do, and why can modern Angular work without it?

---

## Chapter 7: Services, dependency injection and HTTP

### Core concept: dependency injection in Angular

Angular has its own dependency injection, built on the same idea as Spring's in chapter 1. A class declares what it needs, and the framework provides a shared instance.

- **A service** is a plain class with `@Injectable({ providedIn: 'root' })`. `root` means one instance for the whole app (a singleton, like a Spring bean), created the first time something asks for it.
- **`inject(WordService)`** asks for that instance. It replaces constructor parameters, and it can only be called while Angular is creating the object: in a field initializer or the constructor, not later in a method.
- **Providers** register things with the injector. `provideHttpClient()` in `app.config.ts` registers `HttpClient`. A component can also list `providers: [WordService]` to get its own private instance, shared with its children.

In React terms, it's like Context with a provider at the top of the app, except you don't write the provider: `providedIn: 'root'` takes care of it.

**Why services:** components should display things and react to the user. Fetching data, holding shared state and business logic go in services, so they can be reused and tested on their own. It's the same split as controller and service in Spring.

### Core concept: Observables

`HttpClient` returns **Observables** (from the RxJS library) instead of Promises. An Observable is like a Promise with three differences:

| Promise | Observable |
|---------|-----------|
| starts working as soon as it's created | **lazy**: nothing happens until someone calls `.subscribe()` |
| one value | zero, one or **many values** over time |
| can't be cancelled | **cancellable**: unsubscribing aborts the HTTP request |

So `wordService.getAll()` alone sends **nothing**. The request goes out when you `.subscribe(words => ...)`, and each new subscription sends a new request. HTTP Observables emit once and complete, so they clean themselves up. Long-lived ones, such as a timer or a form's value changes, must be unsubscribed from, or they leak like a `useEffect` without a cleanup function.

**Observables or signals?**
- **RxJS** is for **events over time**: streams, waiting until the user stops typing, cancelling outdated requests.
- **Signals** are for **state that the template displays**.
- They convert into each other with `toSignal()` and `toObservable()` from `@angular/core/rxjs-interop`.

RxJS **operators** transform a stream inside `.pipe(...)`, like array methods for values that arrive over time. Operators to know for interviews:
- `map`, `filter`, `tap` (side effect, value unchanged), `catchError`.
- `debounceTime(300)`: wait until the values stop for 300 ms. `distinctUntilChanged()`: skip repeats.
- The four "flattening" operators each start a new Observable, such as an HTTP request, for every value. They differ in what happens when a new value arrives while the previous request is still running:
  - `switchMap`: **cancel** the previous one. Use it for search-as-you-type.
  - `mergeMap`: run them **in parallel**.
  - `concatMap`: **queue** them and run one after another.
  - `exhaustMap`: **ignore** new values until the current one finishes. Use it for a submit button.

### Core concept: interceptors and the dev proxy

- An **interceptor** is a function that every HTTP request passes through, on the way out and on the way back, like Express middleware or an axios interceptor. Typical uses are adding an auth header, logging, and handling errors in one place.
- **The dev proxy:**
  - The browser blocks a page from `localhost:4200` from reading responses from `localhost:8080`, because they are different *origins* (the port counts). That's the **same-origin policy**.
  - Allowing it requires the server to send **CORS** headers.
  - Instead, the Angular dev server **proxies** `/api/*` to Spring, like Vite's `server.proxy`. The browser only ever talks to `:4200`, so the problem never comes up.
  - In production you usually serve both from the same origin too, so CORS isn't needed there either.

### Steps

1. Create `frontend/proxy.conf.json`:

   ```json
   {
     "/api": {
       "target": "http://localhost:8080",
       "secure": false
     }
   }
   ```

   In `angular.json`, add `options` to the `serve` target:

   ```json
   "serve": {
     "builder": "@angular/build:dev-server",
     "options": {
       "proxyConfig": "proxy.conf.json"
     },
   ```

2. Create `src/app/core/error.interceptor.ts`:

   ```ts
   import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
   import { catchError, throwError } from 'rxjs';

   export const errorInterceptor: HttpInterceptorFn = (req, next) =>
     next(req).pipe(
       catchError((error: HttpErrorResponse) => {
         console.error(`${req.method} ${req.url} failed with ${error.status}`, error.error);
         return throwError(() => error);
       }),
     );
   ```

3. Register `HttpClient` in `app.config.ts`:

   ```ts
   import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
   import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
   import { provideRouter } from '@angular/router';
   import { routes } from './app.routes';
   import { errorInterceptor } from './core/error.interceptor';

   export const appConfig: ApplicationConfig = {
     providers: [
       provideBrowserGlobalErrorListeners(),
       provideRouter(routes),
       provideHttpClient(withFetch(), withInterceptors([errorInterceptor])),
     ],
   };
   ```

4. Create `src/app/words/word.service.ts`:

   ```ts
   import { HttpClient, HttpParams } from '@angular/common/http';
   import { Injectable, inject } from '@angular/core';
   import { Observable } from 'rxjs';
   import { CreateWord, Word } from './word';

   @Injectable({ providedIn: 'root' })
   export class WordService {
     private readonly http = inject(HttpClient);
     private readonly baseUrl = '/api/words';

     getAll(query = ''): Observable<Word[]> {
       const params = query ? new HttpParams().set('q', query) : undefined;
       return this.http.get<Word[]>(this.baseUrl, { params });
     }

     create(word: CreateWord): Observable<Word> {
       return this.http.post<Word>(this.baseUrl, word);
     }

     delete(id: number): Observable<void> {
       return this.http.delete<void>(`${this.baseUrl}/${id}`);
     }
   }
   ```

5. Load the data from the API in `word-list.ts`. Searching now happens on the server, so `filtered` goes away:

   ```ts
   import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
   import { WordCard } from './word-card';
   import { Word } from './word';
   import { WordService } from './word.service';

   @Component({
     selector: 'app-word-list',
     imports: [WordCard],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <input type="search" placeholder="Search" [value]="query()" (input)="onSearch($event)" />
       <p>{{ count() }} words</p>

       @for (word of words(); track word.id) {
         <app-word-card [word]="word" (deleted)="remove($event)" />
       } @empty {
         <p>No words found.</p>
       }
     `,
   })
   export class WordList implements OnInit {
     private readonly wordService = inject(WordService);

     protected readonly words = signal<Word[]>([]);
     protected readonly query = signal('');
     protected readonly count = computed(() => this.words().length);

     ngOnInit(): void {
       this.load();
     }

     protected onSearch(event: Event): void {
       this.query.set((event.target as HTMLInputElement).value);
       this.load();
     }

     protected remove(word: Word): void {
       this.wordService.delete(word.id).subscribe(() => {
         this.words.update((words) => words.filter((w) => w.id !== word.id));
       });
     }

     private load(): void {
       this.wordService.getAll(this.query()).subscribe((words) => this.words.set(words));
     }
   }
   ```

### Check

Start the backend and the frontend (restart `npm start` so it picks up the proxy). The page shows the 10 words from the database. Searching for "china" asks the server, and Delete removes a word from the database. In the browser's network tab, the requests go to `localhost:4200/api/...`.

### Quiz 7

1. What does `providedIn: 'root'` mean? How do you get a separate service instance per component?
2. `inject()` vs constructor injection: where can `inject()` be called, and where can't it?
3. Cold vs hot Observables. What happens if you call `getAll()` but never subscribe?
4. Typing quickly in the search box sends one request per key press. Responses can arrive out of order. Which RxJS operators fix this, and how?
5. `switchMap` vs `mergeMap` vs `concatMap` vs `exhaustMap`: give one use case each.
6. When do you need to unsubscribe? Name two ways to do it (hint: `takeUntilDestroyed`, `toSignal`).
7. What is CORS? Why doesn't this setup need it in development, and what changes in production?

---

## Chapter 8: Routing

### Core concept: client-side routing

As in a React Router app, the browser loads one page, `index.html`. After that, the **router** reads the URL and decides which component to show, without asking the server for a new page:

- **Routes** live in `app.routes.ts`: a list of `{ path, component }` objects, like React Router's `createBrowserRouter([...])`.
- **`<router-outlet />`** marks where the matched component is displayed, like React Router's `<Outlet />`.
- **`routerLink="/words"`** replaces `href`. Clicking it changes the URL and swaps the component without reloading, like `<Link to>`. `routerLinkActive="active"` adds a CSS class while the link's route is the current one.
- **`inject(Router).navigate([...])`** navigates from code, like `useNavigate()`.
- **Matching:** routes are tried in order and the first match wins. `:id` is a parameter. `**` matches anything, so it must come last.

**Lazy loading:** with `loadComponent: () => import('./words/word-list')`, a page's code goes into its own JavaScript file (a *chunk*), downloaded the first time the user visits that page. It's the same idea as `React.lazy(() => import(...))`. The first load gets faster because users don't download pages they never open.

**Route parameters as inputs:** with `withComponentInputBinding()` in `app.config.ts`, a route parameter such as `:id` is passed to the component input with the same name. Previously you had to inject `ActivatedRoute` and subscribe to its `paramMap`.

### Core concept: `httpResource`

Loading data has the same three states everywhere: loading, loaded or failed. **`httpResource`** handles all three as signals, much like React Query or SWR's `useQuery`:

```ts
word = httpResource<Word>(() => `/api/words/${this.id()}`);
// word.value()      the data, once loaded
// word.hasValue()   true once data is there
// word.isLoading()  true while the request runs
// word.error()      the error, if it failed
```

The URL is a function that reads signals. When `id()` changes, the resource **reloads automatically** and cancels the old request. Use it for GET requests that display data. For actions such as POST and DELETE, call `HttpClient` directly, as `WordService` does.

**Guards** are functions the router calls before entering or leaving a route, for example to require a login (`CanActivateFn`) or to warn about unsaved changes (`CanDeactivateFn`, chapter 9).

### Steps

1. Replace `app.routes.ts`:

   ```ts
   import { Routes } from '@angular/router';

   export const routes: Routes = [
     { path: '', redirectTo: 'words', pathMatch: 'full' },
     { path: 'words', loadComponent: () => import('./words/word-list').then((m) => m.WordList) },
     { path: 'words/:id', loadComponent: () => import('./words/word-detail').then((m) => m.WordDetail) },
     { path: '**', redirectTo: 'words' },
   ];
   ```

   Order matters: the first matching route wins, and `**` must come last.

2. In `app.config.ts`, turn on input binding:

   ```ts
   import { provideRouter, withComponentInputBinding } from '@angular/router';
   // ...
   provideRouter(routes, withComponentInputBinding()),
   ```

3. Create `src/app/words/word-detail.ts`:

   ```ts
   import { httpResource } from '@angular/common/http';
   import { ChangeDetectionStrategy, Component, input } from '@angular/core';
   import { RouterLink } from '@angular/router';
   import { Word } from './word';

   @Component({
     selector: 'app-word-detail',
     imports: [RouterLink],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       @if (word.hasValue()) {
         @let w = word.value();
         <h2>{{ w.hanzi }}</h2>
         <p>{{ w.pinyin }} · {{ w.meaning }}</p>
       } @else if (word.error()) {
         <p>Word not found.</p>
       } @else {
         <p>Loading…</p>
       }
       <a routerLink="/words">Back to the list</a>
     `,
   })
   export class WordDetail {
     // Filled from the :id route parameter, thanks to withComponentInputBinding().
     readonly id = input.required<string>();

     protected readonly word = httpResource<Word>(() => `/api/words/${this.id()}`);
   }
   ```

4. In `word-card.ts`, make the characters a link. Add `RouterLink` to `imports: [RouterLink]` (from `@angular/router`) and replace the `hanzi` span:

   ```html
   <a [routerLink]="['/words', word().id]" class="hanzi">{{ word().hanzi }}</a>
   ```

5. Switch the root component to the router. In `app.ts`:

   ```ts
   import { Component } from '@angular/core';
   import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

   @Component({
     selector: 'app-root',
     imports: [RouterOutlet, RouterLink, RouterLinkActive],
     templateUrl: './app.html',
     styleUrl: './app.css',
   })
   export class App {}
   ```

   `app.html`:

   ```html
   <header>
     <h1>话园 HuaYuan</h1>
     <nav>
       <a routerLink="/words" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Words</a>
       <a routerLink="/words/new" routerLinkActive="active">Add word</a>
     </nav>
   </header>
   <main>
     <router-outlet />
   </main>
   ```

   `app.css`:

   ```css
   header { display: flex; align-items: baseline; gap: 2rem; padding: 1rem; border-bottom: 1px solid #ddd; }
   nav { display: flex; gap: 1rem; }
   .active { font-weight: bold; }
   main { padding: 1rem; }
   ```

### Check

- Clicking 茶 opens `/words/10`.
- Opening `/words/999` shows "Word not found."
- The back and forward buttons work.
- `npm run build` lists `word-list` and `word-detail` as separate **lazy chunk files**.

### Quiz 8

1. What does lazy loading improve? How do you verify that a route is really lazy?
2. Two ways to read `:id` in a component: the old one and the new one. What are they?
3. What does `httpResource` give you compared with `subscribe` + `signal`? When would you still use `HttpClient` directly?
4. Why does route order matter? Where does `**` go?
5. `CanActivate` vs `CanMatch` vs `CanDeactivate`: when do you use each?
6. What is a resolver, and why is it used less now?

---

## Chapter 9: Forms

### Core concept: reactive forms

Angular has two form systems. **Reactive forms** are the standard one, comparable to react-hook-form: the form is an object in your class, and the template only connects inputs to it.

- A **`FormControl`** holds one field: its value, its validators and its state.
- A **`FormGroup`** groups controls into an object: `{ hanzi, pinyin, meaning }`.
- **`NonNullableFormBuilder.group({...})`** builds the group in a short syntax: `field: [initialValue, validators]`.
- In the template, `[formGroup]="form"` connects the `<form>`, and `formControlName="hanzi"` connects each input. Typing updates the control, and setting the control updates the input.
- **`Validators.required`, `Validators.maxLength(20)`** and the others run on every change. `form.invalid` is true while any control fails.
- **States:**
  - each control knows if it's `valid`, `dirty` (the value was changed) and `touched` (the user left the field);
  - show errors only once a field is `touched`, so users aren't scolded before they type;
  - `form.controls.hanzi.hasError('required')` tells you which rule failed.

**Typed forms (since Angular 14):** with `NonNullableFormBuilder`, TypeScript knows that `form.getRawValue()` is `{ hanzi: string; pinyin: string; meaning: string }`. That matches `CreateWord`, so it can go straight to the service. Before that, form values were typed `any`.

**Template-driven forms** (`[(ngModel)]` on each input) are the other system: less code, but the logic lives in the template, which makes them harder to test and to validate in complex cases. Prefer reactive forms in interviews.

**Signal forms** (`@angular/forms/signals`, stable since Angular 22): the newest option, a form built from a signal model. It's worth knowing they exist; reactive forms are still what most codebases and interviewers expect.
**Validation in two places:** the client validates for the user's comfort (instant feedback). The **server is the authority**, because anyone can call the API without your UI. Always show server errors too, such as our 409 for a duplicate word.

**`CanDeactivateFn`** is a guard the router calls before *leaving* a route. Returning `false` cancels the navigation. Here it asks for confirmation when the form has unsaved changes.

### Steps

1. Create `src/app/words/word-form.ts`:

   ```ts
   import { HttpErrorResponse } from '@angular/common/http';
   import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
   import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
   import { Router } from '@angular/router';
   import { WordService } from './word.service';

   @Component({
     selector: 'app-word-form',
     imports: [ReactiveFormsModule],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <form [formGroup]="form" (ngSubmit)="save()">
         <label>Hanzi <input formControlName="hanzi" /></label>
         <label>Pinyin <input formControlName="pinyin" /></label>
         <label>Meaning <input formControlName="meaning" /></label>

         @if (form.controls.hanzi.touched && form.controls.hanzi.hasError('required')) {
           <p class="error">Hanzi is required.</p>
         }
         @if (serverError()) {
           <p class="error">{{ serverError() }}</p>
         }

         <button type="submit" [disabled]="form.invalid">Save</button>
       </form>
     `,
     styles: `
       form { display: flex; flex-direction: column; gap: 0.5rem; max-width: 20rem; }
       .error { color: crimson; }
     `,
   })
   export class WordForm {
     private readonly wordService = inject(WordService);
     private readonly router = inject(Router);

     readonly form = inject(NonNullableFormBuilder).group({
       hanzi: ['', [Validators.required, Validators.maxLength(20)]],
       pinyin: ['', Validators.required],
       meaning: ['', Validators.required],
     });

     protected readonly serverError = signal<string | null>(null);

     protected save(): void {
       this.wordService.create(this.form.getRawValue()).subscribe({
         next: (word) => {
           this.form.markAsPristine(); // so the guard lets us leave
           this.router.navigate(['/words', word.id]);
         },
         error: (error: HttpErrorResponse) => this.serverError.set(error.error?.detail ?? 'Saving failed'),
       });
     }
   }
   ```

2. Create `src/app/words/unsaved-changes.guard.ts`:

   ```ts
   import { CanDeactivateFn } from '@angular/router';
   import { WordForm } from './word-form';

   export const unsavedChangesGuard: CanDeactivateFn<WordForm> = (component) =>
     !component.form.dirty || confirm('Discard your changes?');
   ```

3. Add the route in `app.routes.ts`, **before** `words/:id`. Otherwise "new" would be read as an id:

   ```ts
   import { unsavedChangesGuard } from './words/unsaved-changes.guard';
   // ...
   {
     path: 'words/new',
     loadComponent: () => import('./words/word-form').then((m) => m.WordForm),
     canDeactivate: [unsavedChangesGuard],
   },
   ```

### Check

- "Add word" opens the form, and Save stays disabled until all three fields are filled.
- Saving 水 / shuǐ / water opens its detail page.
- Adding 茶 again shows "Word 茶 already exists" (the server's 409).
- Typing something and then clicking "Words" asks for confirmation.

### Quiz 9

1. Reactive vs template-driven forms: name two differences. Which would you pick in an interview, and why?
2. What does `NonNullableFormBuilder` change? What is the difference between `value` and `getRawValue()`?
3. How do you write a custom validator? And a cross-field validator, such as "password confirmation must match"?
4. Why validate on both the client and the server?
5. What does `dirty` mean compared with `touched`?
6. How would you stop a double submit if the user clicks Save twice quickly?

---

## Chapter 10: Testing the frontend

### Core concept: testing with TestBed

**Vitest** runs the tests (`npm test`), and the API is the Jest one you know: `describe`, `it`, `expect`, `beforeEach`, `vi.fn()`. The Angular-specific part is **`TestBed`**, which has no Jest equivalent. It builds a small Angular app for one test, so that a component can be created, rendered into a real DOM (jsdom) and inspected:

- **`TestBed.configureTestingModule({ imports, providers })`** declares what exists in this mini-app: the component under test, and the providers it needs, such as the router or a fake service.
- **`TestBed.createComponent(WordCard)`** creates the component and returns a **fixture**:
  - `fixture.nativeElement` is the rendered DOM element, which you query with `querySelector` and `textContent`;
  - `fixture.componentInstance` is the class instance;
  - `fixture.componentRef.setInput('word', tea)` sets an input, the way a parent would.
- **Rendering is explicit:** call `fixture.detectChanges()` to update the DOM after a change, or `await fixture.whenStable()` to also wait for async work to finish.
- **`TestBed.inject(X)`** gets a service from the test injector.
- **Faking dependencies:** `{ provide: WordService, useValue: fakeService }` tells the injector to hand out your fake instead of the real class. This is dependency injection paying off in tests, just like `@MockitoBean` in Spring.
- **HTTP:** with `provideHttpClientTesting()`, `HttpClient` sends nothing. **`HttpTestingController`** lets you check which request was made (`expectOne(url)`) and answer it with fake data (`flush(data)`).

**What to test:** components through their DOM (what the user sees and clicks), services through the HTTP calls they make. Don't test Angular itself.

### Steps

1. `src/app/words/word-card.spec.ts`:

   ```ts
   import { TestBed } from '@angular/core/testing';
   import { provideRouter } from '@angular/router';
   import { WordCard } from './word-card';
   import { Word } from './word';

   describe('WordCard', () => {
     const tea: Word = { id: 1, hanzi: '茶', pinyin: 'chá', meaning: 'tea' };

     function setup() {
       TestBed.configureTestingModule({ imports: [WordCard], providers: [provideRouter([])] });
       const fixture = TestBed.createComponent(WordCard);
       fixture.componentRef.setInput('word', tea);
       fixture.detectChanges();
       return fixture;
     }

     it('renders the word', () => {
       const element = setup().nativeElement as HTMLElement;
       expect(element.textContent).toContain('茶');
       expect(element.textContent).toContain('chá');
     });

     it('emits deleted when the button is clicked', () => {
       const fixture = setup();
       let emitted: Word | undefined;
       fixture.componentInstance.deleted.subscribe((word) => (emitted = word));

       (fixture.nativeElement as HTMLElement).querySelector('button')!.click();

       expect(emitted).toEqual(tea);
     });
   });
   ```

2. `src/app/words/word.service.spec.ts`:

   ```ts
   import { provideHttpClient } from '@angular/common/http';
   import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
   import { TestBed } from '@angular/core/testing';
   import { WordService } from './word.service';
   import { Word } from './word';

   describe('WordService', () => {
     let service: WordService;
     let http: HttpTestingController;

     beforeEach(() => {
       TestBed.configureTestingModule({
         providers: [provideHttpClient(), provideHttpClientTesting()],
       });
       service = TestBed.inject(WordService);
       http = TestBed.inject(HttpTestingController);
     });

     afterEach(() => http.verify()); // fails if an unexpected request was sent

     it('searches words with the q parameter', () => {
       const words: Word[] = [{ id: 1, hanzi: '茶', pinyin: 'chá', meaning: 'tea' }];
       let result: Word[] = [];

       service.getAll('tea').subscribe((w) => (result = w));
       const request = http.expectOne('/api/words?q=tea');
       expect(request.request.method).toBe('GET');
       request.flush(words);

       expect(result).toEqual(words);
     });
   });
   ```

3. `src/app/app.spec.ts`:

   ```ts
   import { TestBed } from '@angular/core/testing';
   import { provideRouter } from '@angular/router';
   import { App } from './app';

   describe('App', () => {
     it('shows the navigation', async () => {
       TestBed.configureTestingModule({ imports: [App], providers: [provideRouter([])] });
       const fixture = TestBed.createComponent(App);
       await fixture.whenStable();

       const links = (fixture.nativeElement as HTMLElement).querySelectorAll('nav a');
       expect(links.length).toBe(2);
     });
   });
   ```

4. Exercise: test `WordList`.
   - Provide a fake `WordService` with `{ provide: WordService, useValue: { getAll: () => of([...]), delete: () => of(undefined) } }`.
   - Check that it renders one card per word.
   - Check that clicking Delete removes a card.

### Check

```bash
npm test          # all green
npm run build     # no errors or budget warnings
```

### Quiz 10

1. How do you set a signal input in a test? How do you trigger and assert an output?
2. Why mock `WordService` in a component test instead of mocking `HttpClient`?
3. What does `http.verify()` protect you from?
4. `detectChanges()` vs `whenStable()`?
5. What would you **not** unit-test in a timed interview task?

---

## Chapter 11: Interview prep

### Explain these out loud in under a minute each

**Spring**
- What happens from `main()` to "Tomcat started on port 8080"?
- What happens to an HTTP request: filter chain → `DispatcherServlet` → controller → `HttpMessageConverter` → response?
- Bean lifecycle and scopes; how `@Transactional` proxies work.
- The N+1 problem, and how to fix it.
- How you'd add authentication: Spring Security, a filter chain, sessions vs JWT.

**Angular**
- The change detection story: zone.js → `OnPush` → signals and zoneless.
- `signal`, `computed`, `effect`, `linkedSignal`, `resource`/`httpResource`: one sentence each.
- Smart (container) vs presentational components.
- RxJS flattening operators, and when to unsubscribe.
- `@defer`: what it lazy-loads and which triggers it supports.

### Game plan for a 2-hour full-stack task

1. **Read and ask (5 min):** clarify the requirements out loud and write down your assumptions.
2. **Backend first (40 min):** entity → Flyway migration → repository → service → controller → error handler. Test with curl.
3. **One backend test per layer (15 min):** a `@WebMvcTest` for the controller and a unit test for the service.
4. **Frontend (40 min):** service → list page → form → routes. Use the proxy.
5. **Polish (10 min):** loading and error states, empty states.
6. **Leave a README (10 min):** how to run it, what you would do next with more time.

Commit after each step with clear messages. Interviewers read the history.

### Final check

When everything works, you have:
- a layered Spring Boot API with validation, `ProblemDetail` errors, JPA, Flyway and tests at three levels;
- an Angular app with standalone components, signals, lazy routes, a typed form, a guard, an interceptor and tests.

That's the foundation for HuaYuan. Chapters 12 and 13 go further, with a component library and end-to-end tests; after them, the next steps are in [TODO.md](TODO.md).

---

# Part 3: Going further

Two shorter chapters on things that come up in real codebases and interview tasks: a commercial component library, and end-to-end tests in a real browser.

## Chapter 12: A component library with DevExtreme

Many business apps don't hand-build tables and inputs: they use a component library, and DevExtreme is a common one in enterprise Angular codebases. In this chapter the word list becomes a DevExtreme **data grid**, and the form inputs become DevExtreme **text boxes**. The point isn't to memorise DevExtreme's API (the docs are open during an interview); it's to understand how a third-party widget plugs into Angular.

### Core concept: wrapper components and their configuration

DevExtreme's widgets are written in plain TypeScript, independent of any framework. `devextreme-angular` wraps each one in an Angular component (`<dx-data-grid>`, `<dx-text-box>`, `<dx-button>`). You configure them in three ways:

- **Inputs** for simple options: `[dataSource]="store"`, `keyExpr="id"`, `[showBorders]="true"`.
- **Nested configuration components** for options that are objects or lists:
  - `dxo-*` (*o* for *option*) is one object, such as `<dxo-editing [allowDeleting]="true" />` for the grid's `editing` option;
  - `dxi-*` (*i* for *item*) is one item of a list, such as one `<dxi-column dataField="hanzi" />` per column.
  - These tags render nothing; they're a readable way to write the big options object, like JSX props on a React component that are themselves objects.
- **Events** are outputs named after the widget's callbacks: `(onRowRemoved)="..."`, `(onValueChanged)="..."`.

Three more pieces you'll use:

- **`*dxTemplate`** lets you put Angular markup inside a widget, for example a `routerLink` in a grid cell. It's like passing a render function as a prop in React.
- **`viewChild(DxDataGridComponent)`** gets the wrapper component, and its `.instance` is the underlying widget, with imperative methods such as `refresh()`. Same idea as a React `ref`.
- **Licensing:** DevExtreme is commercial. Without a licence key it works fully but shows an evaluation banner and a console warning, which is fine for learning.

### Core concept: data sources and stores

You can give the grid a plain array. More often you give it a **store**, an object that knows how to load and change data. A **`CustomStore`** is a store whose operations you write yourself:

```ts
new CustomStore<Word, number>({
  key: 'id',
  load: () => lastValueFrom(wordService.getAll()),       // must return a Promise (or an array)
  remove: (key) => lastValueFrom(wordService.delete(key)),
});
```

When the user deletes a row, the grid calls `remove(key)` and reloads. The grid owns the "when", your store owns the "how".

**Observables vs Promises:** DevExtreme expects Promises, while `HttpClient` returns Observables. `lastValueFrom(obs$)` converts one into the other: it subscribes, and resolves with the last value when the Observable completes. `HttpClient` Observables emit once and complete, so that's exactly right. (`firstValueFrom` resolves on the first value instead and unsubscribes; for a single HTTP call the two behave the same.)

**Client-side vs remote operations:** by default the grid loads everything, then sorts, filters and pages in the browser. With `remoteOperations`, it passes the sort, filter and page to `load(loadOptions)` instead, and the server does the work. That's the choice you'd make for the 500 HSK words with server paging (TODO task 3).

### Core concept: `ControlValueAccessor`

How can `formControlName="hanzi"` work on a `<dx-text-box>`, when Angular doesn't know that component? Through **`ControlValueAccessor`**, the interface that connects any component to Angular forms. It has four methods:

- `writeValue(value)`: the form sets the component's value;
- `registerOnChange(fn)`: the component calls `fn(newValue)` when the user changes it;
- `registerOnTouched(fn)`: the component calls `fn()` when the user leaves it;
- `setDisabledState(disabled)`, optional.

A component that implements it and registers itself under the `NG_VALUE_ACCESSOR` token works with `formControlName`, `[formControl]` and `ngModel`, like a native `<input>`. DevExtreme's editors do this, so your typed form and its validators stay exactly as they are. Writing your own `ControlValueAccessor`, for example a star-rating input, is a classic interview question.

### Steps

1. Install the packages, in `frontend/`:

   ```bash
   npm install devextreme devextreme-angular
   ```

2. Add the theme. In `angular.json`, put the DevExtreme stylesheet **before** your own styles, so yours can override it:

   ```json
   "styles": [
     "node_modules/devextreme/dist/css/dx.light.css",
     "src/styles.css"
   ]
   ```

   In `src/index.html`, add the class DevExtreme uses for its base styles: `<body class="dx-viewport">`.

3. Replace `src/app/words/word-list.ts`:

   ```ts
   import { ChangeDetectionStrategy, Component, inject, signal, viewChild } from '@angular/core';
   import { RouterLink } from '@angular/router';
   import { DxDataGridComponent, DxDataGridModule, DxTextBoxModule } from 'devextreme-angular';
   import CustomStore from 'devextreme/data/custom_store';
   import { lastValueFrom } from 'rxjs';
   import { Word } from './word';
   import { WordService } from './word.service';

   @Component({
     selector: 'app-word-list',
     imports: [DxDataGridModule, DxTextBoxModule, RouterLink],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <dx-text-box
         mode="search"
         placeholder="Search"
         valueChangeEvent="input"
         [value]="query()"
         (onValueChanged)="onSearch($event.value)"
       />

       <dx-data-grid [dataSource]="store" [showBorders]="true" noDataText="No words found.">
         <dxi-column dataField="hanzi" caption="Hanzi" cellTemplate="hanziCell" />
         <dxi-column dataField="pinyin" caption="Pinyin" />
         <dxi-column dataField="meaning" caption="Meaning" />

         <dxo-editing mode="row" [allowDeleting]="true" />
         <dxo-summary>
           <dxi-total-item column="hanzi" summaryType="count" displayFormat="{0} words" />
         </dxo-summary>

         <div *dxTemplate="let cell of 'hanziCell'">
           <a [routerLink]="['/words', cell.data.id]" class="hanzi">{{ cell.value }}</a>
         </div>
       </dx-data-grid>
     `,
     styles: `
       dx-text-box { max-width: 20rem; margin-bottom: 1rem; }
       .hanzi { font-size: 1.5rem; }
     `,
   })
   export class WordList {
     private readonly wordService = inject(WordService);
     private readonly grid = viewChild.required(DxDataGridComponent);

     protected readonly query = signal('');

     protected readonly store = new CustomStore<Word, number>({
       key: 'id',
       load: () => lastValueFrom(this.wordService.getAll(this.query())),
       remove: (id) => lastValueFrom(this.wordService.delete(id)),
     });

     protected onSearch(value: string): void {
       this.query.set(value);
       this.grid().instance.refresh(); // calls store.load() again
     }
   }
   ```

   Compare it with the chapter 7 version: `ngOnInit`, the `words` signal, `count` and `remove()` are gone. The grid decides when to load and delete; the store says how. The search box stays outside the grid because searching happens on the server (the grid's own `searchPanel` would filter in the browser).

   `WordCard` isn't used by the list any more. Keep it and its test: it's still a good example of a presentational component.

4. Switch the form to DevExtreme editors. In `word-form.ts`, add `DxTextBoxModule` and `DxButtonModule` (from `devextreme-angular`) to `imports`, and replace the three labels and the button:

   ```html
   <dx-text-box formControlName="hanzi" label="Hanzi" labelMode="floating" />
   <dx-text-box formControlName="pinyin" label="Pinyin" labelMode="floating" />
   <dx-text-box formControlName="meaning" label="Meaning" labelMode="floating" />
   ...
   <dx-button text="Save" type="default" [useSubmitBehavior]="true" [disabled]="form.invalid" />
   ```

   Nothing in the class changes: the form group, the validators and the guard keep working, thanks to `ControlValueAccessor`.

5. Your chapter 10 `WordList` test (the exercise) now fails, because there are no cards any more. Delete it: rendering a full data grid in jsdom is slow and brittle, and the next chapter tests the list in a real browser instead.

### Check

- `/words` shows a grid with the 10 words and "10 words" at the bottom; clicking a column header sorts it.
- Typing "tea" in the search box sends `GET /api/words?q=tea` (network tab) and the grid shows only 茶.
- Clicking 茶 opens its detail page.
- "Delete" on a row asks for confirmation, sends a `DELETE`, and the row disappears.
- The form looks different but behaves as before: Save stays disabled until the three fields are filled, and the 409 still shows.
- `npm run build`: the DevExtreme JavaScript is in the lazy chunks of `word-list` and `word-form`, not in the initial bundle. The theme stylesheet is global, so it is in the initial bundle and will probably exceed the `initial` budget: raise `maximumWarning` in `angular.json` and note why.

### Quiz 12

1. What's the difference between `dxo-*` and `dxi-*` tags? Why use them instead of one big options object in the class?
2. Why does `CustomStore` need `lastValueFrom`? What would go wrong with an Observable that never completes, such as a WebSocket stream?
3. What does `ControlValueAccessor` do? List its methods, and explain how Angular finds the implementation for a given element.
4. The search calls the server on every keystroke. How would you debounce it? Give two ways: one with RxJS, one with a DevExtreme option.
5. Client-side vs remote operations: when does each make sense? What would `load(loadOptions)` have to send to the server for remote paging?
6. What does the lazy route protect you from when you add a heavy library like this? What would you check before adding a component library to a project?

---

## Chapter 13: End-to-end testing with Playwright

This chapter is different: you get the setup and the concepts, then a precise spec for one test to write yourself. A solution is at the end, folded away; try without it first.

### Core concept: where end-to-end tests fit

Your Vitest tests render one component in jsdom, a fake DOM with no layout, no real events and no real network. **End-to-end (e2e) tests** drive a real browser through the real app, the way a user does. They catch what unit tests can't: routing, the proxy, a third-party widget that renders differently than you thought, CSS that hides a button. They are slower and harder to debug, so you write few of them, for the flows that matter most. That's the **testing pyramid**: many unit tests, some integration tests, a few e2e tests.

Playwright is the standard tool for this now (Cypress is the main alternative). Its key ideas:

- **Locators** find elements the way a user does, by role and accessible name, rather than by CSS class: `page.getByRole('button', { name: 'Save' })`, `page.getByPlaceholder('Search')`, `page.getByText('茶')`. Classes like `.dx-data-row` belong to the library and can change in any update; roles and labels are part of what the user sees. Use `locator.filter({ hasText: '茶' })` to narrow a list down.
- **Auto-waiting:** every action (`click`, `fill`) waits until the element is visible, enabled and stable, and every web-first assertion (`await expect(locator).toHaveCount(2)`) retries until it passes or times out. You almost never need `waitForTimeout`; if you do, something is wrong.
- **Isolation:** each test gets a fresh **browser context**, a clean profile with no cookies or storage, so tests don't leak into each other.
- **Network control:** `page.route('**/api/words*', route => route.fulfill({ json: [...] }))` intercepts a request in the browser and answers it, so the test doesn't need the backend. `page.waitForRequest(...)` lets you assert that a request was really sent.

**Mocked API or real backend?** With `page.route`, the test is fast, needs no database and controls the data exactly, but it doesn't prove the frontend and backend agree. Against the real backend, it proves the whole stack works, but you have to manage test data (seed it, and clean up what tests create). Many teams do both: mostly mocked e2e tests, plus a few full-stack "smoke" tests.

### Setup

1. In `frontend/`:

   ```bash
   npm init playwright@latest
   ```

   Answer: TypeScript, tests in `e2e`, no GitHub Actions workflow, and yes to installing the browsers. It creates `playwright.config.ts` and an example test in `e2e/`, which you can delete.

2. In `playwright.config.ts`, set the base URL and let Playwright start the dev server:

   ```ts
   use: {
     baseURL: 'http://localhost:4200',
     trace: 'on-first-retry',
   },
   webServer: {
     command: 'npm start',
     url: 'http://localhost:4200',
     reuseExistingServer: !process.env.CI,
   },
   ```

   To keep things fast while you work, comment out the `firefox` and `webkit` projects and keep `chromium`.

3. Add a script to `package.json`: `"e2e": "playwright test"`. The unit tests only look in `src/`, so Vitest won't pick up the `e2e/` folder.

Useful commands:

```bash
npx playwright test --ui           # watch mode with a timeline of every step
npx playwright codegen localhost:4200   # click around, and it writes locators for you
npx playwright show-report         # the HTML report, with traces of failed tests
```

### Your task: test deleting a word from the grid

Write `e2e/word-list.spec.ts` with one test, **"deletes a word from the grid"**, against a **mocked API** (the backend doesn't need to run):

1. **Arrange:** mock `GET /api/words` to return two words, 茶 (id 2, chá, tea) and 水 (id 11, shuǐ, water). Mock `DELETE /api/words/2` to answer `204`. Any other request to `/api` should fail the test, so that a typo in a URL can't pass silently.
2. **Act:** open `/words`, then click "Delete" in the row of 茶 and confirm in the DevExtreme dialog.
3. **Assert:**
   - before deleting, the grid shows two data rows;
   - a `DELETE` request was sent to `/api/words/2`, and only that one;
   - after deleting, the row of 茶 is gone, the row of 水 is still there, and the summary reads "1 words".

Constraints:

- Use role, text or placeholder locators. Avoid DevExtreme's CSS classes except where there's no alternative, and say in a comment why.
- No `waitForTimeout`.
- The grid reloads after a delete. Your mock must return the right data on that second `GET`, so it needs some state.

Hints, if you're stuck:

- Use `codegen` or the UI mode's locator picker to see what roles DevExtreme gives the grid, its rows, the Delete link and the dialog buttons.
- Start `waitForRequest` **before** the click that triggers the request, then `await` it afterwards. Otherwise the request can happen before you start listening.
- `route.request().method()` tells you whether a matched request is a `GET` or a `DELETE`.

Bonus, if you have time:

- **Search:** typing "tea" in the search box sends `GET /api/words?q=tea`. Assert on the query parameter with `new URL(request.url()).searchParams`.
- **Unsaved changes guard:** on `/words/new`, type a hanzi and click "Words". The guard uses the browser's native `confirm()`: handle it with `page.once('dialog', d => d.dismiss())` and check you stay on the form, then accept it and check you've left.

### Check

```bash
npm run e2e        # green, with the backend stopped
```

Then break the app on purpose to make sure the test can fail: in `word.service.ts`, change the delete URL to `/api/word/${id}`. The test must go red with a clear message. Undo the change.

### Quiz 13

1. Why prefer `getByRole` to CSS selectors? When is a `data-testid` the right choice?
2. What is auto-waiting, and why does it make `waitForTimeout` an anti-pattern?
3. Mocked API vs real backend in e2e tests: one advantage and one risk of each. How would you seed and clean up data for a full-stack test?
4. Why must `waitForRequest` start before the click?
5. A test passes locally and fails in CI once in ten runs. How do you investigate? What does the trace show you?
6. Where does an e2e test sit in the testing pyramid, and which flows of HuaYuan would you cover with one?

<details>
<summary>A solution</summary>

```ts
import { expect, test } from '@playwright/test';

type Word = { id: number; hanzi: string; pinyin: string; meaning: string };

test('deletes a word from the grid', async ({ page }) => {
  let words: Word[] = [
    { id: 2, hanzi: '茶', pinyin: 'chá', meaning: 'tea' },
    { id: 11, hanzi: '水', pinyin: 'shuǐ', meaning: 'water' },
  ];
  const unexpected: string[] = [];
  let deleteCount = 0;

  // Playwright tries routes in reverse order of registration, so this catch-all runs last.
  await page.route('**/api/**', (route) => {
    unexpected.push(`${route.request().method()} ${route.request().url()}`);
    return route.abort();
  });
  await page.route('**/api/words', (route) =>
    route.request().method() === 'GET' ? route.fulfill({ json: words }) : route.fallback(),
  );
  await page.route('**/api/words/2', (route) => {
    if (route.request().method() !== 'DELETE') return route.fallback();
    deleteCount++;
    words = words.filter((w) => w.id !== 2); // the grid's reload must see the change
    return route.fulfill({ status: 204 });
  });

  await page.goto('/words');

  // Filtering on the hanzi keeps only data rows, not the header or summary rows.
  const dataRows = page.getByRole('row').filter({ hasText: /茶|水/ });
  const teaRow = page.getByRole('row').filter({ hasText: '茶' });
  await expect(dataRows).toHaveCount(2);

  const deleteRequest = page.waitForRequest((r) => r.method() === 'DELETE');
  // Check the role with codegen: depending on the version, DevExtreme renders the Delete
  // action as a link or as a button.
  await teaRow.getByRole('link', { name: 'Delete' }).click();
  await page.getByRole('button', { name: 'Yes' }).click();

  expect(new URL((await deleteRequest).url()).pathname).toBe('/api/words/2');
  await expect(teaRow).toHaveCount(0);
  await expect(dataRows).toHaveCount(1);
  await expect(page.getByText('1 words')).toBeVisible();
  expect(deleteCount).toBe(1);
  expect(unexpected).toEqual([]);
});
```

Things worth saying about it in an interview: the mock holds state, so the reload after the delete sees the change; the catch-all turns an unknown request into a failure instead of a hang; `waitForRequest` starts before the click; and every assertion on the page is a retrying `await expect(...)`, so there is no sleep anywhere.

</details>
