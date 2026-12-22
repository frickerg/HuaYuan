## Chapter 7: Services, dependency injection and HTTP

### Core concept: dependency injection in Angular

Angular has its own dependency injection, built on the same idea as Spring's in chapter 1. A class declares what it needs, and the framework provides a shared instance.

- **A service** is a plain class with `@Injectable({ providedIn: 'root' })`. `root` means one instance for the whole app (a singleton, like a Spring bean), created the first time something asks for it.
- **`inject(WordService)`** asks for that instance. It replaces constructor parameters, and it can only be called while Angular is creating the object: in a field initializer or the constructor, not later in a method.
- **Providers** register things with the injector. `provideHttpClient()` in `app.config.ts` registers `HttpClient`. A component can also list `providers: [WordService]` to get its own private instance, shared with its children.

```
root injector ── one WordService (providedIn: 'root'), HttpClient, Router
     ▲                    ▲
     │ inject()           │ inject()
  WordList             WordForm                  both get the SAME WordService

Editor   providers: [WordService] ── a private WordService for this subtree
  └─ Toolbar   inject() ──► finds Editor's instance first (Angular looks upward)
```

In React terms, it's like Context with a provider at the top of the app, except you don't write the provider: `providedIn: 'root'` takes care of it.

**Why services:** components should display things and react to the user. Fetching data, holding shared state and business logic go in services, so they can be reused and tested on their own. It's the same split as controller and service in Spring.

### Core concept: Observables

`HttpClient` returns **Observables** (from the RxJS library) instead of Promises. An Observable is like a Promise with three differences:

| Promise | Observable |
|---------|-----------|
| starts working as soon as it's created | **lazy**: nothing happens until someone calls `.subscribe()` |
| one value | zero, one or **many values** over time |
| can't be cancelled | **cancellable**: unsubscribing aborts the HTTP request |

So `wordService.getAll()` alone sends **nothing**. The request goes out when you `.subscribe(words => ...)`, and each new subscription sends a new request. HTTP Observables emit once and complete, so they clean themselves up. Long-lived ones, such as a timer or a form's value changes, must be unsubscribed from, or they leak like a `useEffect` without a cleanup function.

```
Promise      fetch(url)               ──► request sent right away ──► one value, done

Observable   words$ = http.get(url)   nothing sent yet
             words$.subscribe(...)    ──► request ──► value ──► complete
             words$.subscribe(...)    ──► a second, separate request
             subscription.unsubscribe() while it runs ──► request aborted
```

**Observables or signals?**
- **RxJS** is for **events over time**: streams, waiting until the user stops typing, cancelling outdated requests.
- **Signals** are for **state that the template displays**.
- They convert into each other with `toSignal()` and `toObservable()` from `@angular/core/rxjs-interop`.

RxJS **operators** transform a stream inside `.pipe(...)`, like array methods for values that arrive over time. Operators to know for interviews:
- `map`, `filter`, `tap` (side effect, value unchanged), `catchError`.
- `debounceTime(300)`: wait until the values stop for 300 ms. `distinctUntilChanged()`: skip repeats.
- The four "flattening" operators each start a new Observable, such as an HTTP request, for every value. They differ in what happens when a new value arrives while the previous request is still running:
  - `switchMap`: **cancel** the previous one. Use it for search-as-you-type.
  - `mergeMap`: run them **in parallel**.
  - `concatMap`: **queue** them and run one after another.
  - `exhaustMap`: **ignore** new values until the current one finishes. Use it for a submit button.


The same three values, each starting a request that takes 6 time units:

```
values in    a───b───c──────────────
             0   4   8     14  18   (time)

switchMap    a───x                  x = cancelled
                 b───x
                     c─────C        only the latest result

mergeMap     a─────A
                 b─────B
                     c─────C        all at once

concatMap    a─────A
                 b·──────B          · = waiting its turn
                     c···──────C    one after another

exhaustMap   a─────A
                 b                  ignored: a is still running
                     c─────C
```

### Core concept: interceptors and the dev proxy

- An **interceptor** is a function that every HTTP request passes through, on the way out and on the way back, like Express middleware or an axios interceptor. Typical uses are adding an auth header, logging, and handling errors in one place.
- **The dev proxy:**
  - The browser blocks a page from `localhost:4200` from reading responses from `localhost:8080`, because they are different *origins* (the port counts). That's the **same-origin policy**.
  - Allowing it requires the server to send **CORS** headers.
  - Instead, the Angular dev server **proxies** `/api/*` to Spring, like Vite's `server.proxy`. The browser only ever talks to `:4200`, so the problem never comes up.
  - In production you usually serve both from the same origin too, so CORS isn't needed there either.

```
request:   WordService ──► HttpClient ──► errorInterceptor ──► network ──► Spring
response:  WordService ◄── HttpClient ◄── errorInterceptor ◄── network ◄── Spring
                                          (sees every request and every response)
```

```
without a proxy: two origins, so the browser blocks the answer unless Spring sends CORS headers
  page from :4200 ── fetch('http://localhost:8080/api/words') ──► Spring :8080     ✗

with the dev proxy: the browser only ever talks to :4200
  page from :4200 ── fetch('/api/words') ──► dev server :4200 ── forwards ──► Spring :8080   ✓
                                             (server to server: the browser rule doesn't apply)
```

### Steps

1. Create `frontend/proxy.conf.json`:

   ```json
   {
     "/api": {
       "target": "http://localhost:8080",
       "secure": false
     }
   }
   ```

   In `angular.json`, add `options` to the `serve` target:

   ```json
   "serve": {
     "builder": "@angular/build:dev-server",
     "options": {
       "proxyConfig": "proxy.conf.json"
     },
   ```

2. Create `src/app/core/error.interceptor.ts`:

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

3. Register `HttpClient` in `app.config.ts`:

   ```ts
   import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
   import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
   import { provideRouter } from '@angular/router';
   import { routes } from './app.routes';
   import { errorInterceptor } from './core/error.interceptor';

   export const appConfig: ApplicationConfig = {
     providers: [
       provideBrowserGlobalErrorListeners(),
       provideRouter(routes),
       provideHttpClient(withFetch(), withInterceptors([errorInterceptor])),
     ],
   };
   ```

4. Create `src/app/words/word.service.ts`:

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

5. Load the data from the API in `word-list.ts`. Searching now happens on the server, so `filtered` goes away:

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

Start the backend and the frontend (restart `npm start` so it picks up the proxy). The page shows the 10 words from the database. Searching for "china" asks the server, and Delete removes a word from the database. In the browser's network tab, the requests go to `localhost:4200/api/...`.

### Quiz 7

1. What does `providedIn: 'root'` mean? How do you get a separate service instance per component?
2. `inject()` vs constructor injection: where can `inject()` be called, and where can't it?
3. Cold vs hot Observables. What happens if you call `getAll()` but never subscribe?
4. Typing quickly in the search box sends one request per key press. Responses can arrive out of order. Which RxJS operators fix this, and how?
5. `switchMap` vs `mergeMap` vs `concatMap` vs `exhaustMap`: give one use case each.
6. When do you need to unsubscribe? Name two ways to do it (hint: `takeUntilDestroyed`, `toSignal`).
7. What is CORS? Why doesn't this setup need it in development, and what changes in production?

---

