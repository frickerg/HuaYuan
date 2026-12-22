## Kapitel 11: Interview-Vorbereitung

*Folge 11: Audienz beim Kaiser*

**Was bisher geschah:** Zwei Paläste wurden gebaut, verbunden und geprüft. Zehn Verhöre haben geklärt, warum alles funktioniert. Nun ruft der Kaiser, der in anderen Reichen «Interviewer» heisst.

Die Nacht vor der Audienz. Lin Yu geht auf und ab. «Dependency Injection ist, wenn... also, der Container...»

«Noch einmal», sagt Chun aus dem Dunkeln.

«Es ist mitten in der Nacht!»

«Der Kaiser wird nicht fragen, ob es Nacht ist.»

**In dieser Folge:** Kein neuer Code. Jetzt wird geübt, all das unter Zeitdruck zu erklären und umzusetzen.

### Chuns Übung: eine Minute pro Antwort

Jeder Punkt wird laut und in weniger als einer Minute erklärt. Wirklich laut, denn im Kopf klingt alles schlüssig. Drei Punkte pro Tag bringen mehr als alle auf einmal. Wo die Erklärung ins Stocken gerät, lohnt sich ein zweiter Blick ins angegebene Kapitel. Chun merkt es ohnehin.

**Fragen aus dem Frühlingspalast: Spring**

- Was passiert zwischen `main()` und «Tomcat started on port 8080»? *(Kapitel 1)*
- Welchen Weg nimmt ein HTTP-Request: Filter Chain → `DispatcherServlet` → Controller → `HttpMessageConverter` → Response? *(Kapitel 2)*
- Lebenszyklus und Scopes von Beans *(Kapitel 1)*, und wie die Proxies hinter `@Transactional` funktionieren *(Kapitel 4)*.
- Das N+1-Problem und seine Lösungen. *(Kapitel 4)*
- Wie kommt Authentifizierung in die App? Spring Security, Filter Chain, Sessions oder JWT. *(Nicht Teil des Tutorials, zum Nachlesen.)*

**Fragen aus dem Spiegelpalast: Angular**

- Die Geschichte der Change Detection: zone.js → `OnPush` → Signals und zoneless. *(Kapitel 6)*
- `signal`, `computed`, `effect`, `linkedSignal`, `resource`/`httpResource`: je ein Satz. *(Kapitel 6 und 8; `linkedSignal` und `resource` zum Nachlesen)*
- Smart (Container) und Presentational Components. *(Kapitel 6)*
- Die Flattening-Operatoren von RxJS, und wann ein Unsubscribe nötig ist. *(Kapitel 7)*
- `@defer`: Was wird damit lazy geladen, und welche Trigger gibt es? *(ebenfalls zum Nachlesen)*

### Schlachtplan für eine Full-Stack-Aufgabe in 2 Stunden

Im Morgengrauen rollt Chun eine Karte aus. Sechs Etappen, zwei Stunden, kein Umweg.

| Zeit | Was | Wie |
|------|-----|-----|
| 5 min | **Lesen und fragen** | Anforderungen laut klären und Annahmen aufschreiben. |
| 40 min | **Zuerst das Backend** | Entity → Flyway-Migration → Repository → Service → Controller → Error Handler. Mit `curl` testen. |
| 15 min | **Zwei gezielte Tests** | Ein `@WebMvcTest` für den Controller, ein Unit-Test für den Service. |
| 40 min | **Frontend** | Service → Listenseite → Formular → Routen. Mit Proxy. |
| 10 min | **Feinschliff** | Lade-, Fehler- und Leerzustände. |
| 10 min | **README** | Wie wird die App gestartet, und was käme mit mehr Zeit als Nächstes? |

Es ist dieselbe Reihenfolge wie in dieser Geschichte, der Feldzug wurde also schon einmal gewonnen.

Nach jeder Etappe folgt ein Commit mit klarer Message, denn der Kaiser liest auch die Chronik, also die History.

### Vor dem Thron

«Und was», fragt die Stimme hinter dem Perlenvorhang, «habt Ihr vorzuweisen?» Lin Yu hebt den Kopf.

Wenn alles läuft, ist Folgendes entstanden:

- eine Spring Boot API mit Schichten, Validierung, `ProblemDetail`-Fehlern, JPA, Flyway und Tests auf drei Ebenen,
- eine Angular-App mit Standalone Components, Signals, Lazy Routes, einem typisierten Formular, einem Guard, einem Interceptor und Tests.

Das ist das Fundament für HuaYuan. Hinter dem Vorhang bleibt es lange still. Dann, leise: «Gebt ihr einen Titel.»

---

**Vorschau:** Der Palast feiert, und niemand bemerkt den neuen Erlass am Tor. Diesmal trägt er das kaiserliche Siegel, eine Fälschung von Meisterhand: *Das Wort mit der Nummer 2 ist aus dem Reich zu löschen.* Zwei Bonusfolgen entscheiden über Chas Schicksal, die erste beginnt mit einer fremden Karawane. Weiter mit [Folge 12: Eine Component Library mit DevExtreme](12-a-component-library-with-devextreme.md). Nach dem Finale übernimmt der Bauplan in [TODO.md](../TODO.md).
