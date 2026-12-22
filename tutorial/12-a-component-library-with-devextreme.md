# Part 3: Going further

Two shorter chapters on things that come up in real codebases and interview tasks: a commercial component library, and end-to-end tests in a real browser.

## Chapter 12: A component library with DevExtreme

Many business apps don't hand-build tables and inputs: they use a component library, and DevExtreme is a common one in enterprise Angular codebases. In this chapter the word list becomes a DevExtreme **data grid**, and the form inputs become DevExtreme **text boxes**. The point isn't to memorise DevExtreme's API (the docs are open during an interview); it's to understand how a third-party widget plugs into Angular.

### Core concept: wrapper components and their configuration

DevExtreme's widgets are written in plain TypeScript, independent of any framework. `devextreme-angular` wraps each one in an Angular component (`<dx-data-grid>`, `<dx-text-box>`, `<dx-button>`). You configure them in three ways:

- **Inputs** for simple options: `[dataSource]="store"`, `keyExpr="id"`, `[showBorders]="true"`.
- **Nested configuration components** for options that are objects or lists:
  - `dxo-*` (*o* for *option*) is one object, such as `<dxo-editing [allowDeleting]="true" />` for the grid's `editing` option;
  - `dxi-*` (*i* for *item*) is one item of a list, such as one `<dxi-column dataField="hanzi" />` per column.
  - These tags render nothing; they're a readable way to write the big options object, like JSX props on a React component that are themselves objects.
- **Events** are outputs named after the widget's callbacks: `(onRowRemoved)="..."`, `(onValueChanged)="..."`.

```
template                                           the options object it stands for
<dx-data-grid [dataSource]="store" keyExpr="id">   { dataSource: store, keyExpr: 'id',
  <dxo-editing [allowDeleting]="true" />    ═══►     editing: { allowDeleting: true },
  <dxi-column dataField="hanzi" />                   columns: [ { dataField: 'hanzi' },
  <dxi-column dataField="pinyin" />                             { dataField: 'pinyin' } ] }
</dx-data-grid>
```

Three more pieces you'll use:

- **`*dxTemplate`** lets you put Angular markup inside a widget, for example a `routerLink` in a grid cell. It's like passing a render function as a prop in React.
- **`viewChild(DxDataGridComponent)`** gets the wrapper component, and its `.instance` is the underlying widget, with imperative methods such as `refresh()`. Same idea as a React `ref`.
- **Licensing:** DevExtreme is commercial. Without a licence key it works fully but shows an evaluation banner and a console warning, which is fine for learning.

### Core concept: data sources and stores

You can give the grid a plain array. More often you give it a **store**, an object that knows how to load and change data. A **`CustomStore`** is a store whose operations you write yourself:

```ts
new CustomStore<Word, number>({
  key: 'id',
  load: () => lastValueFrom(wordService.getAll()),       // must return a Promise (or an array)
  remove: (key) => lastValueFrom(wordService.delete(key)),
});
```

When the user deletes a row, the grid calls `remove(key)` and reloads. The grid owns the "when", your store owns the "how".

```
user deletes row 7
      ▼
dx-data-grid ── remove(7) ──► CustomStore ── lastValueFrom(wordService.delete(7)) ──► DELETE /api/words/7
             ◄── the Promise resolves
      ▼ then reloads
dx-data-grid ── load() ─────► CustomStore ── lastValueFrom(wordService.getAll()) ──► GET /api/words
the grid decides WHEN, your store decides HOW
```

**Observables vs Promises:** DevExtreme expects Promises, while `HttpClient` returns Observables. `lastValueFrom(obs$)` converts one into the other: it subscribes, and resolves with the last value when the Observable completes. `HttpClient` Observables emit once and complete, so that's exactly right. (`firstValueFrom` resolves on the first value instead and unsubscribes; for a single HTTP call the two behave the same.)

**Client-side vs remote operations:** by default the grid loads everything, then sorts, filters and pages in the browser. With `remoteOperations`, it passes the sort, filter and page to `load(loadOptions)` instead, and the server does the work. That's the choice you'd make for the 500 HSK words with server paging (TODO task 3).

```
client-side   load() ──► all 500 words ──► the grid sorts, filters and pages in the browser
remote        load({ sort, filter, skip: 20, take: 20 }) ──► server ──► just those 20 words
```

### Core concept: `ControlValueAccessor`

How can `formControlName="hanzi"` work on a `<dx-text-box>`, when Angular doesn't know that component? Through **`ControlValueAccessor`**, the interface that connects any component to Angular forms. It has four methods:

- `writeValue(value)`: the form sets the component's value;
- `registerOnChange(fn)`: the component calls `fn(newValue)` when the user changes it;
- `registerOnTouched(fn)`: the component calls `fn()` when the user leaves it;
- `setDisabledState(disabled)`, optional.

```
FormControl 'hanzi'                              <dx-text-box>
      │ writeValue('tea')  ────────────────────►  shows "tea"
      │ ◄──────────────────────  onChange('teas')  the user types
      │ ◄──────────────────────  onTouched()       the user leaves the field
      │ setDisabledState(true)  ───────────────►  greys itself out
```

A component that implements it and registers itself under the `NG_VALUE_ACCESSOR` token works with `formControlName`, `[formControl]` and `ngModel`, like a native `<input>`. DevExtreme's editors do this, so your typed form and its validators stay exactly as they are. Writing your own `ControlValueAccessor`, for example a star-rating input, is a classic interview question.

### Steps

1. Install the packages, in `frontend/`:

   ```bash
   npm install devextreme devextreme-angular
   ```

2. Add the theme. In `angular.json`, put the DevExtreme stylesheet **before** your own styles, so yours can override it:

   ```json
   "styles": [
     "node_modules/devextreme/dist/css/dx.light.css",
     "src/styles.css"
   ]
   ```

   In `src/index.html`, add the class DevExtreme uses for its base styles: `<body class="dx-viewport">`.

3. Replace `src/app/words/word-list.ts`:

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
       this.grid().instance.refresh(); // calls store.load() again
     }
   }
   ```

   Compare it with the chapter 7 version: `ngOnInit`, the `words` signal, `count` and `remove()` are gone. The grid decides when to load and delete; the store says how. The search box stays outside the grid because searching happens on the server (the grid's own `searchPanel` would filter in the browser).

   `WordCard` isn't used by the list any more. Keep it and its test: it's still a good example of a presentational component.

4. Switch the form to DevExtreme editors. In `word-form.ts`, add `DxTextBoxModule` and `DxButtonModule` (from `devextreme-angular`) to `imports`, and replace the three labels and the button:

   ```html
   <dx-text-box formControlName="hanzi" label="Hanzi" labelMode="floating" />
   <dx-text-box formControlName="pinyin" label="Pinyin" labelMode="floating" />
   <dx-text-box formControlName="meaning" label="Meaning" labelMode="floating" />
   ...
   <dx-button text="Save" type="default" [useSubmitBehavior]="true" [disabled]="form.invalid" />
   ```

   Nothing in the class changes: the form group, the validators and the guard keep working, thanks to `ControlValueAccessor`.

5. Your chapter 10 `WordList` test (the exercise) now fails, because there are no cards any more. Delete it: rendering a full data grid in jsdom is slow and brittle, and the next chapter tests the list in a real browser instead.

### Check

- `/words` shows a grid with the 10 words and "10 words" at the bottom; clicking a column header sorts it.
- Typing "tea" in the search box sends `GET /api/words?q=tea` (network tab) and the grid shows only 茶.
- Clicking 茶 opens its detail page.
- "Delete" on a row asks for confirmation, sends a `DELETE`, and the row disappears.
- The form looks different but behaves as before: Save stays disabled until the three fields are filled, and the 409 still shows.
- `npm run build`: the DevExtreme JavaScript is in the lazy chunks of `word-list` and `word-form`, not in the initial bundle. The theme stylesheet is global, so it is in the initial bundle and will probably exceed the `initial` budget: raise `maximumWarning` in `angular.json` and note why.

### Quiz 12

1. What's the difference between `dxo-*` and `dxi-*` tags? Why use them instead of one big options object in the class?
2. Why does `CustomStore` need `lastValueFrom`? What would go wrong with an Observable that never completes, such as a WebSocket stream?
3. What does `ControlValueAccessor` do? List its methods, and explain how Angular finds the implementation for a given element.
4. The search calls the server on every keystroke. How would you debounce it? Give two ways: one with RxJS, one with a DevExtreme option.
5. Client-side vs remote operations: when does each make sense? What would `load(loadOptions)` have to send to the server for remote paging?
6. What does the lazy route protect you from when you add a heavy library like this? What would you check before adding a component library to a project?

---

