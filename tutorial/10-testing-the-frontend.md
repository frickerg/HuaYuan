## Chapter 10: Testing the frontend

### Core concept: testing with TestBed

**Vitest** runs the tests (`npm test`), and the API is the Jest one you know: `describe`, `it`, `expect`, `beforeEach`, `vi.fn()`. The Angular-specific part is **`TestBed`**, which has no Jest equivalent. It builds a small Angular app for one test, so that a component can be created, rendered into a real DOM (jsdom) and inspected:

- **`TestBed.configureTestingModule({ imports, providers })`** declares what exists in this mini-app: the component under test, and the providers it needs, such as the router or a fake service.
- **`TestBed.createComponent(WordCard)`** creates the component and returns a **fixture**:
  - `fixture.nativeElement` is the rendered DOM element, which you query with `querySelector` and `textContent`;
  - `fixture.componentInstance` is the class instance;
  - `fixture.componentRef.setInput('word', tea)` sets an input, the way a parent would.
- **Rendering is explicit:** call `fixture.detectChanges()` to update the DOM after a change, or `await fixture.whenStable()` to also wait for async work to finish.
- **`TestBed.inject(X)`** gets a service from the test injector.
- **Faking dependencies:** `{ provide: WordService, useValue: fakeService }` tells the injector to hand out your fake instead of the real class. This is dependency injection paying off in tests, just like `@MockitoBean` in Spring.
- **HTTP:** with `provideHttpClientTesting()`, `HttpClient` sends nothing. **`HttpTestingController`** lets you check which request was made (`expectOne(url)`) and answer it with fake data (`flush(data)`).

**What to test:** components through their DOM (what the user sees and clicks), services through the HTTP calls they make. Don't test Angular itself.

```
TestBed: a mini Angular app for one test
  imports:   [WordCard]                                  the component under test
  providers: [{ provide: WordService, useValue: fake }]  fakes instead of real services
      │
      ▼ TestBed.createComponent(WordCard)
fixture
  componentRef.setInput('word', tea) ──► detectChanges() ──► nativeElement (jsdom) ──► expect(...)

HTTP in a service test:
  service.getAll().subscribe(...) ──► HttpClient ──► HttpTestingController   nothing leaves
                                                       │ expectOne('/api/words')
  the subscriber receives [tea] ◄──── flush([tea]) ────┘
```

### Steps

1. `src/app/words/word-card.spec.ts`:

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

     afterEach(() => http.verify()); // fails if an unexpected request was sent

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

4. Exercise: test `WordList`.
   - Provide a fake `WordService` with `{ provide: WordService, useValue: { getAll: () => of([...]), delete: () => of(undefined) } }`.
   - Check that it renders one card per word.
   - Check that clicking Delete removes a card.

### Check

```bash
npm test          # all green
npm run build     # no errors or budget warnings
```

### Quiz 10

1. How do you set a signal input in a test? How do you trigger and assert an output?
2. Why mock `WordService` in a component test instead of mocking `HttpClient`?
3. What does `http.verify()` protect you from?
4. `detectChanges()` vs `whenStable()`?
5. What would you **not** unit-test in a timed interview task?

---

