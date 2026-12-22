# Part 2: Frontend

## Chapter 6: Components and signals

### Classic Angular vs modern Angular

A quick map. Each item is explained below or in later chapters.

| Classic Angular | Modern Angular |
|-----------|-----|
| `NgModule` declares components | **Standalone components** import what they use directly |
| `@Input() word: Word` | **`word = input.required<Word>()`**, a signal |
| `@Output() deleted = new EventEmitter<Word>()` | **`deleted = output<Word>()`** |
| Two-way `@Input` + `@Output` pair | **`model()`** |
| `*ngIf`, `*ngFor`, `ngSwitch` | **`@if`, `@for` (with `track`), `@switch`**; `@defer` for lazy chunks; `@let` for local variables |
| State in fields; zone.js triggers change detection | **Signals** (`signal`, `computed`, `effect`); this app runs **without zone.js** |
| Constructor injection | **`inject()`** |
| `AppModule` providers | `app.config.ts` with `provideRouter()`, `provideHttpClient()` |
| Karma + Jasmine | **Vitest** |
| `ng build` with webpack | esbuild + Vite (much faster) |

### Core concept: an Angular component, seen from React

An Angular component is a **TypeScript class** with a `@Component` decorator. The decorator gives the class:
- a **`selector`**: the HTML tag that uses it, such as `<app-word-card />`;
- a **template**: HTML with Angular syntax, inline (`template`) or in a separate file (`templateUrl`);
- styles that apply to this component only;
- **`imports`**: the other components and directives its template uses. A component can't use `<app-word-card>` unless `WordCard` is in its `imports`.

The big difference from React: **the class is created once and lives as long as the component is on screen**. There's no render function that runs again on every change, and so no hooks rules, no dependency arrays and no stale closures. Fields hold the state, methods handle events, and the template reads both.

```
React: the function runs again on every change
  setCount(5) ──► WordList() runs again ──► new virtual DOM ──► diff ──► patch the DOM

Angular: the class is created once, then signals update only what reads them
  new WordList()   once, when the component appears
  count.set(5) ──► only the text node that shows count() changes
```

Template syntax, compared with JSX:

| Angular template | React JSX | Meaning |
|------------------|-----------|---------|
| `{{ word().hanzi }}` | `{word.hanzi}` | show a value |
| `[value]="query()"` | `value={query}` | bind a property (one way, into the element) |
| `(click)="remove(w)"` | `onClick={() => remove(w)}` | listen to an event; `$event` is the event object |
| `@if (cond) { ... } @else { ... }` | `{cond ? ... : ...}` | conditional |
| `@for (w of words(); track w.id) { ... }` | `{words.map(w => <X key={w.id} />)}` | list; `track` is React's `key` |

**Standalone components:** classic Angular grouped components into `NgModule`s, and a component could only be used where its module was imported. Today every component is standalone and lists its own `imports`, like ES module imports in React. `NgModule` is legacy.

### Core concept: signals

A **signal** is a value wrapper that knows who reads it:

```ts
const count = signal(0);   // create
count();                   // read: call it like a function
count.set(5);              // replace
count.update((n) => n + 1);   // derive the new value from the old one
```

When the template reads `count()`, Angular records the dependency. When `count` changes, Angular updates **exactly the parts of the DOM that read it**: there's no virtual DOM diff and no re-render of the whole component.

```
words = signal([...])       query = signal('')        writable: you call set / update
        │                           │
        └─────────────┬─────────────┘
                      ▼
filtered = computed(() => words().filter(... query() ...))    derived, cached
                      │
                      ▼
count = computed(() => filtered().length)                     derived from a derived one
                      │
                      ▼
template: {{ count() }} and @for (w of filtered(); ...)       only these spots update

typing in the search box: query.set('t') → filtered → count → the DOM that reads them
```

- **`computed(() => ...)`** is a read-only signal derived from others, like `useMemo` with automatic dependencies: it tracks every signal it reads, caches the result, and recalculates only when one of them changes.
- **`effect(() => ...)`** runs code when the signals it reads change, like `useEffect`, again with automatic dependencies. Use it for side effects (logging, `localStorage`, a third-party library), never to compute one signal from another: that's what `computed` is for.
- **Signals compare by reference**, like React state. `words().push(x)` changes the array without Angular knowing. Always produce a new value: `words.update((ws) => [...ws, x])`.

### Core concept: inputs, outputs and data flow

Data goes **down** through inputs and events go **up** through outputs, as with props and callback props in React:

```
                    WordList (parent)
                      │          ▲
     [word]="w"       │          │   (deleted)="remove($event)"
     data goes down   │          │   events go up
                      ▼          │
                    WordCard (child)
     word = input.required<Word>()     deleted = output<Word>()
     template reads word()             this.deleted.emit(word)
```

- **`word = input.required<Word>()`** declares a prop. It's a signal, so the template reads `word()`. The parent binds it with `[word]="..."`.
- **`deleted = output<Word>()`** declares an event. The child calls `this.deleted.emit(word)`, and the parent listens with `(deleted)="remove($event)"`, where `$event` is the emitted value.
- **`model()`** declares a two-way binding, the replacement for an `@Input`/`@Output` pair.

Components that aren't parent and child share state through a **service** (chapter 7), roughly where React would use Context or a store.

### Core concept: change detection

**Change detection** is how Angular decides when to update the DOM.

```
zone.js (classic)                          signals (zoneless, this app)
any click, timer or HTTP response          count.set(5)
        │                                          │
        ▼                                          ▼
re-check every binding of every component  update the bindings that read count()
  App  WordList  WordCard  WordCard ...      just that one text node
```

- **Classic Angular** used **zone.js**, a library that patches every browser async API (clicks, timers, HTTP). After any of them, Angular re-checked the bindings of every component, everywhere. It worked automatically but did a lot of unnecessary work.
- **`ChangeDetectionStrategy.OnPush`** told Angular to skip a component unless one of its inputs changed (by reference), an event fired inside it, or it was explicitly marked. All components in this guide use it.
- **Today**, signals tell Angular precisely what changed, so zone.js isn't needed anymore. This app is **zoneless**: there is no `zone.js` in `package.json`. In practice, state the template displays should live in signals, or the view won't update.

**`track` in `@for`** gives each item a stable identity (`word.id`), like React's `key`. When the list changes, Angular moves, adds and removes only the DOM nodes it needs to instead of rebuilding them all.

### Steps

1. Delete everything in `frontend/src/app/app.html` (it's the placeholder page). Delete `app.spec.ts` too; you'll write a new one in chapter 10.
2. Create `src/app/words/word.ts`:

   ```ts
   export interface Word {
     id: number;
     hanzi: string;
     pinyin: string;
     meaning: string;
   }

   export type CreateWord = Omit<Word, 'id'>;
   ```

3. Create `src/app/words/word-card.ts`, a presentational component:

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

4. Create `src/app/words/word-list.ts`, which holds the state for now:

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

5. Show it from the root component. In `app.ts`, replace the `imports` and the class body:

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

   And in `app.html`:

   ```html
   <h1>话园 HuaYuan</h1>
   <app-word-list />
   ```

### What happens when the app starts

1. `index.html` contains an empty `<app-root>` tag.
2. `main.ts` calls `bootstrapApplication(App, appConfig)`, like `createRoot(...).render(<App />)` in React.
3. `appConfig` (in `app.config.ts`) lists the app-wide **providers**: the router, and the HTTP client from chapter 7.
4. Angular creates `App` inside `<app-root>`. Its template contains `<app-word-list>`, so Angular creates `WordList`, which creates one `WordCard` per word.

About the modifiers in the components:
- `readonly` stops a field from being reassigned. The signal itself still changes through `set` and `update`.
- `protected` members are visible to the template but not to other classes. Use it for what only the template needs.
- `private` members are for the class's own code.

### Check

Run `npm start` and open <http://localhost:4200>. Typing "tea" filters the list, the count updates, and Delete removes a card.

### Quiz 6

1. What is a standalone component? What replaced `NgModule` declarations?
2. `signal` vs `computed` vs `effect`: when do you use each? Why shouldn't an `effect` set another signal?
3. Why does `words().push(w)` fail to update the view while `words.update(...)` works?
4. What does `OnPush` change? Which three things trigger a re-render of an `OnPush` component?
5. What is `track` in `@for` for? What goes wrong if you track by index on a list that gets reordered?
6. How does a child send data to its parent? How do two sibling components share state?
7. What did zone.js do, and why can modern Angular work without it?

---

