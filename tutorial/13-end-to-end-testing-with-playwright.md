## Chapter 13: End-to-end testing with Playwright

This chapter is different: you get the setup and the concepts, then a precise spec for one test to write yourself. A solution is at the end, folded away; try without it first.

### Core concept: where end-to-end tests fit

Your Vitest tests render one component in jsdom, a fake DOM with no layout, no real events and no real network. **End-to-end (e2e) tests** drive a real browser through the real app, the way a user does. They catch what unit tests can't: routing, the proxy, a third-party widget that renders differently than you thought, CSS that hides a button. They are slower and harder to debug, so you write few of them, for the flows that matter most. That's the **testing pyramid**: many unit tests, some integration tests, a few e2e tests.

```
                      Vitest (chapter 10)               Playwright (this chapter)
runs in               jsdom: fake DOM, no layout        a real Chromium, Firefox or WebKit
covers                one component or service          the whole app, through its UI
network               HttpTestingController             real backend, or page.route mocks
speed                 milliseconds                      seconds
```

Playwright is the standard tool for this now (Cypress is the main alternative). Its key ideas:

- **Locators** find elements the way a user does, by role and accessible name, rather than by CSS class: `page.getByRole('button', { name: 'Save' })`, `page.getByPlaceholder('Search')`, `page.getByText('茶')`. Classes like `.dx-data-row` belong to the library and can change in any update; roles and labels are part of what the user sees. Use `locator.filter({ hasText: '茶' })` to narrow a list down.
- **Auto-waiting:** every action (`click`, `fill`) waits until the element is visible, enabled and stable, and every web-first assertion (`await expect(locator).toHaveCount(2)`) retries until it passes or times out. You almost never need `waitForTimeout`; if you do, something is wrong.
- **Isolation:** each test gets a fresh **browser context**, a clean profile with no cookies or storage, so tests don't leak into each other.
- **Network control:** `page.route('**/api/words*', route => route.fulfill({ json: [...] }))` intercepts a request in the browser and answers it, so the test doesn't need the backend. `page.waitForRequest(...)` lets you assert that a request was really sent.

**Mocked API or real backend?** With `page.route`, the test is fast, needs no database and controls the data exactly, but it doesn't prove the frontend and backend agree. Against the real backend, it proves the whole stack works, but you have to manage test data (seed it, and clean up what tests create). Many teams do both: mostly mocked e2e tests, plus a few full-stack "smoke" tests.

```
mocked      browser ─► Angular :4200 ─► GET /api/words ─► page.route answers with test data
                                                           (Spring never sees it)
real stack  browser ─► Angular :4200 ─► GET /api/words ─► proxy ─► Spring :8080 ─► database
```

### Setup

1. In `frontend/`:

   ```bash
   npm init playwright@latest
   ```

   Answer: TypeScript, tests in `e2e`, no GitHub Actions workflow, and yes to installing the browsers. It creates `playwright.config.ts` and an example test in `e2e/`, which you can delete.

2. In `playwright.config.ts`, set the base URL and let Playwright start the dev server:

   ```ts
   use: {
     baseURL: 'http://localhost:4200',
     trace: 'on-first-retry',
   },
   webServer: {
     command: 'npm start',
     url: 'http://localhost:4200',
     reuseExistingServer: !process.env.CI,
   },
   ```

   To keep things fast while you work, comment out the `firefox` and `webkit` projects and keep `chromium`.

3. Add a script to `package.json`: `"e2e": "playwright test"`. The unit tests only look in `src/`, so Vitest won't pick up the `e2e/` folder.

Useful commands:

```bash
npx playwright test --ui           # watch mode with a timeline of every step
npx playwright codegen localhost:4200   # click around, and it writes locators for you
npx playwright show-report         # the HTML report, with traces of failed tests
```

### Your task: test deleting a word from the grid

Write `e2e/word-list.spec.ts` with one test, **"deletes a word from the grid"**, against a **mocked API** (the backend doesn't need to run):

1. **Arrange:** mock `GET /api/words` to return two words, 茶 (id 2, chá, tea) and 水 (id 11, shuǐ, water). Mock `DELETE /api/words/2` to answer `204`. Any other request to `/api` should fail the test, so that a typo in a URL can't pass silently.
2. **Act:** open `/words`, then click "Delete" in the row of 茶 and confirm in the DevExtreme dialog.
3. **Assert:**
   - before deleting, the grid shows two data rows;
   - a `DELETE` request was sent to `/api/words/2`, and only that one;
   - after deleting, the row of 茶 is gone, the row of 水 is still there, and the summary reads "1 words".

Constraints:

- Use role, text or placeholder locators. Avoid DevExtreme's CSS classes except where there's no alternative, and say in a comment why.
- No `waitForTimeout`.
- The grid reloads after a delete. Your mock must return the right data on that second `GET`, so it needs some state.

Hints, if you're stuck:

- Use `codegen` or the UI mode's locator picker to see what roles DevExtreme gives the grid, its rows, the Delete link and the dialog buttons.
- Start `waitForRequest` **before** the click that triggers the request, then `await` it afterwards. Otherwise the request can happen before you start listening.
- `route.request().method()` tells you whether a matched request is a `GET` or a `DELETE`.

Bonus, if you have time:

- **Search:** typing "tea" in the search box sends `GET /api/words?q=tea`. Assert on the query parameter with `new URL(request.url()).searchParams`.
- **Unsaved changes guard:** on `/words/new`, type a hanzi and click "Words". The guard uses the browser's native `confirm()`: handle it with `page.once('dialog', d => d.dismiss())` and check you stay on the form, then accept it and check you've left.

### Check

```bash
npm run e2e        # green, with the backend stopped
```

Then break the app on purpose to make sure the test can fail: in `word.service.ts`, change the delete URL to `/api/word/${id}`. The test must go red with a clear message. Undo the change.

### Quiz 13

1. Why prefer `getByRole` to CSS selectors? When is a `data-testid` the right choice?
2. What is auto-waiting, and why does it make `waitForTimeout` an anti-pattern?
3. Mocked API vs real backend in e2e tests: one advantage and one risk of each. How would you seed and clean up data for a full-stack test?
4. Why must `waitForRequest` start before the click?
5. A test passes locally and fails in CI once in ten runs. How do you investigate? What does the trace show you?
6. Where does an e2e test sit in the testing pyramid, and which flows of HuaYuan would you cover with one?

<details>
<summary>A solution</summary>

```ts
import { expect, test } from '@playwright/test';

type Word = { id: number; hanzi: string; pinyin: string; meaning: string };

test('deletes a word from the grid', async ({ page }) => {
  let words: Word[] = [
    { id: 2, hanzi: '茶', pinyin: 'chá', meaning: 'tea' },
    { id: 11, hanzi: '水', pinyin: 'shuǐ', meaning: 'water' },
  ];
  const unexpected: string[] = [];
  let deleteCount = 0;

  // Playwright tries routes in reverse order of registration, so this catch-all runs last.
  await page.route('**/api/**', (route) => {
    unexpected.push(`${route.request().method()} ${route.request().url()}`);
    return route.abort();
  });
  await page.route('**/api/words', (route) =>
    route.request().method() === 'GET' ? route.fulfill({ json: words }) : route.fallback(),
  );
  await page.route('**/api/words/2', (route) => {
    if (route.request().method() !== 'DELETE') return route.fallback();
    deleteCount++;
    words = words.filter((w) => w.id !== 2); // the grid's reload must see the change
    return route.fulfill({ status: 204 });
  });

  await page.goto('/words');

  // Filtering on the hanzi keeps only data rows, not the header or summary rows.
  const dataRows = page.getByRole('row').filter({ hasText: /茶|水/ });
  const teaRow = page.getByRole('row').filter({ hasText: '茶' });
  await expect(dataRows).toHaveCount(2);

  const deleteRequest = page.waitForRequest((r) => r.method() === 'DELETE');
  // Check the role with codegen: depending on the version, DevExtreme renders the Delete
  // action as a link or as a button.
  await teaRow.getByRole('link', { name: 'Delete' }).click();
  await page.getByRole('button', { name: 'Yes' }).click();

  expect(new URL((await deleteRequest).url()).pathname).toBe('/api/words/2');
  await expect(teaRow).toHaveCount(0);
  await expect(dataRows).toHaveCount(1);
  await expect(page.getByText('1 words')).toBeVisible();
  expect(deleteCount).toBe(1);
  expect(unexpected).toEqual([]);
});
```

Things worth saying about it in an interview: the mock holds state, so the reload after the delete sees the change; the catch-all turns an unknown request into a failure instead of a hang; `waitForRequest` starts before the click; and every assertion on the page is a retrying `await expect(...)`, so there is no sleep anywhere.

</details>
