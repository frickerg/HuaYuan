## Kapitel 9: Formulare

*Folge 9: Das Bittgesuch*

**Was bisher geschah:** Jedes Wort hat eine Adresse. Cha sucht den verbannten Shui, doch neue Bewohner kommen bisher nur per `curl` in den Palast.

Drei Felder. Hanzi. Pinyin. Meaning.

Chas Hand zittert, ein Tropfen Tinte fällt aufs Papier. Sie hat ihn nur einen Augenblick lang gesehen, und doch weiss sie, wie man ihn schreibt.

**In dieser Folge:** Ein Formular, das sofort Rückmeldung gibt, dem Server das letzte Wort überlässt und nachfragt, bevor Eingaben verworfen werden.

### Kernkonzept: Reactive Forms, die Kunst des Bittgesuchs

Angular hat zwei klassische Formularsysteme. **Reactive Forms** sind der Standard, vergleichbar mit react-hook-form: Das Formular ist ein Objekt in der Klasse, und das Template verbindet nur die Eingabefelder damit.

- Ein **`FormControl`** verwaltet ein Feld: Wert, Validatoren, Zustand.
- Eine **`FormGroup`** fasst mehrere zu einem Objekt zusammen: `{ hanzi, pinyin, meaning }`.
- **`NonNullableFormBuilder.group({...})`** baut die Gruppe in Kurzschreibweise: `feld: [startwert, validatoren]`.
- Im Template verbindet `[formGroup]="form"` das `<form>` und `formControlName="hanzi"` jedes Eingabefeld. Eine Eingabe aktualisiert das Control, und eine Änderung am Control aktualisiert das Feld.
- **`Validators.required`, `Validators.maxLength(20)`** und weitere laufen bei jeder Änderung. `form.invalid` ist `true`, solange auch nur ein Control ungültig ist.

```
form: FormGroup                     form.invalid, form.getRawValue()
 ├─ hanzi:   FormControl  ◄──────►  <input formControlName="hanzi">     required, maxLength(20)
 ├─ pinyin:  FormControl  ◄──────►  <input formControlName="pinyin">    required
 └─ meaning: FormControl  ◄──────►  <input formControlName="meaning">   required
               Eine Eingabe ändert das Control, das Control ändert das Feld
```

**Wann darf ein Formular meckern?** Ein guter Schreiber räuspert sich nicht, bevor der erste Strich gesetzt ist. Deshalb kennt jedes Control seinen Zustand: `valid`, `dirty` (der Wert wurde geändert) und `touched` (das Feld wurde verlassen). Fehler erscheinen am besten erst, wenn ein Feld `touched` ist. Welche Regel verletzt wurde, verrät `form.controls.hanzi.hasError('required')`.

```
pristine, untouched ──Eingabe──► dirty ──Feld wird verlassen──► touched: jetzt Fehler anzeigen
```

**Typed Forms (seit Angular 14):** Mit `NonNullableFormBuilder` weiss TypeScript, dass `form.getRawValue()` den Typ `{ hanzi: string; pinyin: string; meaning: string }` hat. Das passt genau auf `CreateWord` und kann direkt an den Service gehen. Vorher waren Formularwerte `any`.

### Die beiden anderen Schreibschulen

- **Template-driven Forms** (`[(ngModel)]` an jedem Feld) sind das zweite klassische System. Sie brauchen weniger Code, aber die Logik steckt im Template. Das erschwert das Testen und wird bei komplizierter Validierung unhandlich. Im Interview sind Reactive Forms die bessere Wahl.
- **Signal Forms** (`@angular/forms/signals`, stabil seit Angular 22) sind die neueste Variante: ein Formular auf Basis eines Signal-Modells. Es genügt, sie dem Namen nach zu kennen. In den meisten Projekten und Interviews werden weiterhin Reactive Forms erwartet.

### Kernkonzept: Zwei Prüfer, eine Entscheidung

Der Schreiber im Spiegelpalast prüft das Gesuch aus Höflichkeit, damit es sofort eine Rückmeldung gibt. **Massgebend ist der Server**, denn die API lässt sich auch ganz ohne die Oberfläche aufrufen. Deshalb gehören auch seine Fehler ins Formular, etwa der `409` für ein doppeltes Wort. Ob es 茶 schon gibt, weiss nur das Archiv jenseits des Flusses.

```
User ──► Validatoren im Formular ──► POST /api/words ──► Bean Validation + Regeln ──► gespeichert
         sofortige Rückmeldung                           hier wird entschieden
                                                               │ 400 oder 409 (doppeltes Wort)
         den Fehler des Servers im Formular zeigen ◄───────────┘
```

### Kernkonzept: «Wirklich verlassen?»

Cha steht auf, das Gesuch halb beschrieben. Da legt sich eine Hand auf die Türklinke. «Wollt Ihr wirklich gehen?», fragt der Wächter. «Es wäre alles verloren.»

Der Wächter heisst **`CanDeactivateFn`**. Diesen Guard ruft der Router auf, bevor eine Route *verlassen* wird. Gibt er `false` zurück, wird die Navigation abgebrochen. Hier fragt er nach, wenn das Formular ungespeicherte Änderungen enthält.

### Schritte

1. `src/app/words/word-form.ts` anlegen:

   ```ts
   import { HttpErrorResponse } from '@angular/common/http';
   import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
   import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
   import { Router } from '@angular/router';
   import { WordService } from './word.service';

   @Component({
     selector: 'app-word-form',
     imports: [ReactiveFormsModule],
     changeDetection: ChangeDetectionStrategy.OnPush,
     template: `
       <form [formGroup]="form" (ngSubmit)="save()">
         <label>Hanzi <input formControlName="hanzi" /></label>
         <label>Pinyin <input formControlName="pinyin" /></label>
         <label>Meaning <input formControlName="meaning" /></label>

         @if (form.controls.hanzi.touched && form.controls.hanzi.hasError('required')) {
           <p class="error">Hanzi is required.</p>
         }
         @if (serverError()) {
           <p class="error">{{ serverError() }}</p>
         }

         <button type="submit" [disabled]="form.invalid">Save</button>
       </form>
     `,
     styles: `
       form { display: flex; flex-direction: column; gap: 0.5rem; max-width: 20rem; }
       .error { color: crimson; }
     `,
   })
   export class WordForm {
     private readonly wordService = inject(WordService);
     private readonly router = inject(Router);

     readonly form = inject(NonNullableFormBuilder).group({
       hanzi: ['', [Validators.required, Validators.maxLength(20)]],
       pinyin: ['', Validators.required],
       meaning: ['', Validators.required],
     });

     protected readonly serverError = signal<string | null>(null);

     protected save(): void {
       this.wordService.create(this.form.getRawValue()).subscribe({
         next: (word) => {
           this.form.markAsPristine(); // damit der Guard nicht nachfragt
           this.router.navigate(['/words', word.id]);
         },
         error: (error: HttpErrorResponse) => this.serverError.set(error.error?.detail ?? 'Saving failed'),
       });
     }
   }
   ```

2. `src/app/words/unsaved-changes.guard.ts` anlegen:

   ```ts
   import { CanDeactivateFn } from '@angular/router';
   import { WordForm } from './word-form';

   export const unsavedChangesGuard: CanDeactivateFn<WordForm> = (component) =>
     !component.form.dirty || confirm('Discard your changes?');
   ```

3. Die Route in `app.routes.ts` ergänzen, und zwar **vor** `words/:id`. Sonst gilt «new» weiterhin als Id:

   ```ts
   import { unsavedChangesGuard } from './words/unsaved-changes.guard';
   // ...
   {
     path: 'words/new',
     loadComponent: () => import('./words/word-form').then((m) => m.WordForm),
     canDeactivate: [unsavedChangesGuard],
   },
   ```

### Check

Der Pinsel ist frisch, das Papier ist leer. Es gibt nur einen Namen, der hier stehen darf.

- «Add word» öffnet das Formular. «Save» bleibt gesperrt, bis alle drei Felder ausgefüllt sind.
- Nach dem Speichern von 水 / shuǐ / water erscheint die Detailseite. Sofern vorher niemand sonst eingetragen wurde, trägt er die **Nummer 11**, den Platz direkt neben 茶.
- Beim Versuch, 茶 noch einmal anzulegen, erscheint «Word 茶 already exists», der `409` vom Server. Auch die Doppelgängerin hat es also wieder versucht.
- Nach einer Eingabe löst ein Klick auf «Words» die Nachfrage des Guards aus.

«Ihr habt mich gerufen», sagt eine Stimme hinter ihr. Cha dreht sich nicht um. Noch nicht. Zuerst liest sie das Register: 茶, Nummer 10. 水, Nummer 11. Dann erst lässt sie den Pinsel fallen.

### Quiz 9

1. Reactive und Template-driven Forms: Welche zwei Unterschiede gibt es? Was passt im Interview besser, und warum?
2. Was ändert `NonNullableFormBuilder`? Was ist der Unterschied zwischen `value` und `getRawValue()`?
3. Wie entsteht ein eigener Validator? Und einer, der mehrere Felder vergleicht, etwa «Die Passwörter müssen übereinstimmen»?
4. Warum wird auf dem Client *und* auf dem Server validiert?
5. Was bedeutet `dirty`, was `touched`?
6. Wie lässt sich doppeltes Absenden verhindern, wenn zweimal schnell auf «Save» geklickt wird?

---

**Vorschau:** Das Glück dauert eine Nacht. Am Morgen hängt am Tor ein Erlass des Kanzlers: Auch der Spiegelpalast muss zur Prüfung antreten. Prinz An lässt daraufhin eine Bühne aufbauen, kaum grösser als ein Teetablett. Weiter mit [Folge 10: Das Frontend testen](10-testing-the-frontend.md).
