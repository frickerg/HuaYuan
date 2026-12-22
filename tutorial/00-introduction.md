# Spring Boot + Angular tutorial

A hands-on refresher of the core concepts of Spring Boot and modern Angular, for a developer with a TypeScript and React background. Each core concept is explained where you first meet it, in a **Core concept** section, with React or TypeScript comparisons where they help. Over 10 chapters you build a small vocabulary app: a REST API for Chinese words, and an Angular UI to list, search, view, add and delete them. Two shorter chapters then swap in a component library and add end-to-end tests. That app is the foundation for HuaYuan, a spaced-repetition app for Chinese (see [TODO.md](../TODO.md)).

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
| Backend | 1. Spring Boot and dependency injection | starters, auto-configuration, beans, injection, `@Bean`, scopes, `@Primary`/`@Qualifier`, configuration |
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

