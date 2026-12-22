## Chapter 8: Routing

### Core concept: client-side routing

As in a React Router app, the browser loads one page, `index.html`. After that, the **router** reads the URL and decides which component to show, without asking the server for a new page:

- **Routes** live in `app.routes.ts`: a list of `{ path, component }` objects, like React Router's `createBrowserRouter([...])`.
- **`<router-outlet />`** marks where the matched component is displayed, like React Router's `<Outlet />`.
- **`routerLink="/words"`** replaces `href`. Clicking it changes the URL and swaps the component without reloading, like `<Link to>`. `routerLinkActive="active"` adds a CSS class while the link's route is the current one.
- **`inject(Router).navigate([...])`** navigates from code, like `useNavigate()`.
- **Matching:** routes are tried in order and the first match wins. `:id` is a parameter. `**` matches anything, so it must come last.

```
URL: /words/7
  │ tried in order against app.routes.ts
  │   ''           redirect to /words        no
  │   'words'      WordList                  no
  │   'words/:id'  WordDetail                yes, first match: id = '7'
  │   '**'         redirect to /words        (never reached)
  ▼
App template:   <nav>...</nav>   <router-outlet />  ◄── WordDetail appears here, with id = '7'
```

**Lazy loading:** with `loadComponent: () => import('./words/word-list')`, a page's code goes into its own JavaScript file (a *chunk*), downloaded the first time the user visits that page. It's the same idea as `React.lazy(() => import(...))`. The first load gets faster because users don't download pages they never open.

```
first visit to the app   main.js            App, router, nav
open /words              + word-list.js     downloaded now, on first visit only
open /words/7            + word-detail.js   downloaded now
back to /words           (already loaded)   nothing downloaded
```

**Route parameters as inputs:** with `withComponentInputBinding()` in `app.config.ts`, a route parameter such as `:id` is passed to the component input with the same name. Previously you had to inject `ActivatedRoute` and subscribe to its `paramMap`.

### Core concept: `httpResource`

Loading data has the same three states everywhere: loading, loaded or failed. **`httpResource`** handles all three as signals, much like React Query or SWR's `useQuery`:

```ts
word = httpResource<Word>(() => `/api/words/${this.id()}`);
// word.value()      the data, once loaded
// word.hasValue()   true once data is there
// word.isLoading()  true while the request runs
// word.error()      the error, if it failed
```

The URL is a function that reads signals. When `id()` changes, the resource **reloads automatically** and cancels the old request. Use it for GET requests that display data. For actions such as POST and DELETE, call `HttpClient` directly, as `WordService` does.

```
id() = 7 ──► isLoading() ──┬──► hasValue(), value() = word 7
                           └──► error()      the request failed
id() = 8 ──► request for 7 cancelled, isLoading() again, then word 8
```

**Guards** are functions the router calls before entering or leaving a route, for example to require a login (`CanActivateFn`) or to warn about unsaved changes (`CanDeactivateFn`, chapter 9).

### Steps

1. Replace `app.routes.ts`:

   ```ts
   import { Routes } from '@angular/router';

   export const routes: Routes = [
     { path: '', redirectTo: 'words', pathMatch: 'full' },
     { path: 'words', loadComponent: () => import('./words/word-list').then((m) => m.WordList) },
     { path: 'words/:id', loadComponent: () => import('./words/word-detail').then((m) => m.WordDetail) },
     { path: '**', redirectTo: 'words' },
   ];
   ```

   Order matters: the first matching route wins, and `**` must come last.

2. In `app.config.ts`, turn on input binding:

   ```ts
   import { provideRouter, withComponentInputBinding } from '@angular/router';
   // ...
   provideRouter(routes, withComponentInputBinding()),
   ```

3. Create `src/app/words/word-detail.ts`:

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
     // Filled from the :id route parameter, thanks to withComponentInputBinding().
     readonly id = input.required<string>();

     protected readonly word = httpResource<Word>(() => `/api/words/${this.id()}`);
   }
   ```

4. In `word-card.ts`, make the characters a link. Add `RouterLink` to `imports: [RouterLink]` (from `@angular/router`) and replace the `hanzi` span:

   ```html
   <a [routerLink]="['/words', word().id]" class="hanzi">{{ word().hanzi }}</a>
   ```

5. Switch the root component to the router. In `app.ts`:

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

- Clicking 茶 opens `/words/10`.
- Opening `/words/999` shows "Word not found."
- The back and forward buttons work.
- `npm run build` lists `word-list` and `word-detail` as separate **lazy chunk files**.

### Quiz 8

1. What does lazy loading improve? How do you verify that a route is really lazy?
2. Two ways to read `:id` in a component: the old one and the new one. What are they?
3. What does `httpResource` give you compared with `subscribe` + `signal`? When would you still use `HttpClient` directly?
4. Why does route order matter? Where does `**` go?
5. `CanActivate` vs `CanMatch` vs `CanDeactivate`: when do you use each?
6. What is a resolver, and why is it used less now?

---

