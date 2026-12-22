## Kapitel 11: Interview-Vorbereitung

**Was bisher geschah:** Eine komplette Full-Stack-App ist entstanden, und zehn Quizrunden haben geklärt, warum sie funktioniert.

**In dieser Folge:** Kein neuer Code. Jetzt wird geübt, all das unter Zeitdruck zu erklären und umzusetzen.

### Die Eine-Minute-Übung

Jeder Punkt wird laut und in weniger als einer Minute erklärt. Wirklich laut, denn im Kopf klingt alles schlüssig. Drei Punkte pro Tag bringen mehr als alle auf einmal. Wo die Erklärung ins Stocken gerät, lohnt sich ein zweiter Blick ins angegebene Kapitel.

**Spring**

- Was passiert zwischen `main()` und «Tomcat started on port 8080»? *(Kapitel 1)*
- Welchen Weg nimmt ein HTTP-Request: Filter Chain → `DispatcherServlet` → Controller → `HttpMessageConverter` → Response? *(Kapitel 2)*
- Lebenszyklus und Scopes von Beans *(Kapitel 1)*, und wie die Proxies hinter `@Transactional` funktionieren *(Kapitel 4)*.
- Das N+1-Problem und seine Lösungen. *(Kapitel 4)*
- Wie kommt Authentifizierung in die App? Spring Security, Filter Chain, Sessions oder JWT. *(Nicht Teil des Tutorials, zum Nachlesen.)*

**Angular**

- Die Geschichte der Change Detection: zone.js → `OnPush` → Signals und zoneless. *(Kapitel 6)*
- `signal`, `computed`, `effect`, `linkedSignal`, `resource`/`httpResource`: je ein Satz. *(Kapitel 6 und 8; `linkedSignal` und `resource` zum Nachlesen)*
- Smart (Container) und Presentational Components. *(Kapitel 6)*
- Die Flattening-Operatoren von RxJS, und wann ein Unsubscribe nötig ist. *(Kapitel 7)*
- `@defer`: Was wird damit lazy geladen, und welche Trigger gibt es? *(ebenfalls zum Nachlesen)*

### Schlachtplan für eine Full-Stack-Aufgabe in 2 Stunden

| Zeit | Was | Wie |
|------|-----|-----|
| 5 min | **Lesen und fragen** | Anforderungen laut klären und Annahmen aufschreiben. |
| 40 min | **Zuerst das Backend** | Entity → Flyway-Migration → Repository → Service → Controller → Error Handler. Mit `curl` testen. |
| 15 min | **Zwei gezielte Tests** | Ein `@WebMvcTest` für den Controller, ein Unit-Test für den Service. |
| 40 min | **Frontend** | Service → Listenseite → Formular → Routen. Mit Proxy. |
| 10 min | **Feinschliff** | Lade-, Fehler- und Leerzustände. |
| 10 min | **README** | Wie wird die App gestartet, und was käme mit mehr Zeit als Nächstes? |

Es ist dieselbe Reihenfolge wie in diesem Tutorial, sie wurde also schon einmal komplett durchgespielt.

Nach jedem Schritt folgt ein Commit mit klarer Message, denn im Interview wird auch die History gelesen.

### Schlusscheck

Wenn alles läuft, ist Folgendes entstanden:

- eine Spring Boot API mit Schichten, Validierung, `ProblemDetail`-Fehlern, JPA, Flyway und Tests auf drei Ebenen,
- eine Angular-App mit Standalone Components, Signals, Lazy Routes, einem typisierten Formular, einem Guard, einem Interceptor und Tests.

Das ist das Fundament für HuaYuan.

---

**Wie geht es weiter?** Die Hauptstaffel ist zu Ende. Es folgen zwei Bonusfolgen, die erste in [Kapitel 12](12-a-component-library-with-devextreme.md). Danach übernimmt der Bauplan in [TODO.md](../TODO.md).
