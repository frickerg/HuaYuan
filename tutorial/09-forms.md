## Chapter 9: Forms

### Core concept: reactive forms

Angular has two form systems. **Reactive forms** are the standard one, comparable to react-hook-form: the form is an object in your class, and the template only connects inputs to it.

- A **`FormControl`** holds one field: its value, its validators and its state.
- A **`FormGroup`** groups controls into an object: `{ hanzi, pinyin, meaning }`.
- **`NonNullableFormBuilder.group({...})`** builds the group in a short syntax: `field: [initialValue, validators]`.
- In the template, `[formGroup]="form"` connects the `<form>`, and `formControlName="hanzi"` connects each input. Typing updates the control, and setting the control updates the input.
- **`Validators.required`, `Validators.maxLength(20)`** and the others run on every change. `form.invalid` is true while any control fails.
- **States:**
  - each control knows if it's `valid`, `dirty` (the value was changed) and `touched` (the user left the field);
  - show errors only once a field is `touched`, so users aren't scolded before they type;
  - `form.controls.hanzi.hasError('required')` tells you which rule failed.

```
form: FormGroup                     form.invalid, form.getRawValue()
 ├─ hanzi:   FormControl  ◄──────►  <input formControlName="hanzi">     required, maxLength(20)
 ├─ pinyin:  FormControl  ◄──────►  <input formControlName="pinyin">    required
 └─ meaning: FormControl  ◄──────►  <input formControlName="meaning">   required
               typing updates the control, setting the control updates the input
```

```
pristine, untouched ──user types──► dirty ──user leaves the field──► touched: show its errors now
```

**Typed forms (since Angular 14):** with `NonNullableFormBuilder`, TypeScript knows that `form.getRawValue()` is `{ hanzi: string; pinyin: string; meaning: string }`. That matches `CreateWord`, so it can go straight to the service. Before that, form values were typed `any`.

**Template-driven forms** (`[(ngModel)]` on each input) are the other system: less code, but the logic lives in the template, which makes them harder to test and to validate in complex cases. Prefer reactive forms in interviews.

**Signal forms** (`@angular/forms/signals`, stable since Angular 22): the newest option, a form built from a signal model. It's worth knowing they exist; reactive forms are still what most codebases and interviewers expect.
**Validation in two places:** the client validates for the user's comfort (instant feedback). The **server is the authority**, because anyone can call the API without your UI. Always show server errors too, such as our 409 for a duplicate word.

```
user ──► form validators ──► POST /api/words ──► Bean Validation + rules ──► saved
         instant feedback                        the authority
                                                       │ 400 or 409 (duplicate word)
         show the server's error in the form ◄─────────┘
```

**`CanDeactivateFn`** is a guard the router calls before *leaving* a route. Returning `false` cancels the navigation. Here it asks for confirmation when the form has unsaved changes.

### Steps

1. Create `src/app/words/word-form.ts`:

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
           this.form.markAsPristine(); // so the guard lets us leave
           this.router.navigate(['/words', word.id]);
         },
         error: (error: HttpErrorResponse) => this.serverError.set(error.error?.detail ?? 'Saving failed'),
       });
     }
   }
   ```

2. Create `src/app/words/unsaved-changes.guard.ts`:

   ```ts
   import { CanDeactivateFn } from '@angular/router';
   import { WordForm } from './word-form';

   export const unsavedChangesGuard: CanDeactivateFn<WordForm> = (component) =>
     !component.form.dirty || confirm('Discard your changes?');
   ```

3. Add the route in `app.routes.ts`, **before** `words/:id`. Otherwise "new" would be read as an id:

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

- "Add word" opens the form, and Save stays disabled until all three fields are filled.
- Saving 水 / shuǐ / water opens its detail page.
- Adding 茶 again shows "Word 茶 already exists" (the server's 409).
- Typing something and then clicking "Words" asks for confirmation.

### Quiz 9

1. Reactive vs template-driven forms: name two differences. Which would you pick in an interview, and why?
2. What does `NonNullableFormBuilder` change? What is the difference between `value` and `getRawValue()`?
3. How do you write a custom validator? And a cross-field validator, such as "password confirmation must match"?
4. Why validate on both the client and the server?
5. What does `dirty` mean compared with `touched`?
6. How would you stop a double submit if the user clicks Save twice quickly?

---

