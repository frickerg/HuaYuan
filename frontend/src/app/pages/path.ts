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
      <p class="muted">Every unit: introduction → vocabulary → grammar → conversation. A unit is complete when its grammar step is done, and your study sessions then move on to the next one. You can open any unit at any time to read ahead or listen to its conversation: browsing never changes your progress.</p>
      <ol class="path">
        @for (u of units(); track u.id) {
          <li [class]="u.state.toLowerCase()">
            <div class="node">
              @switch (u.state) { @case ('COMPLETE') { ✓ } @case ('UPCOMING') { {{ u.position }} } @default { {{ u.position }} } }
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
                  @default { <span class="chip">Coming up</span> }
                }
              </div>
              @if (u.state === 'CURRENT') {
                <div class="progress"><span [style.width.%]="u.total ? 100 * u.introduced / u.total : 0"></span></div>
                <p class="muted small">{{ u.introduced }} / {{ u.total }} introduced</p>
              }
              <p class="muted small">{{ u.wordCount ? u.wordCount + ' words · grammar · conversation' : 'The four tones, 20 tone pairs, tone changes' }}</p>
              <div class="row">
                  <a class="btn" [routerLink]="['/units', u.id]">Open unit</a>
                  @if (u.dialogueId) {
                    <a class="btn jade" [routerLink]="['/conversation', u.dialogueId]">▶ Conversation</a>
                  }
                  @if (u.state === 'CURRENT') { <a class="btn primary" routerLink="/session">Continue</a> }
                </div>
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
    .complete .node { background: var(--jade); border-color: var(--jade); color: #fff; }
    .current .node { background: var(--red); border-color: var(--red); color: #fff; box-shadow: 0 0 0 6px var(--red-soft); }
    .current .body { border-color: var(--red); }
    .upcoming .body { background: var(--paper); box-shadow: none; }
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
