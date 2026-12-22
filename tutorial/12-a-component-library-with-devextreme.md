# Teil 3: Die Bonusfolgen

Zwei kürzere Kapitel über Themen, die in echten Projekten und Interview-Aufgaben vorkommen: eine kommerzielle Component Library und End-to-End-Tests in einem echten Browser.

## Kapitel 12: Eine Component Library mit DevExtreme

**Was bisher geschah:** Liste und Formular sind von Hand gebaut, und ihre Funktionsweise ist bekannt.

**In dieser Folge:** Ein Teil davon wird wieder ersetzt. In vielen Business-Apps werden Tabellen und Eingabefelder nicht selbst gebaut, sondern stammen aus einer Component Library. In Angular-Projekten grosser Firmen ist das oft DevExtreme. Aus der Wortliste wird ein **Data Grid**, aus den Eingabefeldern werden **Text Boxes**.

Die API von DevExtreme muss niemand auswendig kennen, die Doku darf auch im Interview offen sein. Wichtig ist, zu verstehen, wie sich ein fremdes Widget in Angular einfügt.

### Kernkonzept: Wrapper Components und ihre Konfiguration

Die Widgets von DevExtreme wissen nichts von Angular, sie sind unabhängig von jedem Framework geschrieben. `devextreme-angular` verpackt jedes in eine Angular Component (`<dx-data-grid>`, `<dx-text-box>`, `<dx-button>`). Konfiguriert wird auf drei Arten:

- **Inputs** für einfache Optionen: `[dataSource]="store"`, `keyExpr="id"`, `[showBorders]="true"`.
- **Verschachtelte Konfigurations-Tags** für Optionen, die selbst Objekte oder Listen sind:
  - `dxo-*` (*o* wie *option*) ist ein einzelnes Objekt, etwa `<dxo-editing [allowDeleting]="true" />` für die Option `editing`,
  - `dxi-*` (*i* wie *item*) ist ein Eintrag einer Liste, etwa ein `<dxi-column dataField="hanzi" />` pro Spalte.
  - Diese Tags rendern nichts. Sie sind nur eine lesbare Schreibweise für ein grosses Options-Objekt.
- **Events** sind Outputs, benannt nach den Callbacks des Widgets: `(onRowRemoved)="..."`, `(onValueChanged)="..."`.

```
Template                                           das Options-Objekt, für das es steht
<dx-data-grid [dataSource]="words" keyExpr="id">   { dataSource: words, keyExpr: 'id',
  <dxo-editing [allowDeleting]="true" />    ═══►     editing: { allowDeleting: true },
  <dxi-column dataField="hanzi" />                   columns: [ { dataField: 'hanzi' },
  <dxi-column dataField="pinyin" />                             { dataField: 'pinyin' } ] }
</dx-data-grid>
```

`keyExpr` nennt das Schlüsselfeld, wenn das Grid ein einfaches Array erhält. Ein Store, wie er gleich entsteht, bringt seinen `key` selbst mit.

Drei weitere Teile kommen noch dazu:

- **`*dxTemplate`** setzt Angular-Markup in ein Widget ein, zum Beispiel einen `routerLink` in eine Zelle. In React wäre das eine Render-Funktion als Prop.
- **`viewChild(DxDataGridComponent)`** liefert die Wrapper Component. Ihr `.instance` ist das eigentliche Widget mit Methoden wie `refresh()`. Ein `ref` in React erfüllt denselben Zweck.
- **Lizenz:** DevExtreme ist kommerziell. Ohne Lizenzschlüssel funktioniert es vollständig, zeigt aber ein Banner und eine Warnung in der Konsole. Zum Lernen ist das in Ordnung.

### Kernkonzept: Das Grid fragt, der Store antwortet

Das Grid kann ein einfaches Array anzeigen. Häufiger erhält es einen **Store**, also ein Objekt, das Daten laden und ändern kann. Bei einem **`CustomStore`** werden diese Operationen selbst geschrieben:

```ts
new CustomStore<Word, number>({
  key: 'id',
  load: () => lastValueFrom(wordService.getAll()),       // muss ein Promise (oder ein Array) liefern
  remove: (key) => lastValueFrom(wordService.delete(key)),
});
```

Wird eine Zeile gelöscht, ruft das Grid `remove(key)` auf und lädt danach neu. Das Grid bestimmt das *Wann*, der Store das *Wie*.

```
Zeile 7 wird gelöscht
      ▼
dx-data-grid ── remove(7) ──► CustomStore ── lastValueFrom(wordService.delete(7)) ──► DELETE /api/words/7
             ◄── das Promise ist erfüllt
      ▼ danach neu laden
dx-data-grid ── load() ─────► CustomStore ── lastValueFrom(wordService.getAll()) ──► GET /api/words
das Grid entscheidet WANN, der Store entscheidet WIE
```

**Observable trifft Promise:** DevExtreme erwartet Promises, `HttpClient` liefert Observables. `lastValueFrom(obs$)` übersetzt: Es ruft `subscribe` auf und erfüllt das Promise mit dem letzten Wert, sobald das Observable abgeschlossen ist. HTTP-Observables liefern einen Wert und sind dann abgeschlossen, das passt also genau. (`firstValueFrom` nimmt gleich den ersten Wert und meldet sich ab. Bei einem einzelnen HTTP-Aufruf ist das Ergebnis dasselbe.)

**Wer sortiert, der Browser oder der Server?** Standardmässig lädt das Grid alles und sortiert, filtert und blättert im Browser. Mit `remoteOperations` übergibt es Sortierung, Filter und Seite stattdessen an `load(loadOptions)`, und der Server macht die Arbeit. Für die 500 HSK-Wörter mit Paging auf dem Server ist das der richtige Weg (Aufgabe 3 in der TODO).

```
Browser     load() ──► alle 500 Wörter ──► das Grid sortiert, filtert und blättert selbst
Server      load({ sort, filter, skip: 20, take: 20 }) ──► Server ──► nur diese 20 Wörter
```

### Kernkonzept: `ControlValueAccessor`, der Dolmetscher

Wie kann `formControlName="hanzi"` auf einer `<dx-text-box>` funktionieren, wenn Angular diese Component gar nicht kennt? Dazwischen sitzt ein Dolmetscher: **`ControlValueAccessor`**, das Interface, das beliebige Components mit Angular-Formularen verbindet. Es hat vier Methoden:

- `writeValue(value)`: Das Formular setzt den Wert der Component.
- `registerOnChange(fn)`: Die Component ruft `fn(newValue)` auf, wenn sich der Wert durch eine Eingabe ändert.
- `registerOnTouched(fn)`: Die Component ruft `fn()` auf, wenn das Feld verlassen wird.
- `setDisabledState(disabled)`, optional: Das Formular sperrt oder entsperrt die Component.

```
FormControl 'hanzi'                              <dx-text-box>
      │ writeValue('茶')  ─────────────────────►  zeigt «茶»
      │ ◄──────────────────────  onChange('茶叶')  Eingabe
      │ ◄──────────────────────  onTouched()       Feld wird verlassen
      │ setDisabledState(true)  ───────────────►  wird ausgegraut
```

Eine Component, die dieses Interface implementiert und sich unter dem Token `NG_VALUE_ACCESSOR` anmeldet, funktioniert mit `formControlName`, `[formControl]` und `ngModel` wie ein normales `<input>`. Die Editoren von DevExtreme tun genau das. Das typisierte Formular und seine Validatoren bleiben deshalb unverändert. Einen eigenen `ControlValueAccessor` zu schreiben, etwa für eine Sternebewertung, ist eine klassische Interview-Aufgabe.

### Schritte

1. Die Pakete in `frontend/` installieren:

   ```bash
   npm install devextreme devextreme-angular
   ```

2. Das Theme einbinden. In `angular.json` steht das Stylesheet von DevExtreme **vor** den eigenen Styles, damit diese Vorrang haben:

   ```json
   "styles": [
     "node_modules/devextreme/dist/css/dx.light.css",
     "src/styles.css"
   ]
   ```

   In `src/index.html` erhält der Body die Klasse, an der die Basis-Styles hängen: `<body class="dx-viewport">`.

3. `src/app/words/word-list.ts` ersetzen:

   ```ts
   import { ChangeDetectionStrategy, Component, inject, signal, viewChild } from '@angular/core';
   import { RouterLink } from '@angular/router';
   import { DxDataGridComponent, DxDataGridModule, DxTextBoxModule } from 'devextreme-angular';
   import CustomStore from 'devextreme/data/custom_store';
   import { lastValueFrom } from 'rxjs';
   import { Word } from './word';
   import { WordService } from './word.service';

   @Component({
     selector: 'app-word-list',
     imports: [DxDataGridModule, DxTextBoxModule, RouterLink],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <dx-text-box
         mode="search"
         placeholder="Search"
         valueChangeEvent="input"
         [value]="query()"
         (onValueChanged)="onSearch($event.value)"
       />

       <dx-data-grid [dataSource]="store" [showBorders]="true" noDataText="No words found.">
         <dxi-column dataField="hanzi" caption="Hanzi" cellTemplate="hanziCell" />
         <dxi-column dataField="pinyin" caption="Pinyin" />
         <dxi-column dataField="meaning" caption="Meaning" />

         <dxo-editing mode="row" [allowDeleting]="true" />
         <dxo-summary>
           <dxi-total-item column="hanzi" summaryType="count" displayFormat="{0} words" />
         </dxo-summary>

         <div *dxTemplate="let cell of 'hanziCell'">
           <a [routerLink]="['/words', cell.data.id]" class="hanzi">{{ cell.value }}</a>
         </div>
       </dx-data-grid>
     `,
     styles: `
       dx-text-box { max-width: 20rem; margin-bottom: 1rem; }
       .hanzi { font-size: 1.5rem; }
     `,
   })
   export class WordList {
     private readonly wordService = inject(WordService);
     private readonly grid = viewChild.required(DxDataGridComponent);

     protected readonly query = signal('');

     protected readonly store = new CustomStore<Word, number>({
       key: 'id',
       load: () => lastValueFrom(this.wordService.getAll(this.query())),
       remove: (id) => lastValueFrom(this.wordService.delete(id)),
     });

     protected onSearch(value: string): void {
       this.query.set(value);
       this.grid().instance.refresh(); // ruft store.load() erneut auf
     }
   }
   ```

   Im Vergleich zur Version aus Kapitel 7 sind `ngOnInit`, das Signal `words`, `count` und `remove()` verschwunden. Das Grid entscheidet, wann geladen und gelöscht wird, der Store legt fest, wie. Das Suchfeld bleibt ausserhalb, weil auf dem Server gesucht wird. Das eingebaute `searchPanel` des Grids würde im Browser filtern.

   `WordCard` kommt in der Liste nicht mehr vor. Die Component und ihr Test bleiben trotzdem erhalten, als gutes Beispiel für eine Presentational Component.

4. Das Formular auf die Editoren von DevExtreme umstellen. In `word-form.ts` kommen `DxTextBoxModule` und `DxButtonModule` (aus `devextreme-angular`) in die `imports`. Die drei Labels und der Button werden ersetzt, die Fehlermeldungen dazwischen (`...`) bleiben stehen:

   ```html
   <dx-text-box formControlName="hanzi" label="Hanzi" labelMode="floating" />
   <dx-text-box formControlName="pinyin" label="Pinyin" labelMode="floating" />
   <dx-text-box formControlName="meaning" label="Meaning" labelMode="floating" />
   ...
   <dx-button text="Save" type="default" [useSubmitBehavior]="true" [disabled]="form.invalid" />
   ```

   In der Klasse ändert sich nichts. FormGroup, Validatoren und Guard arbeiten weiter wie bisher, dank dem Dolmetscher.

5. Der `WordList`-Test aus Kapitel 10 schlägt jetzt fehl, denn Karten gibt es keine mehr. Er wird gelöscht: Ein komplettes Data Grid in jsdom zu rendern ist langsam und fehleranfällig. Die nächste Folge testet die Liste stattdessen in einem echten Browser.

### Check

- `/words` zeigt ein Grid mit den 10 Wörtern und darunter «10 words». Ein Klick auf einen Spaltenkopf sortiert.
- Die Eingabe «tea» im Suchfeld löst `GET /api/words?q=tea` aus (Network-Tab), und im Grid steht nur noch 茶.
- Ein Klick auf 茶 öffnet die Detailseite.
- «Delete» in einer Zeile fragt nach, schickt ein `DELETE`, und die Zeile verschwindet.
- Das Formular sieht anders aus und verhält sich wie vorher: «Save» bleibt gesperrt, bis die drei Felder ausgefüllt sind, und der `409` erscheint weiterhin.
- `npm run build`: Das JavaScript von DevExtreme steckt in den Lazy Chunks, die `word-list` und `word-form` nachladen, nicht im Initial Bundle. Das Stylesheet des Themes ist global und landet deshalb doch dort. Wahrscheinlich überschreitet es das `initial`-Budget. In diesem Fall wird `maximumWarning` in `angular.json` erhöht und der Grund notiert. Meldet der Build sogar einen Fehler statt einer Warnung, gilt dasselbe für `maximumError`.

### Quiz 12

1. Was ist der Unterschied zwischen `dxo-*`- und `dxi-*`-Tags? Warum sind sie einem grossen Options-Objekt in der Klasse vorzuziehen?
2. Warum braucht der `CustomStore` `lastValueFrom`? Was ginge bei einem Observable schief, das nie abschliesst, etwa einem WebSocket-Stream?
3. Was macht `ControlValueAccessor`? Welche Methoden hat es, und wie findet Angular die Implementierung zu einem Element?
4. Die Suche fragt bei jedem Tastendruck den Server. Wie lässt sich das mit einem Debounce verzögern? Zwei Wege: einer mit RxJS, einer mit einer Option von DevExtreme.
5. Operationen im Browser oder auf dem Server: Wann passt was? Was müsste `load(loadOptions)` für Paging auf dem Server mitschicken?
6. Wovor schützt die Lazy Route beim Einbau einer so umfangreichen Library? Was wäre zu prüfen, bevor eine Component Library in ein Projekt kommt?

---

**Nächste Folge:** Das Staffelfinale. Ein ferngesteuerter Browser klickt sich durch die App und löscht ausgerechnet 茶. Der Test dafür ist die grosse Aufgabe in [Kapitel 13](13-end-to-end-testing-with-playwright.md).
