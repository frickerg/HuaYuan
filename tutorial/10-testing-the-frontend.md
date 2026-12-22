## Kapitel 10: Das Frontend testen

*Folge 10: Das Schattentheater*

**Was bisher geschah:** Cha und Shui stehen nebeneinander im Register. Die App ist fertig, doch das Frontend wurde bisher nur von Hand getestet, und Kanzler Wu verlangt Beweise.

Die Lampen gehen aus. Hinter einer Leinwand aus Pergament flackert ein Licht, und eine kleine Figur hebt den Arm.

«Eine Puppe?», spottet Wu.

«Eine Component», sagt Prinz An. «Sie weiss nicht, dass ihre Welt nur so gross ist wie diese Bühne.»

Lin Yu hört zu, und in ihrem Kopf beginnt ein Plan Gestalt anzunehmen.

**In dieser Folge:** Das Finale von Teil 2. Es entstehen Miniatur-Apps, die nur für die Dauer eines Tests existieren, und HTTP-Requests werden abgefangen, bevor sie ins Netz gelangen.

### Kernkonzept: `TestBed`, die Bühne des Schattentheaters

**Vitest** führt die Tests aus (`npm test`). Die API ist dieselbe wie bei Jest: `describe`, `it`, `expect`, `beforeEach`, `vi.fn()`. Neu ist die Bühne, das **`TestBed`**. Es baut für jeden Test eine winzige Angular-App, damit eine Component erzeugt, in ein DOM (jsdom) gerendert und untersucht werden kann. In der React-Welt kommt dem `render` aus der React Testing Library am nächsten, ergänzt um einen eigenen Injector.

- **`TestBed.configureTestingModule({ imports, providers })`** legt fest, was es in dieser Mini-App gibt: die Component, um die es geht, und was sie braucht, etwa den Router oder einen Fake-Service.
- **`TestBed.createComponent(WordCard)`** erzeugt die Component und liefert eine **Fixture**:
  - `fixture.nativeElement` ist das gerenderte DOM-Element, das sich mit `querySelector` und `textContent` untersuchen lässt,
  - `fixture.componentInstance` ist die Instanz der Klasse,
  - `fixture.componentRef.setInput('word', tea)` setzt einen Input, so wie es ein Parent tun würde.
- **Gerendert wird nur auf Verlangen:** `fixture.detectChanges()` bringt das DOM auf den neuesten Stand. `await fixture.whenStable()` wartet zusätzlich, bis asynchrone Arbeit erledigt ist.
- **`TestBed.inject(X)`** holt einen Service aus dem Injector des Tests.
- **Doubles einsetzen:** Mit `{ provide: WordService, useValue: fakeService }` liefert der Injector den Fake statt der echten Klasse. Hier zahlt sich Dependency Injection aus, genau wie bei `@MockitoBean` in Spring.
- **HTTP:** Mit `provideHttpClientTesting()` schickt `HttpClient` nichts mehr ins Netz. Über den **`HttpTestingController`** lässt sich prüfen, welcher Request gestellt wurde (`expectOne(url)`), und eine Antwort vorgeben (`flush(data)`).

```
TestBed: eine Mini-Angular-App für einen einzigen Test
  imports:   [WordCard]                                  die Component, um die es geht
  providers: [{ provide: WordService, useValue: fake }]  Fakes statt echter Services
      │
      ▼ TestBed.createComponent(WordCard)
Fixture
  componentRef.setInput('word', tea) ──► detectChanges() ──► nativeElement (jsdom) ──► expect(...)

HTTP in einem Service-Test:
  service.getAll().subscribe(...) ──► HttpClient ──► HttpTestingController   nichts geht raus
                                                       │ expectOne('/api/words')
  der Subscriber bekommt [tea] ◄───── flush([tea]) ────┘
```

**Was gehört getestet?** Components über ihr DOM, also über das, was sichtbar und anklickbar ist. Services über die HTTP-Aufrufe, die sie auslösen. Angular selbst braucht keine Tests, dafür sorgt schon das Angular-Team.

### Schritte

Drei Stücke stehen auf dem Programm.

1. `src/app/words/word-card.spec.ts`, mit 茶 in der Hauptrolle:

   ```ts
   import { TestBed } from '@angular/core/testing';
   import { provideRouter } from '@angular/router';
   import { WordCard } from './word-card';
   import { Word } from './word';

   describe('WordCard', () => {
     const tea: Word = { id: 1, hanzi: '茶', pinyin: 'chá', meaning: 'tea' };

     function setup() {
       TestBed.configureTestingModule({ imports: [WordCard], providers: [provideRouter([])] });
       const fixture = TestBed.createComponent(WordCard);
       fixture.componentRef.setInput('word', tea);
       fixture.detectChanges();
       return fixture;
     }

     it('renders the word', () => {
       const element = setup().nativeElement as HTMLElement;
       expect(element.textContent).toContain('茶');
       expect(element.textContent).toContain('chá');
     });

     it('emits deleted when the button is clicked', () => {
       const fixture = setup();
       let emitted: Word | undefined;
       fixture.componentInstance.deleted.subscribe((word) => (emitted = word));

       (fixture.nativeElement as HTMLElement).querySelector('button')!.click();

       expect(emitted).toEqual(tea);
     });
   });
   ```

2. `src/app/words/word.service.spec.ts`:

   ```ts
   import { provideHttpClient } from '@angular/common/http';
   import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
   import { TestBed } from '@angular/core/testing';
   import { WordService } from './word.service';
   import { Word } from './word';

   describe('WordService', () => {
     let service: WordService;
     let http: HttpTestingController;

     beforeEach(() => {
       TestBed.configureTestingModule({
         providers: [provideHttpClient(), provideHttpClientTesting()],
       });
       service = TestBed.inject(WordService);
       http = TestBed.inject(HttpTestingController);
     });

     afterEach(() => http.verify()); // schlägt fehl, wenn ein unerwarteter Request offen ist

     it('searches words with the q parameter', () => {
       const words: Word[] = [{ id: 1, hanzi: '茶', pinyin: 'chá', meaning: 'tea' }];
       let result: Word[] = [];

       service.getAll('tea').subscribe((w) => (result = w));
       const request = http.expectOne('/api/words?q=tea');
       expect(request.request.method).toBe('GET');
       request.flush(words);

       expect(result).toEqual(words);
     });
   });
   ```

3. `src/app/app.spec.ts`:

   ```ts
   import { TestBed } from '@angular/core/testing';
   import { provideRouter } from '@angular/router';
   import { App } from './app';

   describe('App', () => {
     it('shows the navigation', async () => {
       TestBed.configureTestingModule({ imports: [App], providers: [provideRouter([])] });
       const fixture = TestBed.createComponent(App);
       await fixture.whenStable();

       const links = (fixture.nativeElement as HTMLElement).querySelectorAll('nav a');
       expect(links.length).toBe(2);
     });
   });
   ```

4. **Zum Selbermachen:** ein Test für `WordList`.
   - Ein Fake ersetzt den `WordService`: `{ provide: WordService, useValue: { getAll: () => of([...]), delete: () => of(undefined) } }`.
   - Auch der Router ist nötig, mit `provideRouter([])`, denn jede Karte enthält einen Link.
   - Geprüft wird, dass pro Wort eine Karte erscheint.
   - Ausserdem wird geprüft, dass ein Klick auf «Delete» eine Karte entfernt.

### Check

Der letzte Schatten verbeugt sich.

```bash
npm test          # alles grün
npm run build     # keine Fehler, keine Budget-Warnungen
```

Alles grün. Der Kanzler klatscht langsam, dreimal. Dann beugt er sich zu Prinz An hinüber. «Hübsche Schatten, Hoheit. Aber der Kaiser will Menschen sehen.»

### Quiz 10

1. Wie wird im Test ein Signal-Input gesetzt? Wie wird ein Output ausgelöst und geprüft?
2. Warum wird im Component-Test der `WordService` ersetzt und nicht der `HttpClient`?
3. Wovor schützt `http.verify()`?
4. `detectChanges()` und `whenStable()`: Was ist der Unterschied?
5. Was braucht in einer Interview-Aufgabe mit Zeitlimit **keinen** Unit-Test?

---

**Ende von Teil 2.**

**Vorschau:** Ein Bote in goldener Rüstung reitet durch beide Paläste und hält vor Lin Yu. Zwei Stunden Zeit, eine Aufgabe, ein Thronsaal voller Fragen. Der Kaiser selbst will wissen, wer sie ist. Weiter mit [Folge 11: Interview-Vorbereitung](11-interview-prep.md).
