## Kapitel 8: Routing

*Folge 8: Die geheime Adresse*

**Was bisher geschah:** Der Proxy trägt Briefe über den Fluss, die Paläste sind verbunden. Doch die ganze App ist ein einziger Saal, und der Zurück-Button führt aus ihr hinaus.

`/words/10`. Lin Yu dreht den Zettel um. Die Handschrift ist alt und sehr ordentlich: Meister Flyway.

«Zehn?», murmelt sie. «Cha war immer die Nummer zwei.»

Sie verbrennt den Zettel über der Kerze. Wenn der Kanzler noch immer nach der falschen Nummer sucht, soll er weitersuchen.

**In dieser Folge:** Jedes Wort erhält eine eigene URL. Ausserdem geht es darum, Seiten erst bei Bedarf zu laden und Daten ganz ohne `subscribe` zu holen.

### Kernkonzept: Client-side Routing, der Palast mit den wandernden Wänden

Im Spiegelpalast geht niemand von Saal zu Saal. Die Säle kommen. Wie bei React Router lädt der Browser genau eine Seite, `index.html`. Ab da liest der **Router** die URL und entscheidet, welche Component zu sehen ist, ohne den Server um eine neue Seite zu bitten:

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

**Lazy Loading:** Warum tausend Säle beleuchten, wenn nur einer besucht wird? Mit `loadComponent: () => import('./words/word-list')` landet der Code einer Seite in einer eigenen JavaScript-Datei, einem *Chunk*. Heruntergeladen wird er erst beim ersten Besuch dieser Seite. `React.lazy(() => import(...))` funktioniert genauso. Der erste Aufruf der App wird schneller, weil der Code nie besuchter Seiten gar nicht geladen wird.

```
erster Besuch der App    main.js            App, Router, Navigation
/words öffnen            + word-list.js     wird jetzt geladen, nur beim ersten Mal
/words/7 öffnen          + word-detail.js   wird jetzt geladen
zurück zu /words         (schon da)         nichts wird geladen
```

**Routenparameter als Inputs:** Mit `withComponentInputBinding()` in `app.config.ts` landet ein Parameter wie `:id` direkt im gleichnamigen Input. Früher musste dafür `ActivatedRoute` injiziert und dessen `paramMap` abonniert werden.

### Kernkonzept: `httpResource`, die drei Schicksale

Jeder Brief erleidet eines von drei Schicksalen: Er ist noch unterwegs, er ist angekommen, oder er ging verloren. In Folge 7 zeigte die Liste nur das mittlere an. **`httpResource`** stellt alle drei als Signals bereit, ähnlich wie `useQuery` aus React Query oder SWR:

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

### Kernkonzept: Guards, die Wächter an den Türen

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

3. `src/app/words/word-detail.ts` anlegen, die privaten Gemächer eines Wortes. Im Template tauchen die drei Schicksale wieder auf:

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

Prinz An steht vor der Wortliste. Sein Finger schwebt über 茶. Dann klickt er.

- Ein Klick auf 茶 öffnet `/words/10`. Das Wort hat jetzt eine eigene Adresse, die sich verschicken lässt.
- `/words/999` zeigt «Word not found.»
- Vor und Zurück im Browser funktionieren.
- `npm run build` listet `word-list` und `word-detail` als eigene **Lazy Chunk Files** auf.

«Add word» zeigt vorerst ebenfalls «Word not found.» Das ist kein Fehler beim Abtippen: Eine Route `/words/new` gibt es noch nicht, also hält `words/:id` das Wort «new» für eine Id. In der nächsten Folge ist das behoben.

Die Wände wandern, und da steht sie: 茶, chá, tea. «Hoheit», sagt Cha, «wisst Ihr etwas von einem Mann namens Wasser?» Der Prinz begreift, dass er in dieser Geschichte nicht die Hauptrolle spielt, und verneigt sich trotzdem.

### Quiz 8

1. Was wird durch Lazy Loading besser? Wie lässt sich prüfen, ob eine Route wirklich lazy ist?
2. Es gibt einen alten und einen neuen Weg, `:id` in einer Component zu lesen. Welche sind das?
3. Welche Vorteile hat `httpResource` gegenüber `subscribe` + `signal`? Wann passt trotzdem der direkte `HttpClient`?
4. Warum ist die Reihenfolge der Routen wichtig? Wohin gehört `**`?
5. `CanActivate`, `CanMatch`, `CanDeactivate`: Wann passt was?
6. Was ist ein Resolver, und warum ist er heute seltener nötig?

---

**Vorschau:** Es gibt einen Weg, einen Verbannten zurückzuholen. Dafür braucht es ein Bittgesuch, drei Felder, lückenlos ausgefüllt. Cha greift zum Pinsel, und hinter ihr fällt die Tür ins Schloss. Weiter mit [Folge 9: Formulare](09-forms.md).
