# Teil 2: Frontend

## Kapitel 6: Components und Signals

**Was bisher geschah:** Das Backend ist fertig und getestet. Zehn Wörter liegen bereit, aber niemand bekommt sie zu Gesicht.

**In dieser Folge:** Die erste sichtbare Oberfläche entsteht: eine Wortliste mit Suche und Löschknopf. Das Backend bleibt noch aussen vor, die Daten sind vorerst erfunden. Im Mittelpunkt steht eine Frage, die Angular und React grundverschieden beantworten: Woher weiss die Seite, dass sich etwas geändert hat?

### Klassisches und modernes Angular

Im Netz und in bestehenden Projekten kommen beide Varianten vor. Diese Tabelle dient zum Nachschlagen, alle Begriffe werden später noch erklärt.

| Klassisches Angular | Modernes Angular |
|-----------|-----|
| `NgModule` deklariert Components | **Standalone Components** importieren direkt, was sie benutzen |
| `@Input() word: Word` | **`word = input.required<Word>()`**, ein Signal |
| `@Output() deleted = new EventEmitter<Word>()` | **`deleted = output<Word>()`** |
| Zwei-Wege-Paar aus `@Input` + `@Output` | **`model()`** |
| `*ngIf`, `*ngFor`, `ngSwitch` | **`@if`, `@for` (mit `track`), `@switch`**; `@defer` für Lazy Chunks; `@let` für lokale Variablen |
| State in Feldern, zone.js stösst die Change Detection an | **Signals** (`signal`, `computed`, `effect`); diese App läuft **ohne zone.js** |
| Constructor Injection | **`inject()`** |
| Provider im `AppModule` | `app.config.ts` mit `provideRouter()`, `provideHttpClient()` |
| Karma + Jasmine | **Vitest** |
| `ng build` mit webpack | esbuild + Vite (deutlich schneller) |

### Kernkonzept: Angular Components im Vergleich mit React

Eine Angular Component ist eine **TypeScript-Klasse** mit dem Decorator `@Component`. Dazu gehören:

- ein **`selector`**, also das HTML-Tag, mit dem sie eingesetzt wird, etwa `<app-word-card />`,
- ein **Template**: HTML mit Angular-Syntax, direkt in der Klasse (`template`) oder in einer eigenen Datei (`templateUrl`),
- Styles, die nur für diese Component gelten,
- **`imports`**: die anderen Components und Direktiven, die im Template vorkommen. Ohne `WordCard` in den `imports` ist `<app-word-card>` ein unbekanntes Tag.

Und nun der grosse Unterschied zu React: **Die Klasse wird einmal erzeugt und bleibt bestehen, solange die Component auf dem Bildschirm ist.** Es gibt keine Render-Funktion, die bei jeder Änderung von vorn beginnt. Damit entfallen auch die Rules of Hooks, Dependency Arrays und Stale Closures. Felder halten den State, Methoden behandeln Events, das Template liest beides.

```
React: Die Funktion läuft bei jeder Änderung neu
  setCount(5) ──► WordList() läuft neu ──► neues Virtual DOM ──► Diff ──► DOM anpassen

Angular: Die Klasse entsteht einmal, danach aktualisieren Signals nur, was sie liest
  new WordList()   einmal, wenn die Component erscheint
  count.set(5) ──► nur der Textknoten, der count() anzeigt, ändert sich
```

Die Template-Syntax neben JSX:

| Angular-Template | React JSX | Bedeutung |
|------------------|-----------|-----------|
| `{{ word().hanzi }}` | `{word.hanzi}` | einen Wert anzeigen |
| `[value]="query()"` | `value={query}` | eine Property binden (eine Richtung, ins Element hinein) |
| `(click)="remove(w)"` | `onClick={() => remove(w)}` | auf ein Event hören; `$event` ist das Event-Objekt |
| `@if (cond) { ... } @else { ... }` | `{cond ? ... : ...}` | Bedingung |
| `@for (w of words(); track w.id) { ... }` | `{words.map(w => <X key={w.id} />)}` | Liste; `track` ist Reacts `key` |

Eselsbrücke: Eckige Klammern führen Daten **hinein**, runde Klammern führen Events **heraus**.

**Standalone Components:** Früher wurden Components in `NgModule`s gruppiert und waren nur dort verwendbar, wo ihr Modul importiert war. Heute ist jede Component standalone und listet ihre `imports` selbst auf, wie ES-Module-Imports in React. `NgModule` gilt als veraltet.

### Kernkonzept: Signals

Ein **Signal** umhüllt einen Wert und weiss, wer ihn liest:

```ts
const count = signal(0);   // anlegen
count();                   // lesen: wie eine Funktion aufrufen
count.set(5);              // ersetzen
count.update((n) => n + 1);   // neuen Wert aus dem alten ableiten
```

Das Prinzip gleicht einem Zeitungsabo. Liest das Template `count()`, trägt Angular es als Abonnenten ein. Ändert sich `count`, wird **genau dort im DOM aktualisiert, wo der Wert gelesen wird**. Virtual DOM, Diff und ein Re-Render der ganzen Component entfallen.

```
words = signal([...])       query = signal('')        beschreibbar: über set / update
        │                           │
        └─────────────┬─────────────┘
                      ▼
filtered = computed(() => words().filter(... query() ...))    abgeleitet, gecacht
                      │
                      ▼
count = computed(() => filtered().length)                     abgeleitet vom Abgeleiteten
                      │
                      ▼
Template: {{ count() }} und @for (w of filtered(); ...)       nur diese Stellen ändern sich

Eingabe im Suchfeld: query.set('t') → filtered → count → die DOM-Stellen, die sie lesen
```

- **`computed(() => ...)`** ist ein schreibgeschütztes Signal, das sich aus anderen ergibt. Wie `useMemo`, nur findet es seine Abhängigkeiten selbst: Es merkt sich jedes gelesene Signal, cacht das Ergebnis und rechnet erst neu, wenn sich eines davon ändert.
- **`effect(() => ...)`** führt Code aus, wenn sich gelesene Signals ändern. Wie `useEffect`, wieder mit automatischen Abhängigkeiten. Gedacht ist es für Nebenwirkungen (Logging, `localStorage`, externe Libraries). Um ein Signal aus einem anderen zu berechnen, ist `computed` zuständig.
- **Signals vergleichen per Referenz**, wie React-State. `words().push(x)` verändert das Array, ohne dass Angular es bemerkt. Es muss immer ein neuer Wert entstehen: `words.update((ws) => [...ws, x])`.

### Kernkonzept: Inputs, Outputs und der Datenfluss

Daten fliessen durch Inputs **nach unten**, Events steigen durch Outputs **nach oben**. In React sind das Props und Callback-Props:

```
                    WordList (Parent)
                      │          ▲
     [word]="w"       │          │   (deleted)="remove($event)"
     Daten nach unten │          │   Events nach oben
                      ▼          │
                    WordCard (Child)
     word = input.required<Word>()     deleted = output<Word>()
     das Template liest word()         this.deleted.emit(word)
```

- **`word = input.required<Word>()`** deklariert eine Prop. Sie ist ein Signal, deshalb liest das Template `word()`. Der Parent bindet sie mit `[word]="..."`.
- **`deleted = output<Word>()`** deklariert ein Event. Das Child ruft `this.deleted.emit(word)` auf, der Parent hört mit `(deleted)="remove($event)"` zu. `$event` ist der mitgeschickte Wert.
- **`model()`** deklariert eine Bindung in beide Richtungen und ersetzt das Paar aus `@Input` und `@Output`.

Components, die nicht Parent und Child sind, teilen sich State über einen **Service** (Kapitel 7). In React käme dafür Context oder ein Store zum Einsatz.

### Kernkonzept: Change Detection

**Change Detection** bezeichnet das Verfahren, mit dem Angular entscheidet, wann das DOM aktualisiert wird. Früher glich es einem Hausmeister, der bei jedem Geräusch durch alle Zimmer ging und nachsah. Mit Signals klingelt es genau in dem Zimmer, um das es geht.

```
zone.js (klassisch)                        Signals (zoneless, diese App)
Klick, Timer oder HTTP-Response            count.set(5)
        │                                          │
        ▼                                          ▼
jede Bindung jeder Component neu prüfen    nur die Bindungen, die count() lesen
  App  WordList  WordCard  WordCard ...      genau dieser eine Textknoten
```

- **Klassisches Angular** nutzte **zone.js**, eine Library, die sich in die asynchronen APIs des Browsers einklinkt (Klicks, Timer, HTTP). Nach jedem solchen Ereignis prüfte Angular alle Bindungen in allen Components. Das funktionierte von allein, war aber viel unnötige Arbeit.
- **`ChangeDetectionStrategy.OnPush`** weist Angular an, eine Component zu überspringen, ausser ein Input hat sich geändert (per Referenz), in ihr wurde ein Event ausgelöst, sie wurde ausdrücklich markiert, oder ein Signal, das ihr Template liest, hat einen neuen Wert. Seit Angular 22 ist `OnPush` der Standard. In den Beispielen steht es trotzdem ausdrücklich da, weil es in bestehenden Projekten überall vorkommt.
- **Heute** melden Signals genau, was sich geändert hat, und zone.js ist überflüssig. Diese App ist **zoneless**, in der `package.json` steht kein `zone.js`. Daraus folgt: State, den das Template anzeigt, gehört in ein Signal. Sonst ändert sich zwar der Wert, auf dem Bildschirm aber nichts.

**`track` in `@for`** gibt jedem Eintrag eine feste Identität (`word.id`), wie `key` in React. Ändert sich die Liste, verschiebt, ergänzt und entfernt Angular nur die betroffenen DOM-Knoten, statt alle neu zu bauen.

### Schritte

1. Den Inhalt von `frontend/src/app/app.html` löschen, es ist nur eine Platzhalterseite. Auch `app.spec.ts` löschen, in Kapitel 10 entsteht eine neue.
2. `src/app/words/word.ts` anlegen:

   ```ts
   export interface Word {
     id: number;
     hanzi: string;
     pinyin: string;
     meaning: string;
   }

   export type CreateWord = Omit<Word, 'id'>;
   ```

3. `src/app/words/word-card.ts` anlegen. Das ist eine Presentational Component: Sie zeigt an und meldet Klicks, mehr nicht.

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

4. `src/app/words/word-list.ts` anlegen. Hier liegt vorerst der State:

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

5. Die Liste einbinden. In `app.ts` werden die `imports` und der Klassenrumpf ersetzt:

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

   Dazu in `app.html`:

   ```html
   <h1>话园 HuaYuan</h1>
   <app-word-list />
   ```

### Was beim Start der App passiert

1. In `index.html` steht ein leeres `<app-root>`-Tag.
2. `main.ts` ruft `bootstrapApplication(App, appConfig)` auf, das Gegenstück zu `createRoot(...).render(<App />)` in React.
3. `appConfig` (in `app.config.ts`) listet die **Provider** der ganzen App: den Router und ab Kapitel 7 den HTTP-Client.
4. Angular erzeugt `App` in `<app-root>`. In deren Template steht `<app-word-list>`, also entsteht `WordList`, und die erzeugt eine `WordCard` pro Wort.

Kurz zu den Schlüsselwörtern vor den Feldern:

- `readonly` verhindert, dass das Feld neu belegt wird. Der Wert im Signal ändert sich weiterhin über `set` und `update`.
- `protected` bedeutet: Das Template hat Zugriff, andere Klassen nicht. Das passt für alles, was nur das Template braucht.
- `private` ist nur für den Code der Klasse selbst.

### Check

Nach `npm start` ist die App unter <http://localhost:4200> erreichbar. Die Eingabe «tea» lässt nur 茶 übrig, und die Anzahl passt sich an. «Delete» entfernt eine Karte. (Nach dem Neuladen der Seite ist sie wieder da.)

### Quiz 6

1. Was ist eine Standalone Component? Was ist an die Stelle der `NgModule`-Deklarationen getreten?
2. `signal`, `computed`, `effect`: Wann passt was? Warum sollte ein `effect` kein anderes Signal setzen?
3. Warum aktualisiert `words().push(w)` die Ansicht nicht, `words.update(...)` aber schon?
4. Was ändert `OnPush`? Welche Auslöser sorgen dafür, dass eine `OnPush`-Component neu geprüft wird? (Drei klassische, dazu kommen Signals.)
5. Wofür ist `track` in `@for` da? Was geht schief, wenn eine umsortierte Liste nach Index getrackt wird?
6. Wie schickt ein Child Daten an seinen Parent? Wie teilen sich zwei Geschwister-Components State?
7. Was hat zone.js gemacht, und warum kommt modernes Angular ohne aus?

---

**Nächste Folge:** Vorne eine Liste mit zwei erfundenen Wörtern, hinten eine Datenbank mit zehn echten. In [Kapitel 7](07-services-dependency-injection-and-http.md) finden die beiden zueinander, doch der Browser erhebt Einspruch.
