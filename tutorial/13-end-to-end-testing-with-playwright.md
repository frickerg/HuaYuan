## Kapitel 13: End-to-End-Tests mit Playwright

*Folge 13: Der Tod der Cha*

**Was bisher geschah:** Ein Mädchen ohne Vergangenheit fand im Palast einen Namen, eine Adresse und ihre grosse Liebe. Kanzler Wu will sie auslöschen. Der Erlass gilt der Nummer 2, und heute wird er vollstreckt.

Schnee fällt auf den Hof. Cha tritt vor, ganz in Weiss. Shui muss von vier Wachen gehalten werden.

«Meisterin Lin», sagt Kanzler Wu sanft. «Euer Werk. Eure Hand.»

Lin Yu verneigt sich. Neben ihr steht eine Gestalt ohne Gesicht, die nie müde wird, nie zögert und jeden Klick ausführt: **Playwright**.

«Er wird es tun», sagt sie, und niemand hört, wie ihre Stimme bricht.

**In dieser Folge:** 茶 wird gelöscht.

Dieses Finale läuft anders als die übrigen Folgen. Setup und Konzepte sind vorgegeben, dazu kommt ein genauer Auftrag. Den Test selbst zu schreiben, ist diesmal die Aufgabe. Ganz am Ende steht eingeklappt eine Lösung, am besten aber erst nach einem eigenen Versuch.

### Kernkonzept: End-to-End-Tests, das Stück auf der grossen Bühne

Das Schattentheater aus Folge 10 genügt für diesen Auftritt nicht. Die Vitest-Tests rendern eine Component in jsdom, einem nachgebauten DOM ohne Layout, ohne echte Eingaben und ohne echtes Netzwerk. **End-to-End-Tests (E2E)** steuern einen echten Browser durch die echte App, so wie ein Mensch. Sie finden, was Unit-Tests nicht erkennen können: Fehler im Routing oder im Proxy, ein fremdes Widget, das anders rendert als gedacht, CSS, das einen Button verdeckt.

Dafür sind sie langsamer und schwerer zu debuggen. Deshalb gibt es nur wenige davon, für die wichtigsten Abläufe. Es ist die **Testpyramide** aus Kapitel 5: viele Unit-Tests, einige Integrationstests, eine Handvoll E2E-Tests an der Spitze.

```
                      Vitest (Kapitel 10)               Playwright (dieses Kapitel)
läuft in              jsdom: DOM-Attrappe, kein Layout  echtem Chromium, Firefox oder WebKit
prüft                 eine Component, einen Service     die ganze App, über ihre UI
Netzwerk              HttpTestingController             echtes Backend oder page.route-Mocks
Tempo                 Millisekunden                     Sekunden
```

### Kernkonzept: Die vier Tugenden des Gesichtslosen

Playwright ist heute das übliche Werkzeug dafür, die wichtigste Alternative ist Cypress. Vier Tugenden zeichnen es aus:

- **Locators** finden Elemente so, wie ein Mensch sie findet, also über Rolle und sichtbaren Namen statt über CSS-Klassen: `page.getByRole('button', { name: 'Save' })`, `page.getByPlaceholder('Search')`, `page.getByText('茶')`. Klassen wie `.dx-data-row` gehören zur Library und können sich mit jedem Update ändern. Rollen und Beschriftungen gehören zur sichtbaren Oberfläche. Mit `locator.filter({ hasText: '茶' })` lässt sich eine Liste eingrenzen.
- **Auto-Waiting:** Jede Aktion (`click`, `fill`) wartet, bis das Element bereit ist, bei einem Klick also sichtbar, aktiv und nicht mehr in Bewegung. Und jede Web-First Assertion (`await expect(locator).toHaveCount(2)`) wird so lange wiederholt, bis sie erfüllt ist oder die Zeit abläuft. `waitForTimeout` ist so gut wie nie nötig. Wenn doch, liegt das Problem meist woanders.
- **Isolation:** Jeder Test erhält einen frischen **Browser Context**, ein sauberes Profil ohne Cookies und Storage. So beeinflussen sich die Tests nicht gegenseitig.
- **Kontrolle über das Netzwerk:** `page.route('**/api/words*', route => route.fulfill({ json: [...] }))` fängt einen Request im Browser ab und beantwortet ihn, das Backend wird nicht gebraucht. Mit `page.waitForRequest(...)` lässt sich prüfen, ob ein Request wirklich abgeschickt wurde.

An dieser Stelle hebt der alte Flyway in der letzten Reihe eine Augenbraue.

**Gemockte API oder echtes Backend?** Das ist die Frage, an der in dieser Folge ein Leben hängt.

| | Dafür | Dagegen |
|---|---|---|
| **Gemockt** (`page.route`) | schnell, keine Datenbank, die Daten sind genau festgelegt | beweist nicht, dass Frontend und Backend zusammenpassen |
| **Echtes Backend** | beweist, dass alles zusammenspielt | Testdaten müssen angelegt und hinterher aufgeräumt werden |

Viele Teams machen beides: überwiegend gemockte E2E-Tests, dazu ein paar «Smoke-Tests» durch den ganzen Stack.

```
gemockt     Browser ─► Angular :4200 ─► GET /api/words ─► page.route antwortet mit Testdaten
                                                           (Spring erfährt nie davon)
echt        Browser ─► Angular :4200 ─► GET /api/words ─► Proxy ─► Spring :8080 ─► Datenbank
```

### Setup

1. In `frontend/`:

   ```bash
   npm init playwright@latest
   ```

   Die Antworten: TypeScript, Tests in `e2e`, kein GitHub-Actions-Workflow, Browser installieren ja. Danach gibt es eine `playwright.config.ts` und einen Beispieltest in `e2e/`, der gelöscht werden kann.

2. In `playwright.config.ts` die Base-URL eintragen und den Dev-Server von Playwright starten lassen:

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

   Damit die Tests während der Arbeit schnell bleiben, werden die Projekte `firefox` und `webkit` auskommentiert, nur `chromium` bleibt.

3. In der `package.json` das Script `"e2e": "playwright test"` ergänzen. Die Unit-Tests berücksichtigen nur `src/`, der Ordner `e2e/` kommt Vitest also nicht in die Quere.

Nützliche Befehle:

```bash
npx playwright test --ui           # Watch-Modus mit Zeitleiste für jeden Schritt
npx playwright codegen localhost:4200   # zeichnet Klicks auf und schreibt die Locators dazu
npx playwright show-report         # der HTML-Report, mit Traces fehlgeschlagener Tests
```

### Der Erlass: 茶 löschen

Der Kanzler entrollt das Dokument und liest vor. Gesucht ist `e2e/word-list.spec.ts` mit einem einzigen Test, **"deletes a word from the grid"**, gegen eine **gemockte API**. Das Backend muss dafür nicht laufen.

1. **Arrange:** `GET /api/words` wird gemockt und liefert zwei Wörter: 茶 (Id 2, chá, tea) und 水 (Id 11, shuǐ, water). `DELETE /api/words/2` wird mit `204` beantwortet. Jeder andere Request an `/api` soll den Test scheitern lassen, damit ein Tippfehler in einer URL nicht unbemerkt bleibt.
2. **Act:** `/words` öffnen, in der Zeile von 茶 auf «Delete» klicken und im Dialog von DevExtreme bestätigen.
3. **Assert:**
   - Vor dem Löschen zeigt das Grid zwei Datenzeilen.
   - Ein `DELETE`-Request ging an `/api/words/2`, und zwar genau einer.
   - Nach dem Löschen ist die Zeile von 茶 weg, die von 水 noch da, und die Zusammenfassung lautet «1 words».

**Die Bedingungen des Hofes:**

- Locators suchen über Rolle, Text oder Placeholder. CSS-Klassen von DevExtreme sind nur erlaubt, wenn es nicht anders geht, und dann mit einem Kommentar zur Begründung.
- Kein `waitForTimeout`.
- Nach dem Löschen lädt das Grid neu. Bei diesem zweiten `GET` muss der Mock die richtigen Daten liefern, er braucht also ein Gedächtnis.

**Zugeflüsterte Hinweise, falls es stockt:**

- `codegen` und der Locator-Picker im UI-Modus zeigen, welche Rollen DevExtreme dem Grid, den Zeilen, dem Delete-Link und den Buttons im Dialog gibt.
- `waitForRequest` muss **vor** dem Klick starten, der den Request auslöst. Das `await` darauf folgt danach. Sonst ist der Request womöglich schon vorbei, bevor darauf gewartet wird.
- `route.request().method()` verrät, ob ein abgefangener Request ein `GET` oder ein `DELETE` ist.

**Bonus für Unermüdliche:**

- **Suche:** «tea» im Suchfeld schickt `GET /api/words?q=tea`. Der Query-Parameter lässt sich mit `new URL(request.url()).searchParams` prüfen.
- **Guard für ungespeicherte Änderungen:** Auf `/words/new` ein Hanzi eingeben und auf «Words» klicken. Der Guard verwendet das native `confirm()` des Browsers, das sich mit `page.once('dialog', d => d.dismiss())` behandeln lässt. Nach dem Ablehnen muss das Formular noch offen sein, nach dem Bestätigen nicht mehr.

### Check

Der Gesichtslose hebt die Hand. Cha schliesst die Augen.

```bash
npm run e2e        # grün, bei gestopptem Backend
```

Der Kanzler ist misstrauisch, und er hat recht: Ein Test, der nie rot war, beweist wenig. Deshalb wird die App nun absichtlich beschädigt. In `word.service.ts` wird die URL zum Löschen zu `/api/word/${id}`. Der Test muss rot werden, mit einer verständlichen Meldung. Danach wird die Änderung rückgängig gemacht.

`204`. Die Zeile von 茶 ist leer. «1 words», meldet das Gitter. Shuis Schrei hallt über den Fluss. Kanzler Wu schlägt den Fächer zu, lächelt und geht. Er blickt nicht zurück. Hätte er es getan, wäre ihm vielleicht aufgefallen, dass der Frühlingspalast die ganze Zeit im Dunkeln lag.

### Quiz 13

1. Warum `getByRole` statt CSS-Selektoren? Wann ist eine `data-testid` die richtige Wahl?
2. Was ist Auto-Waiting, und warum macht es `waitForTimeout` zum Anti-Pattern?
3. Gemockte API oder echtes Backend in E2E-Tests: Welchen Vorteil und welches Risiko hat jede Variante? Wie lassen sich für einen Test durch den ganzen Stack Daten anlegen und aufräumen?
4. Warum muss `waitForRequest` vor dem Klick starten?
5. Ein Test läuft lokal durch und scheitert in der CI bei jedem zehnten Lauf. Wie lässt sich die Ursache finden? Was zeigt der Trace?
6. Wo steht ein E2E-Test in der Testpyramide, und welche Abläufe von HuaYuan verdienen einen?

<details>
<summary>Eine Lösung (am besten erst nach einem eigenen Versuch)</summary>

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

  // Playwright prüft Routen in umgekehrter Reihenfolge der Registrierung: Dieses Auffangnetz kommt zuletzt.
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
    words = words.filter((w) => w.id !== 2); // das Neuladen des Grids muss die Änderung sehen
    return route.fulfill({ status: 204 });
  });

  await page.goto('/words');

  // Der Filter auf die Hanzi lässt nur Datenzeilen übrig, nicht Kopf- oder Summenzeile.
  const dataRows = page.getByRole('row').filter({ hasText: /茶|水/ });
  const teaRow = page.getByRole('row').filter({ hasText: '茶' });
  await expect(dataRows).toHaveCount(2);

  const deleteRequest = page.waitForRequest((r) => r.method() === 'DELETE');
  // Prüf die Rolle mit codegen: Je nach Version rendert DevExtreme die Delete-Aktion
  // als Link oder als Button.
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

Gute Argumente fürs Interview:

- Der Mock hat ein Gedächtnis, deshalb sieht das Neuladen nach dem Löschen die Änderung.
- Das Auffangnetz macht aus einem unbekannten Request einen Fehler, statt ihn unbemerkt zu lassen.
- `waitForRequest` startet vor dem Klick.
- Jede Assertion auf der Seite ist ein `await expect(...)`, das von selbst wiederholt wird. Deshalb steht nirgends ein Sleep.

</details>

---

### Letzte Szene

Drei Tage später, im Archiv.

«Ihr habt sie getötet.» Shuis Stimme ist kaum noch zu hören.

«Das Backend war gestoppt», sagt Lin Yu.

Er hebt den Kopf.

«Kein Request hat je den Fluss überquert. `page.route` hat ihn abgefangen und mit `204` geantwortet. Der ganze Hof sah eine Bühne, auf der zwei Schauspieler standen: eine Cha mit der Nummer 2 und ein Shui mit der Nummer 11.» Sie schlägt das Register auf und dreht es zu ihm. «Der Kanzler hat das alte Register gelesen. Er hat nie nachgesehen, welche Nummer sie im Archiv trägt.»

Meister Flyway legt den Pinsel ab. «V2», sagt er. «Letzte Zeile. Checksumme unverändert.»

Nummer 10. 茶.

Hinter den Regalen klirrt eine Schale. Es duftet, zum ersten Mal in diesem Palast, nach frischem Tee.

*Ende der ersten Staffel.*

---

**Nach dem Abspann:** Der Palast startet neu. Cha schlägt die Augen auf, denn sie steht in der Chronik und kehrt jeden Morgen zurück. Sie greift neben sich, und der Platz ist leer. H2 hat die Nummer 11 vergessen. In ihrer Hand liegt ein Zettel in Lin Yus Schrift: *Sucht PostgreSQL. Es vergisst niemanden.*

Die zweite Staffel beginnt in der [TODO.md](../TODO.md), Aufgabe 1.
