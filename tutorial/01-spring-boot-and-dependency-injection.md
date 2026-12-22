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

**Four words that are easy to mix up.** Each answers a *different* question:

| Word | The question it answers | Short answer |
|---|---|---|
| **Bean** | *What* does Spring manage? | Any object the container created and keeps. `GreetingService` and `HelloController` are beans; a `String` you build in a method is not. |
| **Dependency injection** | *How* does a class get the objects it needs? | They are handed in from outside (usually through the constructor) instead of the class calling `new` itself. |
| **Inversion of Control** | *Who* is in charge? | The framework, not your code. It creates the objects, wires them, and calls your code when needed. |
| **Singleton scope** | *How many* instances exist? | One per bean, shared by everyone. This is a separate choice: DI would work the same way with a fresh instance for each class that asks. |

IoC is the general principle; DI is the most visible example of it. Another example you'll meet in chapter 2: you never call `hello(...)` yourself. Spring calls it when a request arrives. That's control inverted too ("don't call us, we'll call you").

So "passing one object around without creating it many times" describes two ideas at once: *handing it in* is DI, *only one exists* is singleton scope. Keep them apart.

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

### Core concept: constructor injection vs field injection

Spring can inject in two common ways. **Field injection** puts `@Autowired` on a field:

```java
@RestController
public class HelloController {

	@Autowired
	private GreetingService greetingService; // Spring sets this after the object is built
}
```

**Constructor injection** is what this tutorial uses:

```java
@RestController
public class HelloController {

	private final GreetingService greetingService;

	public HelloController(GreetingService greetingService) {
		this.greetingService = greetingService;
	}
}
```

Field injection is *shorter*, which is why it's tempting. Constructor injection wins anyway:

| | Field injection | Constructor injection |
|---|---|---|
| **`final` fields** | impossible: Java requires a `final` field to be set in the constructor, and Spring sets this one *later* | yes: the field can never be reassigned or left empty |
| **Tests without Spring** | `new HelloController()` gives an object whose field is `null`; you need Spring or reflection to fill it | `new HelloController(new FakeGreetingService())`: plain Java, no container, fast |
| **Seeing the dependencies** | hidden among the fields | the constructor is the list of everything the class needs. A constructor with 8 parameters is a visible warning that the class does too much |
| **Missing dependency** | the object can exist half-built, with a `null` field that fails later | the object can't be created without its dependencies |

In TypeScript terms: constructor injection is like a function that takes all its inputs as parameters; field injection is like a function that reads globals someone promised to set.

### Core concept: `@Component` vs `@Bean`

Both produce a bean. The difference is **where the annotation goes**, and that depends on whether you can edit the class.

**`@Component` (or `@Service` etc.) goes on a class you wrote.** Component scanning finds the class and Spring calls its constructor.

**`@Bean` goes on a method**, inside a `@Configuration` class, for objects whose class you *can't* annotate: it comes from the JDK or a library. You write the code that builds the object; Spring calls the method once and keeps what it returns as a bean.

```java
package io.mugen.huayuan.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

	@Bean
	public Clock clock() { // java.time.Clock is in the JDK: you can't add @Component to it
		return Clock.systemDefaultZone();
	}
}
```

Any bean can now ask for a `Clock` in its constructor, exactly as it asks for `GreetingService`. (This is useful later: the SRS needs "now" to decide which cards are due, and a test can pass a fixed `Clock` instead.)

```
@Component / @Service                     @Bean
──────────────────────                    ─────────────────────────────
on: your own class                        on: a method in a @Configuration class
found by: component scanning              found by: Spring calling the method
built by: Spring calls the constructor    built by: your code in the method
use for: services, controllers, ...       use for: JDK / library classes, or objects
                                          that need custom setup code
```

`@Bean` methods are also the natural place when building the object takes more than a constructor call: reading several properties, choosing an implementation, setting options on a library client.

### Core concept: bean scopes, and why singletons must not hold state

A bean's **scope** says how many instances Spring creates and how long each lives:

| Scope | Instances | Set with |
|---|---|---|
| **singleton** (default) | one for the whole application | nothing |
| **prototype** | a new one every time the bean is injected or requested | `@Scope("prototype")` |
| **request** | one per HTTP request | `@RequestScope` |
| **session** | one per user's HTTP session | `@SessionScope` |

You'll use singleton almost always; this app needs nothing else.

**Why a singleton must not keep per-request data in its fields.** Tomcat handles requests on many threads at once, and they all use the *same* instance. Imagine this (wrong) version of `GreetingService`:

```java
@Service
public class GreetingService {

	private String currentName; // ❌ one field, shared by every request

	public String greet(String name) {
		this.currentName = name;
		// ... a few microseconds pass ...
		return "Hello, " + currentName + "!";
	}
}
```

```
time ──────────────────────────────────────────────────────────────►
thread A:  currentName = "Anna" ............ return "Hello, " + currentName  →  "Hello, Ben!" ❌
thread B:            currentName = "Ben" ... return "Hello, " + currentName  →  "Hello, Ben!"
```

User B's write lands between A's write and A's read, so Anna is greeted as Ben. With real data (whose cards are due, whose answer is being graded), this mixes up users. The rule: a singleton's fields hold only **things that don't change per request** (other beans, configuration like `greeting`), ideally `final`. Per-request data lives in method parameters and local variables, which each thread has its own copy of.

### Core concept: when two beans match one type

Injection is **by type**: `HelloController(GreetingService s)` means "give me the bean whose type is `GreetingService`". That's simple when there's exactly one. Now suppose you introduce an interface with two implementations:

```java
public interface Greeter { String greet(String name); }

@Service public class EnglishGreeter implements Greeter { ... } // "Hello, Anna!"
@Service public class ChineseGreeter implements Greeter { ... } // "你好, Anna!"

@RestController
public class HelloController {
	public HelloController(Greeter greeter) { ... } // which one?
}
```

Spring refuses to guess. **The app fails at startup** with:

```
Parameter 0 of constructor in io.mugen.huayuan.hello.HelloController required a single bean, but 2 were found:
	- chineseGreeter: defined in file [.../ChineseGreeter.class]
	- englishGreeter: defined in file [.../EnglishGreeter.class]
```

Failing at startup is a feature: you learn about the ambiguity immediately, not when the first request arrives. Ways to fix it:

1. **`@Primary`** on one implementation: "use this one unless told otherwise".

   ```java
   @Primary
   @Service public class EnglishGreeter implements Greeter { ... }
   ```

2. **`@Qualifier`** on the injection point: choose by **bean name**. A bean's default name is its class name with a lowercase first letter (`chineseGreeter`).

   ```java
   public HelloController(@Qualifier("chineseGreeter") Greeter greeter) { ... }
   ```

3. **Ask for all of them**: `List<Greeter> greeters` receives every implementation. Useful when you really want each one, for example a list of validation rules to run in turn.

`@Primary` sets a default for the whole app; `@Qualifier` picks one at a single injection point and wins over `@Primary`.

*Side note:* if the constructor parameter happens to be named like a bean (`Greeter chineseGreeter`), Spring uses that name as a tie-breaker and the error disappears. That works, but it's fragile (renaming a variable changes behaviour), so prefer an explicit `@Primary` or `@Qualifier`.

### Core concept: auto-configuration

`HuaYuanApplication` has one annotation, `@SpringBootApplication`, which combines three:

- `@ComponentScan`: scan this package (`io.mugen.huayuan`) **and its sub-packages** for components. A class outside that package tree is never found.
- `@Configuration`: this class may declare `@Bean` methods.
- `@EnableAutoConfiguration`: turn on Spring Boot's defaults.

It isn't a wrapper around your classes: it's just these three annotations combined into one, on one class. The class's **package** matters, because that's where scanning starts:

```
io.mugen.huayuan                     ← HuaYuanApplication lives here: scanning starts here
├── HuaYuanApplication
├── hello
│   ├── GreetingService              ✅ found (sub-package)
│   └── HelloController              ✅ found
└── words
    └── WordService                  ✅ found
io.mugen.tools
└── PinyinHelper (@Component)        ❌ never scanned: not a bean
```

A class outside the tree causes no error by itself: Spring simply never sees it, so it never becomes a bean. The error comes when another bean asks for it in its constructor. Startup then fails with:

```
Parameter 0 of constructor in io.mugen.huayuan.hello.HelloController
required a bean of type 'io.mugen.tools.PinyinHelper' that could not be found.
```

You can still *import* and `new` that class like any Java class; it just isn't managed or injected. This is also why the `package` line must match the folder: a `GreetingService` that declares the wrong package ends up somewhere other than you think.

**Auto-configuration** is how Boot sets things up without your help. It's a large set of conditional configurations, each with a rule such as "if Tomcat is on the classpath and nobody has defined a web server yet, create one" or "if a database driver is on the classpath, create a connection pool". Adding a dependency to `build.gradle` is therefore what switches a feature on. If you define your own bean of the same type, Boot backs off and uses yours.

```
on the classpath (build.gradle)     auto-configuration rule              result
spring-boot-starter-webmvc     ──►  "Tomcat here, no server defined?" ──► Tomcat on :8080
a database driver (H2)         ──►  "driver here, no pool defined?"   ──► a connection pool
your own @Bean of that type    ──►  "a bean already exists"           ──► Boot backs off
```

So Boot decides **whether** to configure something from two facts: what's on the classpath, and which beans already exist. You have two levers to change the result, and they do different things:

| Lever | What it does | Example |
|---|---|---|
| **Properties** (`application.properties`) | *tune* the bean Boot creates. Boot still builds it, with your settings | `server.port=9090` keeps Boot's Tomcat, on another port |
| **Your own bean** (`@Bean` or `@Component`) | *replace* Boot's bean. Its rule sees one exists and skips | your own `ObjectMapper` bean replaces Boot's Jackson setup |

And to turn a feature off entirely, remove its dependency from `build.gradle`: without the library on the classpath, the rule never fires.

To see what Boot decided, start the app with `--debug` (`./gradlew bootRun --args='--debug'`). The log then prints a *condition evaluation report*: each auto-configuration, whether it matched, and why.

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
- Dependency injection is an initialized object passed from outside
- Inversion of Control is when the Components are not in charge of themselves. In Spring it means the Framework is in charge of initializing
2. Why is constructor injection preferred over field injection (`@Autowired` on a field)? Give at least two reasons.
- The constructor is clearly passed on in the code and has the option to initialize itself. Also seeing the constructor means more control over the object.
- Less boilerplate and Spring magic
3. What does `@SpringBootApplication` do? What happens to a class placed *outside* its package?
- It puts all Components into a Wrapper. Putting it outside would not allow me to access the other classes
4. How does auto-configuration decide what to configure? How do you override it?
- What is configured in application.properties overwrites the spring boot defaults
5. `@Component` vs `@Bean`: when do you use which?
- Component is on Class level, Beans can be used on Method level where it keeps the return value as Instance
6. What is the default scope of a bean? Name another scope. Why must a singleton service avoid mutable fields?
- Default scope is the entire spring context (so the whole application)
- Singleton should not be mutable because that makes testing harder and can bring instability
7. Two beans implement the same interface. What happens when you inject the interface, and what are two ways to fix it?
- This wouldn't work because Spring is looking for an unique identifier
- Fixable by using @Primary on the default or @Qualifier to give an unique name

---

