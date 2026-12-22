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

That's the foundation for HuaYuan. Chapters 12 and 13 go further, with a component library and end-to-end tests; after them, the next steps are in [TODO.md](../TODO.md).

---

