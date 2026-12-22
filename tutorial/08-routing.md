## Kapitel 8: Routing

**Was bisher geschah:** Frontend und Backend arbeiten zusammen. Die ganze App ist aber eine einzige Seite, und der Zurück-Button führt aus ihr hinaus.

**In dieser Folge:** Jedes Wort erhält eine eigene URL. Ausserdem geht es darum, Seiten erst bei Bedarf zu laden und Daten ganz ohne `subscribe` zu holen.

### Kernkonzept: Client-side Routing

Wie bei React Router lädt der Browser genau eine Seite, `index.html`. Ab da liest der **Router** die URL und entscheidet, welche Component zu sehen ist, ohne den Server um eine neue Seite zu bitten:

- **Routen** stehen in `app.routes.ts`, als Liste von Objekten mit `path` und Component. Das Gegenstück zu `createBrowserRouter([...])`.
- **`<router-outlet />`** markiert die Stelle, an der die passende Component erscheint, wie `<Outlet />`.
- **`routerLink="/words"`** ersetzt `href`. Ein Klick ändert die URL und tauscht die Component aus, ohne die Seite neu zu laden, wie `<Link to>`. `routerLinkActive="active"` setzt eine CSS-Klasse, solange die Route des Links aktiv ist.
- **`inject(Router).navigate([...])`** navigiert im Code, wie `useNavigate()`.
- **Die Reihenfolge entscheidet:** Routen werden von oben nach unten geprüft, der erste Treffer zählt. `:id` ist ein Parameter. `**` passt auf alles und gehört deshalb ans Ende.

```
URL: /words/7
  │ von oben nach unten gegen app.routes.ts geprüft
  │   ''           Redirect auf /words       nein
  │   'words'      WordList                  nein
  │   'words/:id'  WordDetail                ja, erster Treffer: id = '7'
  │   '**'         Redirect auf /words       (kommt nicht mehr dran)
  ▼
App-Template:   <nav>...</nav>   <router-outlet />  ◄── hier erscheint WordDetail, mit id = '7'
```

**Lazy Loading:** Mit `loadComponent: () => import('./words/word-list')` landet der Code einer Seite in einer eigenen JavaScript-Datei, einem *Chunk*. Heruntergeladen wird er erst beim ersten Besuch dieser Seite. `React.lazy(() => import(...))` funktioniert genauso. Der erste Aufruf der App wird schneller, weil der Code nie besuchter Seiten gar nicht geladen wird.

```
erster Besuch der App    main.js            App, Router, Navigation
/words öffnen            + word-list.js     wird jetzt geladen, nur beim ersten Mal
/words/7 öffnen          + word-detail.js   wird jetzt geladen
zurück zu /words         (schon da)         nichts wird geladen
```

**Routenparameter als Inputs:** Mit `withComponentInputBinding()` in `app.config.ts` landet ein Parameter wie `:id` direkt im gleichnamigen Input. Früher musste dafür `ActivatedRoute` injiziert und dessen `paramMap` abonniert werden.

### Kernkonzept: `httpResource`

Beim Laden von Daten gibt es immer dieselben drei Zustände: Sie werden geladen, sie sind da, oder es ist ein Fehler aufgetreten. In Kapitel 7 zeigte die Liste nur den mittleren an. **`httpResource`** stellt alle drei als Signals bereit, ähnlich wie `useQuery` aus React Query oder SWR:

```ts
word = httpResource<Word>(() => `/api/words/${this.id()}`);
// word.value()      die Daten, sobald sie da sind
// word.hasValue()   true, sobald es Daten gibt
// word.isLoading()  true, solange der Request läuft
// word.error()      der Fehler, falls es schiefging
```

Der Clou: Die URL ist eine Funktion, die Signals liest. Ändert sich `id()`, **lädt die Resource von selbst neu** und bricht den alten Request ab. Gedacht ist sie für GET-Requests, deren Daten angezeigt werden. Für Aktionen wie POST und DELETE bleibt der direkte `HttpClient` zuständig, so wie im `WordService`.

```
id() = 7 ──► isLoading() ──┬──► hasValue(), value() = Wort 7
                           └──► error()      der Request ist fehlgeschlagen
id() = 8 ──► Request für 7 abgebrochen, wieder isLoading(), dann Wort 8
```

### Kernkonzept: Guards, kurz vorgestellt

**Guards** sind Funktionen, die der Router aufruft, bevor eine Route betreten oder verlassen wird. Sie verlangen zum Beispiel einen Login (`CanActivateFn`) oder warnen vor ungespeicherten Änderungen (`CanDeactivateFn`). Ein solcher Guard entsteht in Kapitel 9.

### Schritte

1. Den Inhalt von `app.routes.ts` ersetzen:

   ```ts
   import { Routes } from '@angular/router';

   export const routes: Routes = [
     { path: '', redirectTo: 'words', pathMatch: 'full' },
     { path: 'words', loadComponent: () => import('./words/word-list').then((m) => m.WordList) },
     { path: 'words/:id', loadComponent: () => import('./words/word-detail').then((m) => m.WordDetail) },
     { path: '**', redirectTo: 'words' },
   ];
   ```

2. In `app.config.ts` das Input Binding einschalten:

   ```ts
   import { provideRouter, withComponentInputBinding } from '@angular/router';
   // ...
   provideRouter(routes, withComponentInputBinding()),
   ```

3. `src/app/words/word-detail.ts` anlegen. Im Template tauchen die drei Zustände wieder auf:

   ```ts
   import { httpResource } from '@angular/common/http';
   import { ChangeDetectionStrategy, Component, input } from '@angular/core';
   import { RouterLink } from '@angular/router';
   import { Word } from './word';

   @Component({
     selector: 'app-word-detail',
     imports: [RouterLink],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       @if (word.hasValue()) {
         @let w = word.value();
         <h2>{{ w.hanzi }}</h2>
         <p>{{ w.pinyin }} · {{ w.meaning }}</p>
       } @else if (word.error()) {
         <p>Word not found.</p>
       } @else {
         <p>Loading…</p>
       }
       <a routerLink="/words">Back to the list</a>
     `,
   })
   export class WordDetail {
     // Kommt aus dem Routenparameter :id, dank withComponentInputBinding().
     readonly id = input.required<string>();

     protected readonly word = httpResource<Word>(() => `/api/words/${this.id()}`);
   }
   ```

4. In `word-card.ts` werden die Schriftzeichen zum Link. Dazu `imports: [RouterLink]` (aus `@angular/router`) ergänzen und das `span` mit der Klasse `hanzi` ersetzen:

   ```html
   <a [routerLink]="['/words', word().id]" class="hanzi">{{ word().hanzi }}</a>
   ```

5. In der Root Component übernimmt nun der Router. `app.ts`:

   ```ts
   import { Component } from '@angular/core';
   import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

   @Component({
     selector: 'app-root',
     imports: [RouterOutlet, RouterLink, RouterLinkActive],
     templateUrl: './app.html',
     styleUrl: './app.css',
   })
   export class App {}
   ```

   `app.html`:

   ```html
   <header>
     <h1>话园 HuaYuan</h1>
     <nav>
       <a routerLink="/words" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Words</a>
       <a routerLink="/words/new" routerLinkActive="active">Add word</a>
     </nav>
   </header>
   <main>
     <router-outlet />
   </main>
   ```

   `app.css`:

   ```css
   header { display: flex; align-items: baseline; gap: 2rem; padding: 1rem; border-bottom: 1px solid #ddd; }
   nav { display: flex; gap: 1rem; }
   .active { font-weight: bold; }
   main { padding: 1rem; }
   ```

### Check

- Ein Klick auf 茶 öffnet `/words/10`. Das Wort hat jetzt eine eigene Adresse, die sich verschicken lässt.
- `/words/999` zeigt «Word not found.»
- Vor und Zurück im Browser funktionieren.
- `npm run build` listet `word-list` und `word-detail` als eigene **Lazy Chunk Files** auf.

«Add word» zeigt vorerst ebenfalls «Word not found.» Das ist kein Fehler beim Abtippen: Eine Route `/words/new` gibt es noch nicht, also hält `words/:id` das Wort «new» für eine Id. In der nächsten Folge ist das behoben.

### Quiz 8

1. Was wird durch Lazy Loading besser? Wie lässt sich prüfen, ob eine Route wirklich lazy ist?
2. Es gibt einen alten und einen neuen Weg, `:id` in einer Component zu lesen. Welche sind das?
3. Welche Vorteile hat `httpResource` gegenüber `subscribe` + `signal`? Wann passt trotzdem der direkte `HttpClient`?
4. Warum ist die Reihenfolge der Routen wichtig? Wohin gehört `**`?
5. `CanActivate`, `CanMatch`, `CanDeactivate`: Wann passt was?
6. Was ist ein Resolver, und warum ist er heute seltener nötig?

---

**Nächste Folge:** «Add word» führt noch in die Irre. In [Kapitel 9](09-forms.md) steht dort ein richtiges Formular, das sogar nachfragt, bevor ungespeicherte Eingaben verloren gehen.
