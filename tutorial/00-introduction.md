# Der Garten der Worte: ein Drama in dreizehn Folgen

*Ein Tutorial für Spring Boot und Angular*

Regen fällt auf die Dächer des Palastes HuaYuan. Im Archiv brennt noch Licht. Eine Hand streicht über ein Register, findet die Zeile Nummer 2 und hält inne. Dort steht nur ein einziges Zeichen: 茶.

«Dieses Mädchen», sagt der Kanzler leise, «hat es nie gegeben.»

Dann erlischt die Lampe.

## Worum es geht

Hinter der Palastgeschichte steckt ein vollständiges Tutorial. Am Ende steht eine kleine Vokabel-App: hinten eine REST API für chinesische Wörter, vorne eine Angular-Oberfläche zum Auflisten, Suchen, Ansehen, Hinzufügen und Löschen. Unterwegs werden die Kernkonzepte von Spring Boot und modernem Angular aufgefrischt. Vorausgesetzt sind Kenntnisse in TypeScript und React.

Jedes Kapitel ist eine Folge. In den ersten zehn entsteht die App, die elfte führt zur grossen Audienz, dem Interview. Die letzten beiden bringen eine Component Library, End-to-End-Tests und die Antwort auf die Frage, was mit 茶 geschieht. Das Ergebnis bildet das Fundament für HuaYuan (话园), eine Spaced-Repetition-App für Chinesisch (siehe [TODO.md](../TODO.md)).

## Die Figuren

| Figur | Im Palast | In der Technik |
|---|---|---|
| **Lin Yu** (林语) | Handwerkerin aus dem fernen Land React, die eines Morgens in einem fremden Palast erwacht | Ihre Erinnerungen sind die Vergleiche mit React und TypeScript |
| **Cha** (茶) | ein Mädchen ohne Vergangenheit, das eines Nachts am Tor steht | das Wort «Tee» in der Datenbank |
| **Shui** (水) | der Verbannte, den Cha nicht vergessen kann | das Wort «Wasser» |
| **Oberhofmeisterin Chun** (春) | Herrin des Frühlingspalastes. Sie ernennt jeden Diener selbst | Spring und sein Container |
| **Prinz An** (安) | Herr des Spiegelpalastes am anderen Ufer | Angular |
| **Meister Flyway** | der unbestechliche Chronist | die Datenbankmigrationen |
| **Kanzler Wu** (无, «nichts») | ein leiser Mann mit grossem Einfluss | `null` und alles, was daraus folgt |

## Die Regeln des Hauses

1. **Eine Folge nach der anderen.** Den Code am besten selbst abtippen statt kopieren, so bleibt er im Gedächtnis.
2. **Am Ende den Check ausführen.** Er zeigt, ob wirklich alles läuft.
3. **Das Quiz beantworten**, laut oder schriftlich, und die Antworten danach mit Claude besprechen. Die Fragen haben Interview-Niveau. Wer eine Antwort in zwei Sätzen erklären kann, hat den Stoff verstanden.
4. **Den Fortschritt festhalten**, in [PROGRESS.md](PROGRESS.md).

**Wenn der Kopf voll ist:** Jeder Abschnitt mit eigener Überschrift eignet sich als Pausenpunkt. Der Rückblick am Anfang jeder Folge erleichtert den Wiedereinstieg. Wem die Theorie zu lang wird, der kann mit den Schritten beginnen und den Rest später nachlesen.

**Drama und Technik auseinanderhalten:** Die Szenen liefern die Bilder, die Erklärungen darunter gelten wörtlich. Im Interview zählt der Fachbegriff, nicht der Palasttratsch.

## Die täglichen Beschwörungsformeln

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

## Zwei Paläste, ein Fluss

Zwei Paläste liegen sich an einem Fluss gegenüber. Im einen wird alles aufbewahrt, im anderen wird alles gezeigt. Während der Entwicklung sind es zwei Programme, die nebeneinander laufen:

```
Browser ──► Angular Dev-Server (:4200) ──/api/*──► Spring-Boot-App (:8080) ──► Datenbank
            liefert die UI, leitet /api weiter     JSON REST API
```

- **Angular** ist eine Single-Page-App, wie man sie von React kennt: Der Browser lädt das JavaScript einmal, danach zeichnet dieser Code jede Seite und ruft die API auf.
- **Spring Boot** ist der Server, vergleichbar mit einer Express- oder NestJS-App, nur in Java: Er nimmt HTTP-Requests entgegen, führt den eigenen Code aus, spricht mit der Datenbank und antwortet mit JSON.
- Die beiden verständigen sich ausschliesslich über HTTP und JSON. Keiner weiss, wie der andere gebaut ist. Gesehen haben sie sich nie, sie kennen nur ihre Briefe.

## Erinnerungen an ein früheres Leben

Vieles kommt Lin Yu seltsam vertraut vor. In ihrem früheren Leben trug es nur andere Namen:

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

**Der Vorhang hebt sich:** [Folge 1: Spring Boot und Dependency Injection](01-spring-boot-and-dependency-injection.md)
