# Spring Boot + Angular: das Tutorial

Am Ende dieses Tutorials steht eine kleine Vokabel-App: hinten eine REST API für chinesische Wörter, vorne eine Angular-Oberfläche zum Auflisten, Suchen, Ansehen, Hinzufügen und Löschen. Unterwegs werden die Kernkonzepte von Spring Boot und modernem Angular aufgefrischt. Vorausgesetzt sind Kenntnisse in TypeScript und React. Wo ein Vergleich hilft, wird er gezogen.

Erzählt wird das Ganze wie eine Serie. In jeder Folge stösst die App auf ein neues Problem, das passende Konzept wird vorgestellt, und danach wird gebaut. Fast durch die ganze Staffel zieht sich eine Nebenfigur: das Wort 茶 (chá, Tee).

In den ersten zehn Kapiteln entsteht die App. Kapitel 11 widmet sich der Vorbereitung auf das Interview. Zwei Bonusfolgen ergänzen eine Component Library und End-to-End-Tests. Das Ergebnis bildet das Fundament für HuaYuan (话园), eine Spaced-Repetition-App für Chinesisch (siehe [TODO.md](../TODO.md)).

## So funktioniert das Tutorial

1. **Eine Folge nach der anderen.** Den Code am besten selbst abtippen statt kopieren, so bleibt er im Gedächtnis.
2. **Am Ende den Check ausführen.** Er zeigt, ob wirklich alles läuft.
3. **Das Quiz beantworten**, laut oder schriftlich, und die Antworten danach mit Claude besprechen. Die Fragen haben Interview-Niveau. Wer eine Antwort in zwei Sätzen erklären kann, hat den Stoff verstanden.
4. **Den Fortschritt festhalten**, in [PROGRESS.md](PROGRESS.md).

**Wenn der Kopf voll ist:** Jeder Abschnitt mit eigener Überschrift eignet sich als Pausenpunkt. Der kurze Rückblick am Anfang jeder Folge erleichtert den Wiedereinstieg. Und wem die Theorie zu lang wird, der kann mit den Schritten beginnen und den Rest später nachlesen.

## Befehle für jeden Tag

```bash
cd backend  && ./gradlew bootRun    # API auf http://localhost:8080
cd frontend && npm start            # UI auf http://localhost:4200
cd backend  && ./gradlew test
cd frontend && npm test
```

## Der Staffelplan

| Teil | Kapitel | Inhalt |
|------|---------|---------------|
| Backend | [1. Spring Boot und Dependency Injection](01-spring-boot-and-dependency-injection.md) | Starter, Auto-Configuration, Beans, Injection, `@Bean`, Scopes, `@Primary`/`@Qualifier`, Konfiguration |
| | [2. Eine REST API](02-a-rest-api.md) | Controller, DTOs als Records, HTTP-Verben und Statuscodes |
| | [3. Validierung und Fehlerbehandlung](03-validation-and-error-handling.md) | Bean Validation, `@RestControllerAdvice`, `ProblemDetail` |
| | [4. Persistenz mit JPA und Flyway](04-persistence-with-jpa-and-flyway.md) | JPA-Entities, Spring Data, Flyway, Transaktionen |
| | [5. Das Backend testen](05-testing-the-backend.md) | Unit-Tests, `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest` |
| Frontend | [6. Components und Signals](06-components-and-signals.md) | Standalone Components, Signals, `@if`/`@for`, Inputs und Outputs |
| | [7. Services, Dependency Injection und HTTP](07-services-dependency-injection-and-http.md) | `inject()`, `HttpClient`, der Dev-Proxy, Interceptors, RxJS |
| | [8. Routing](08-routing.md) | Lazy Routes, Routenparameter als Inputs, `httpResource` |
| | [9. Formulare](09-forms.md) | typisierte Reactive Forms, Validierung, Serverfehler, Guards |
| | [10. Das Frontend testen](10-testing-the-frontend.md) | Vitest, `TestBed`, `HttpTestingController` |
| | [11. Interview-Vorbereitung](11-interview-prep.md) | eine Checkliste und ein Schlachtplan für eine Aufgabe mit Zeitlimit |
| Bonusfolgen | [12. Eine Component Library mit DevExtreme](12-a-component-library-with-devextreme.md) | Wrapper Components, `CustomStore`, `ControlValueAccessor` |
| | [13. End-to-End-Tests mit Playwright](13-end-to-end-testing-with-playwright.md) | E2E-Tests, Locators, Auto-Waiting, die API mocken (mit einem Test als eigener Aufgabe) |

## Die Bühne

Während der Entwicklung laufen zwei Programme nebeneinander:

```
Browser ──► Angular Dev-Server (:4200) ──/api/*──► Spring-Boot-App (:8080) ──► Datenbank
            liefert die UI, leitet /api weiter     JSON REST API
```

- **Angular** ist eine Single-Page-App, wie man sie von React kennt: Der Browser lädt das JavaScript einmal, danach zeichnet dieser Code jede Seite und ruft die API auf.
- **Spring Boot** ist der Server, vergleichbar mit einer Express- oder NestJS-App, nur in Java: Er nimmt HTTP-Requests entgegen, führt den eigenen Code aus, spricht mit der Datenbank und antwortet mit JSON.
- Die beiden verständigen sich ausschliesslich über HTTP und JSON. Keiner weiss, wie der andere gebaut ist.

## Ein kleines Wörterbuch

Vieles ist aus der TypeScript-Welt bekannt und trägt hier nur einen anderen Namen:

| Bekannt als | Heisst hier |
|---------------|---------------|
| `package.json` + `npm`-Scripts | `build.gradle` + `./gradlew` (Backend) |
| Express- oder NestJS-Routen | Spring `@RestController` |
| Prisma oder TypeORM | Spring Data JPA + Hibernate |
| zod oder class-validator | Bean Validation (`@NotBlank`, `@Size`) |
| Jest oder Vitest, `jest.fn()` / `vi.fn()` | JUnit + AssertJ (Assertions) + Mockito (Mocks) |
| React Components, `useState`, `useMemo` | Angular Components, `signal`, `computed` |
| React Router | Angular Router |
| react-hook-form | Angular Reactive Forms |

Diese Paare sind Eselsbrücken, keine exakten Entsprechungen. Wo der Unterschied wichtig wird, kommt er zur Sprache.

---

**Los geht's:** [Kapitel 1: Spring Boot und Dependency Injection](01-spring-boot-and-dependency-injection.md)
