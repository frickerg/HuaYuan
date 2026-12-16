import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, PathUnit } from '../core/api';
import { stepLabel } from '../shared/labels';

@Component({
  selector: 'app-path',
  imports: [RouterLink],
  template: `
    <div class="page narrow">
      <div class="eyebrow">Your learning path</div>
      <h1>HSK 1, one unit at a time</h1>
      <p class="muted">Every unit: introduction → vocabulary → grammar → conversation test. Pass a unit's conversation test (3 of 4 questions right) to open the next unit. You can take the test as soon as a unit is open, and retake it as often as you like.</p>
      <ol class="path">
        @for (u of units(); track u.id; let i = $index) {
          <li [class]="u.state.toLowerCase()">
            <div class="node">
              @switch (u.state) { @case ('COMPLETE') { ✓ } @case ('LOCKED') { 🔒 } @default { {{ u.position }} } }
            </div>
            <div class="panel body">
              <div class="row">
                <div>
                  <div class="eyebrow">Unit {{ u.position }}</div>
                  <h2>{{ u.title }}</h2>
                </div>
                <span class="spacer"></span>
                @switch (u.state) {
                  @case ('COMPLETE') { <span class="chip jade">Complete</span> }
                  @case ('CURRENT') { <span class="chip red">{{ step(u) }}</span> }
                  @case ('OPEN') { <span class="chip">Open · up next</span> }
                  @default { <span class="chip">Locked</span> }
                }
              </div>
              @if (u.state === 'CURRENT') {
                <div class="progress"><span [style.width.%]="u.total ? 100 * u.introduced / u.total : 0"></span></div>
                <p class="muted small">{{ u.introduced }} / {{ u.total }} introduced</p>
              }
              <p class="muted small">{{ u.wordCount ? u.wordCount + ' words · grammar · conversation' : 'The four tones, 20 tone pairs, tone changes' }}</p>
              @if (u.state === 'LOCKED') {
                <p class="small lock">
                  @if (i > 0 && units()[i - 1].dialogueId) { Pass the unit {{ u.position - 1 }} conversation test to open this unit. }
                  @else { Finish unit {{ u.position - 1 }} to open this unit. }
                </p>
              } @else {
                @if (u.dialogueId) {
                  <p class="small" [class.passed]="u.quizPassed">{{ u.quizPassed ? '✓ Conversation test passed' : 'Conversation test not passed yet' }}</p>
                }
                <div class="row">
                  <a class="btn" [routerLink]="['/units', u.id]">Open unit</a>
                  @if (u.dialogueId) {
                    <a class="btn" [class.jade]="u.quizPassed" [class.primary]="!u.quizPassed && u.state !== 'OPEN'"
                       [routerLink]="['/conversation', u.dialogueId]" [fragment]="u.quizPassed ? undefined : 'test'">
                      ▶ {{ u.quizPassed ? 'Conversation' : 'Conversation & test' }}</a>
                  }
                  @if (u.state === 'CURRENT' && u.currentStep !== 'QUIZ') { <a class="btn primary" routerLink="/session">Continue</a> }
                </div>
              }
            </div>
          </li>
        }
        <li class="finish">
          <div class="node">🎓</div>
          <div class="panel body"><h2>HSK 1 complete</h2><p class="muted small">All 500 words of HSK 3.0 level 1, with grammar and a conversation in every unit. Next stop: HSK 2.</p></div>
        </li>
      </ol>
    </div>`,
  styles: `
    .narrow { max-width: 720px; }
    .path { list-style: none; padding: 0; margin: 28px 0 0; position: relative; }
    .path::before { content: ''; position: absolute; left: 21px; top: 10px; bottom: 10px; width: 3px; background: var(--line); border-radius: 3px; }
    li { display: grid; grid-template-columns: 46px 1fr; gap: 18px; margin-bottom: 18px; position: relative; }
    .node { width: 46px; height: 46px; border-radius: 50%; display: grid; place-items: center; font-weight: 700;
            background: var(--card); border: 3px solid var(--line); z-index: 1; }
    .complete .node { background: var(--jade); border-color: var(--jade); color: var(--on-accent); }
    .current .node { background: var(--red); border-color: var(--red); color: var(--on-accent); box-shadow: 0 0 0 6px var(--red-soft); }
    .current .body { border-color: var(--red); }
    .locked .body, .open .body { background: var(--paper); box-shadow: none; }
    .locked .body { opacity: .7; }
    .lock { color: var(--ink-3); margin: 4px 0 0; }
    .passed { color: var(--jade); font-weight: 600; }
    .finish .body { background: var(--gold-soft); box-shadow: none; }
    .finish .node { background: var(--gold); border-color: var(--gold); }
    .body h2 { margin: 2px 0 8px; }
    .progress { margin: 6px 0 4px; }`,
})
export class PathPage {
  private readonly api = inject(Api);
  readonly units = signal<PathUnit[]>([]);
  constructor() { this.api.path().then(u => this.units.set(u)); }
  step(u: PathUnit) { return u.currentStep ? stepLabel[u.currentStep] : ''; }
}
