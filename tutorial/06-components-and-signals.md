# Teil 2: Der Spiegelpalast (Frontend)

## Kapitel 6: Components und Signals

*Folge 6: Der Prinz, der nie neu geboren wird*

**Was bisher geschah:** Der Frühlingspalast hat die kaiserliche Prüfung bestanden. Zehn Wörter liegen im Archiv, aber niemand bekommt sie zu Gesicht. Chun schickt Lin Yu über den Fluss.

Tausend Spiegel, und in jedem bewegt sich etwas anderes. Lin Yu atmet auf. Components, Props, Templates: Es riecht nach Heimat.

«Ihr kommt aus React», sagt Prinz An (安), Herr des Spiegelpalastes. «Man erzählt, dort sterbe eine Component bei jeder Änderung und werde sofort wiedergeboren.»

«Sie wird nur neu gerendert.»

«Hier», sagt der Prinz, «wird einmal geboren. Und dann gelebt.»

**In dieser Folge:** Die erste sichtbare Oberfläche entsteht: eine Wortliste mit Suche und Löschknopf. Das Backend bleibt noch aussen vor, die Figuren an der Wand sind vorerst nur gemalt. Im Mittelpunkt steht eine Frage, die Angular und React grundverschieden beantworten: Woher weiss die Seite, dass sich etwas geändert hat?

### Klassisches und modernes Angular, die alte und die neue Dynastie

Im Netz und in bestehenden Projekten leben beide Dynastien weiter. Diese Tabelle dient zum Nachschlagen, alle Begriffe werden später noch erklärt.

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

Das meinte der Prinz auf dem Balkon, und es ist der grosse Unterschied zu React: **Die Klasse wird einmal erzeugt und bleibt bestehen, solange die Component auf dem Bildschirm ist.** Es gibt keine Render-Funktion, die bei jeder Änderung von vorn beginnt. Damit entfallen auch die Rules of Hooks, Dependency Arrays und Stale Closures. Felder halten den State, Methoden behandeln Events, das Template liest beides.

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

### Kernkonzept: Signals, die Glöckchen im Spiegelsaal

Der Prinz zupft an einem Seidenfaden. Weit hinten im Saal klingelt ein einziges Glöckchen, und nur ein einziger Spiegel dreht sich. Alle anderen bleiben still.

**Das Problem:** Eine normale Variable ändert sich lautlos.

```ts
let count = 1;   // auf der Seite steht: 1 Wort
count = 2;       // auf der Seite steht immer noch: 1 Wort
```

Niemand erfährt von der Änderung, auch die Seite nicht. Damit die Anzeige zu den Daten passt, muss Angular mitbekommen, wann sich ein Wert ändert.

#### `signal`: ein Wert, der Änderungen meldet

Ein **Signal** ist eine Schachtel mit einem Wert darin. Wer den Wert liest, wird notiert und bei einer Änderung benachrichtigt:

```ts
const count = signal(1);        // Schachtel mit Startwert 1
count();                        // lesen: Die Klammern bedeuten «hineinschauen»
count.set(2);                   // einen neuen Wert hineinlegen
count.update((n) => n + 1);     // den neuen Wert aus dem alten berechnen: 3
```

Jeder Spiegel hängt mit einem Faden an genau den Werten, die er zeigt. Liest das Template `count()`, knüpft Angular einen solchen Faden. Ändert sich `count`, wird **genau dort im DOM aktualisiert, wo der Wert gelesen wird**. Virtual DOM, Diff und ein Re-Render der ganzen Component entfallen.

#### `computed`: ein Wert, der sich aus anderen berechnet

Das Prinzip ist aus Excel bekannt. Steht in C1 die Formel `=A1*B1`, wird C1 neu berechnet, sobald sich A1 oder B1 ändert:

```ts
const preis = signal(10);
const menge = signal(3);
const total = computed(() => preis() * menge());

total();        // 30
menge.set(5);
total();        // 50
```

- **Schreibgeschützt:** `total.set(99)` gibt es nicht, der Wert kommt immer aus der Formel.
- **Findet Abhängigkeiten selbst:** Beim Rechnen liest die Formel `preis()` und `menge()`. Angular merkt sich genau diese beiden.
- **Gecacht:** Das Ergebnis wird aufbewahrt. Neu gerechnet wird erst, wenn sich `preis` oder `menge` geändert hat.

In React entspricht das ungefähr `useMemo`, nur ohne Dependency Array.

Ein `computed` darf auch auf einem anderen `computed` aufbauen. Genau so entsteht weiter unten die Suche in der Wortliste:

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

#### `effect`: etwas tun, wenn sich ein Wert ändert

`computed` liefert einen Wert. `effect` liefert keinen, sondern führt eine Aktion aus:

```ts
effect(() => {
  localStorage.setItem('menge', String(menge()));
});
```

Der Code läuft einmal am Anfang und danach wieder, wenn sich `menge` geändert hat. Hier speichert er die Menge im Browser. Solche Aktionen nach aussen heissen **Nebenwirkungen**, weitere Beispiele sind Logging und externe Libraries. In React entspricht das ungefähr `useEffect`, wieder ohne Dependency Array.

**Faustregel:** Wird ein Wert gebraucht, passt `computed`. Soll etwas passieren, passt `effect`.

#### Warum `push` nicht funktioniert

Eine Variable enthält ein Array nicht direkt, sondern nur einen Verweis darauf, wie die Adresse eines Hauses. Das ist die **Referenz**. Bei `set` und `update` prüft ein Signal nur, ob die Adresse neu ist. Ins Haus hinein schaut es nicht:

```ts
const words = signal(['你好']);

words().push('茶');
// gleiches Haus, neues Möbelstück: Das Signal erfährt nichts davon

words.update((ws) => [...ws, '茶']);
// neues Haus, neue Adresse: Das Signal meldet die Änderung
```

`[...ws, '茶']` erzeugt ein neues Array mit allen Elementen aus `ws` und `'茶'` am Ende. Für Objekte gilt dasselbe, und auch React-State wird per Referenz verglichen.

### Kernkonzept: Inputs, Outputs und die Etikette zwischen Eltern und Kindern

Im Spiegelpalast gilt strenge Etikette: Eltern geben, Kinder melden. Daten fliessen durch Inputs **nach unten**, Events steigen durch Outputs **nach oben**. In React sind das Props und Callback-Props:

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

### Kernkonzept: Change Detection, oder der müde Wächter

In einer Nische schläft ein alter Mann, die Laterne noch in der Hand. «zone.js», sagt der Prinz mit gedämpfter Stimme. «Er hat dem Palast lange gedient.»

**Change Detection** bezeichnet das Verfahren, mit dem Angular entscheidet, wann das DOM aktualisiert wird. Früher lief der alte Wächter bei jedem Geräusch durch alle Säle und leuchtete in jeden Spiegel. Mit Signals klingelt es genau in dem Saal, um den es geht. Er darf endlich schlafen.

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

Der Prinz reicht Lin Yu Farbe und Pinsel. «Malt mir, was jenseits des Flusses liegt.»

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

3. `src/app/words/word-card.ts` anlegen. Das ist eine Presentational Component, eine vollendete Hofdame: Sie zeigt an und meldet Klicks, mehr nicht.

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

4. `src/app/words/word-list.ts` anlegen. Hier liegt vorerst der State. Lin Yu malt 茶 so, wie sie sie kennengelernt hat, mit der Nummer 2:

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

### Was geschieht, wenn der Vorhang aufgeht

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

Der Prinz betrachtet das gemalte Zeichen lange. «Wer ist sie?» Ein Diener stolpert gegen den Löschknopf, und 茶 verschwindet von der Wand. Der Prinz erbleicht. «Nur ein Bild», beruhigt ihn Lin Yu und lädt die Seite neu. «Der echten Cha ist nichts geschehen.» Hinter dem Spiegel hört jemand sehr genau zu.

### Quiz 6

1. Was ist eine Standalone Component? Was ist an die Stelle der `NgModule`-Deklarationen getreten?
- Die Component deklariert sich selbts. Früher musste man das über NgModule machen, heute ist das deprecated.
- Ähnlich wie bei NestJS kommt hier ein imports array mit dem @Component decorator
2. `signal`, `computed`, `effect`: Wann passt was? Warum sollte ein `effect` kein anderes Signal setzen?
- signal: variable mit wrapper. Signal wird ausgegeben, sobald sich die variable verändert.
- computed: berechnetes signal aus einer expression berechnet wird
- effect: event, welches ausgelöst wird
3. Warum aktualisiert `words().push(w)` die Ansicht nicht, `words.update(...)` aber schon?
- update meldet eine Änderung. push verändert nur das array, hat aber keine signalisierung über die reference.
4. Wofür ist `track` in `@for` da? Was geht schief, wenn eine umsortierte Liste nach Index getrackt wird?
- track ist für das Tracken eines unique identifiers. Die ID muss unique sein und track wird so von Angualr vorgegeben.
- tracken nach index würde die position der daten verwurschteln und landet beim falschen datensatz, wenn man z.B. mehr details anzeigen würde
5. Wie schickt ein Child Daten an seinen Parent? Wie teilen sich zwei Geschwister-Components State?
Das Child deklariert einen output und ruft deleted.emit() auf. Der Parent hört mit (deleted)="remove($event)" zu. Geschwister teilen sich State über einen Service mit Signals oder über den gemeinsamen Parent.
6. Was hat zone.js gemacht, und warum kommt modernes Angular ohne aus?
zone.js klinkte sich in die change events des browsers ein und löste die Change Detection aus. Es wusste nur, dass etwas passiert war, aber nicht, was sich geändert hatte. Signals melden genau das, deshalb braucht es zone.js nicht mehr.

---

**Vorschau:** Prinz An schreibt einen Brief über den Fluss. Er wartet einen Tag, zwei Tage, und keine Antwort kommt. Was er nicht weiss: Der Brief wurde nie abgeschickt. Und selbst wenn, der Browser hat die Brücke gesperrt. Weiter mit [Folge 7: Services, Dependency Injection und HTTP](07-services-dependency-injection-and-http.md).
