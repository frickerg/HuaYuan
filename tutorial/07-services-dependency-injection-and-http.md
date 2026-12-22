## Kapitel 7: Services, Dependency Injection und HTTP

*Folge 7: Briefe über den Fluss*

**Was bisher geschah:** Zwei Paläste, ein Fluss. Im einen leben zehn Wörter, im anderen hängen zwei gemalte Bilder. Prinz An hat einen Brief geschrieben und wartet auf Antwort.

«Keine Antwort?», fragt Lin Yu.

«Sie verachtet mich.»

Lin Yu hebt den Brief vom Schreibtisch, versiegelt, adressiert, verstaubt. «Hoheit. Ihr habt nie `subscribe` aufgerufen.»

**In dieser Folge:** Die beiden Paläste finden zueinander. Dafür braucht es einen Boten (den Service), Briefe, die erst auf Verlangen reisen (Observables), und einen geheimen Weg über den Fluss (den Dev-Proxy).

### Kernkonzept: Dependency Injection, diesmal in Angular

Auch der Spiegelpalast hat eine Hofmeisterei, und sie arbeitet nach Chuns Prinzip aus Folge 1: Eine Klasse meldet an, was sie braucht, und das Framework liefert eine gemeinsame Instanz.

- **Ein Service** ist eine normale Klasse mit `@Injectable({ providedIn: 'root' })`. `root` bedeutet eine Instanz für die ganze App, ein Singleton wie eine Spring-Bean. Sie entsteht, sobald sie zum ersten Mal verlangt wird.
- **`inject(WordService)`** verlangt diese Instanz. Es ersetzt die Konstruktorparameter und funktioniert nur, während Angular das Objekt erzeugt, also in einem Feld-Initializer oder im Konstruktor. In einer später aufgerufenen Methode ist es zu spät.
- **Provider** melden Abhängigkeiten beim Injector an. `provideHttpClient()` in `app.config.ts` meldet den `HttpClient` an. Eine Component kann mit `providers: [WordService]` auch eine private Instanz erhalten, die sie mit ihren Children teilt.

```
Root-Injector ── ein WordService (providedIn: 'root'), HttpClient, Router
     ▲                    ▲
     │ inject()           │ inject()
  WordList             WordForm                  beide bekommen DENSELBEN WordService

Editor   providers: [WordService] ── ein privater WordService für diesen Teilbaum
  └─ Toolbar   inject() ──► findet zuerst die Instanz von Editor (Angular sucht nach oben)
```

In React entspräche das einem Context mit Provider ganz oben in der App. Nur muss dieser Provider nicht geschrieben werden, das erledigt `providedIn: 'root'`.

**Warum überhaupt Services?** Eine Component soll anzeigen und auf Eingaben reagieren. Daten holen, gemeinsamen State halten und Logik ausführen ist Aufgabe eines Service. So lässt sich der Code wiederverwenden und einzeln testen. Es ist dieselbe Arbeitsteilung wie zwischen Controller und Service in Spring.

### Kernkonzept: Observables, die Briefe, die niemand abschickt

In React schrieb Lin Yu Promises. `HttpClient` verschickt stattdessen **Observables** aus der Library RxJS. Es gibt drei Unterschiede:

| Promise | Observable |
|---------|-----------|
| beginnt, sobald es erzeugt ist | **lazy**: Bis jemand `.subscribe()` aufruft, passiert nichts |
| ein Wert | keiner, einer oder **viele Werte** im Lauf der Zeit |
| nicht abbrechbar | **abbrechbar**: Unsubscribe bricht den HTTP-Request ab |

Ein Promise ist ein Reiter, der schon unterwegs ist. Ein Observable ist ein versiegelter Brief auf dem Schreibtisch: Er reist erst mit `.subscribe(words => ...)`, und jedes weitere `subscribe` schickt einen neuen Reiter los.

`wordService.getAll()` allein schickt also **gar nichts** los. An diesem Missverständnis sind schon grosse Lieben gescheitert. Wenn in einer Angular-App ein Request partout nicht ankommt, fehlt meistens das `subscribe`.

HTTP-Observables liefern einen Wert und sind abgeschlossen, danach ist nichts mehr aufzuräumen. Langlebige, etwa ein Timer oder die Wertänderungen eines Formulars, müssen abbestellt werden. Sonst entsteht ein Memory Leak, wie bei einem `useEffect` ohne Cleanup-Funktion.

```
Promise      fetch(url)               ──► Request geht sofort raus ──► ein Wert, fertig

Observable   words$ = http.get(url)   noch nichts gesendet
             words$.subscribe(...)    ──► Request ──► Wert ──► fertig
             words$.subscribe(...)    ──► ein zweiter, eigener Request
             subscription.unsubscribe(), solange er läuft ──► Request abgebrochen
```

**Observables oder Signals?**

- **RxJS** ist für **Ereignisse im Lauf der Zeit**: Streams, warten, bis jemand zu Ende getippt hat, veraltete Requests abbrechen.
- **Signals** sind für **State, den das Template anzeigt**.
- `toSignal()` und `toObservable()` aus `@angular/core/rxjs-interop` wandeln das eine ins andere um.

### Kernkonzept: Die vier Boten von RxJS

**Operatoren** formen einen Stream in `.pipe(...)` um, wie Array-Methoden für Werte, die nach und nach eintreffen. Zuerst die einfachen:

- `map`, `filter`, `tap` (Nebenwirkung, Wert bleibt gleich), `catchError`.
- `debounceTime(300)` wartet, bis 300 ms lang nichts Neues kam. `distinctUntilChanged()` überspringt Wiederholungen.

Dann treten die vier «Flattening»-Operatoren vor, nach denen in Interviews besonders gern gefragt wird. Alle vier starten für jeden Wert ein neues Observable, etwa einen HTTP-Request. Sie unterscheiden sich nur darin, was passiert, wenn der nächste Wert eintrifft, *während der vorige Request noch läuft*. Vier Boten also, und ein ungeduldiger Prinz, der einen Brief nach dem anderen schreibt:

- `switchMap`, der **Wankelmütige**, bricht den alten Ritt ab und bringt nur den neuesten Brief. Geeignet für die Suche während des Tippens.
- `mergeMap`, der **Tollkühne**, schickt für jeden Brief sofort einen Reiter, alle **parallel**. Geeignet, wenn die Reihenfolge keine Rolle spielt.
- `concatMap`, der **Pflichtbewusste**, stellt die Briefe **in die Warteschlange** und bringt einen nach dem anderen. Geeignet, wenn die Reihenfolge zählt.
- `exhaustMap`, der **Sture**, **ignoriert** jeden weiteren Brief, bis er zurück ist. Geeignet für den Submit-Button, auf den ungeduldig mehrfach geklickt wird.

Dieselben drei Werte, jeder startet einen Request, der 6 Zeiteinheiten dauert:

```
Eingang      a───b───c──────────────
             0   4   8     14  18   (Zeit)

switchMap    a───x                  x = abgebrochen
                 b───x
                     c─────C        nur das letzte Ergebnis

mergeMap     a─────A
                 b─────B
                     c─────C        alle gleichzeitig

concatMap    a─────A
                 b·──────B          · = wartet
                     c···──────C    einer nach dem anderen

exhaustMap   a─────A
                 b                  ignoriert: a läuft noch
                     c─────C
```

### Kernkonzept: Interceptors, die Lauscher am Weg

Kein Brief verlässt den Palast ungelesen. Ein **Interceptor** ist eine Funktion, durch die jeder HTTP-Request läuft, auf dem Hinweg und auf dem Rückweg. Vergleichbar mit Express-Middleware oder einem axios-Interceptor. Typische Aufgaben: einen Auth-Header anhängen, loggen, Fehler an einer Stelle behandeln.

```
Request:   WordService ──► HttpClient ──► errorInterceptor ──► Netzwerk ──► Spring
Response:  WordService ◄── HttpClient ◄── errorInterceptor ◄── Netzwerk ◄── Spring
                                          (sieht jeden Request und jede Response)
```

### Kernkonzept: Der Dev-Proxy, oder die verbotene Verbindung

Endlich reitet der Bote los und wird am Ufer aufgehalten. «Woher?», fragt der Browser. «Von `:4200`.» «Wohin?» «Nach `:8080`.» Der Browser senkt die Lanze. «Zwei verschiedene Häuser. Diese Verbindung ist verboten.»

Das Gesetz heisst **Same-Origin Policy**. Die Seite kommt von `localhost:4200`, die API läuft auf `localhost:8080`. Für den Browser sind das zwei verschiedene *Origins*, denn auch der Port zählt. Antworten einer fremden Origin darf eine Seite nicht lesen.

Der Frühlingspalast könnte die Verbindung öffentlich erlauben, mit **CORS**-Headern. Einfacher ist ein verschwiegener Vermittler: Der Angular Dev-Server **leitet** `/api/*` an Spring **weiter**, wie `server.proxy` in Vite. Der Browser spricht nur noch mit `:4200`, und das Problem entsteht gar nicht erst. In Produktion wird meist beides von derselben Origin ausgeliefert, dann ist CORS auch dort nicht nötig.

```
ohne Proxy: zwei Origins, der Browser blockiert die Antwort, solange Spring keine CORS-Header schickt
  Seite von :4200 ── fetch('http://localhost:8080/api/words') ──► Spring :8080     ✗

mit Dev-Proxy: der Browser redet immer nur mit :4200
  Seite von :4200 ── fetch('/api/words') ──► Dev-Server :4200 ── leitet weiter ──► Spring :8080   ✓
                                             (Server zu Server: Die Browser-Regel gilt hier nicht)
```

### Schritte

Mitternacht am Fluss. Ein Boot ohne Laterne legt an.

1. Den Vermittler einweihen und `frontend/proxy.conf.json` anlegen:

   ```json
   {
     "/api": {
       "target": "http://localhost:8080",
       "secure": false
     }
   }
   ```

   In `angular.json` erhält das Target `serve` die `options`:

   ```json
   "serve": {
     "builder": "@angular/build:dev-server",
     "options": {
       "proxyConfig": "proxy.conf.json"
     },
   ```

2. Den Lauscher postieren und `src/app/core/error.interceptor.ts` anlegen:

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

3. `HttpClient` in `app.config.ts` anmelden:

   ```ts
   import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
   import { provideHttpClient, withInterceptors } from '@angular/common/http';
   import { provideRouter } from '@angular/router';
   import { routes } from './app.routes';
   import { errorInterceptor } from './core/error.interceptor';

   export const appConfig: ApplicationConfig = {
     providers: [
       provideBrowserGlobalErrorListeners(),
       provideRouter(routes),
       provideHttpClient(withInterceptors([errorInterceptor])),
     ],
   };
   ```

   In vielen Beispielen steht hier zusätzlich `withFetch()`. Das ist nicht mehr nötig: In Angular 22 verwendet `HttpClient` standardmässig die Fetch API, und `withFetch()` ist deprecated.

4. `src/app/words/word.service.ts` anlegen, den Boten:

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

5. In `word-list.ts` die Daten von der API laden. Gesucht wird jetzt auf dem Server, `filtered` fällt also weg:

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

Backend und Frontend starten. `npm start` braucht einen Neustart, sonst ist der Proxy nicht aktiv.

- Die Seite zeigt die 10 Wörter aus der Datenbank.
- Eine Suche nach «china» fragt den Server.
- «Delete» löscht ein Wort wirklich aus der Datenbank. (Beim nächsten Neustart des Backends ist es wieder da, weil H2 von vorn beginnt.)
- Im Network-Tab des Browsers gehen die Requests an `localhost:4200/api/...`.

Die gemalten Bilder verblassen. An ihrer Stelle erscheinen zehn echte Wörter, zuletzt 茶. Ein einziger Klick durchläuft jetzt Component, Service, Interceptor, Proxy, Controller, Service, Repository und Datenbank. «Sie hat geantwortet», sagt der Prinz und setzt sich vorsichtshalber hin.

### Quiz 7

1. Was bedeutet `providedIn: 'root'`? Wie erhält jede Component eine eigene Instanz eines Service?
2. `inject()` und Constructor Injection: Wo darf `inject()` aufgerufen werden, wo nicht?
3. Cold und Hot Observables: Was ist der Unterschied? Was passiert, wenn `getAll()` aufgerufen wird, aber das `subscribe` fehlt?
4. Schnelles Tippen im Suchfeld schickt pro Tastendruck einen Request, und die Antworten können in falscher Reihenfolge eintreffen. Welche RxJS-Operatoren beheben das Problem, und wie?
5. `switchMap`, `mergeMap`, `concatMap`, `exhaustMap`: Was ist je ein typischer Anwendungsfall?
6. Wann ist ein Unsubscribe nötig, und welche zwei Wege gibt es? (Tipp: `takeUntilDestroyed`, `toSignal`.)
7. Was ist CORS? Warum braucht dieses Setup es in der Entwicklung nicht, und was ändert sich in Produktion?

---

**Vorschau:** Prinz An möchte Cha besuchen, doch er weiss nicht, wo sie wohnt. Alle zehn Wörter leben in einem einzigen Saal, keines hat eine Adresse. Da schiebt jemand einen Zettel unter der Tür durch. Darauf steht nur: `/words/10`. Weiter mit [Folge 8: Routing](08-routing.md).
