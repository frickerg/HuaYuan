import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, Stats } from '../core/api';
import { relativeDay, stepLabel } from '../shared/labels';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink],
  template: `
    @if (stats(); as s) {
      <div class="page">
        <section class="hero panel">
          <div class="hero-text">
            <div class="eyebrow">Unit {{ s.currentUnitId }} · {{ label(s) }}</div>
            <h1>{{ s.currentUnitTitle }}</h1>
            @if (s.currentStep === 'QUIZ') {
              <p class="muted">All cards of this unit are introduced. Listen to its conversation and pass the test (3 of 4 right) to open the next unit. Your reviews keep going meanwhile.</p>
            } @else if (s.currentStep !== 'DONE') {
              <div class="progress"><span [style.width.%]="pct(s)"></span></div>
              <p class="muted small">{{ s.stepIntroduced }} of {{ s.stepTotal }} cards introduced in this step</p>
            } @else {
              <p class="muted">You've completed every unit so far. Keep your reviews going, and revisit your conversations in the library.</p>
            }
            <div class="row">
              <a routerLink="/session" class="btn primary big">
                @if (dueTotal() > 0) { Review {{ dueTotal() }} due · then new } @else if (s.newLeftToday > 0) { Learn something new } @else { Open today's session }
              </a>
              @if (s.testDialogueId) {
                <a [routerLink]="['/conversation', s.testDialogueId]" fragment="test" class="btn jade big">▶ Take the test</a>
              }
              <a [routerLink]="['/units', s.currentUnitId]" class="btn">Unit overview</a>
            </div>
          </div>
          <div class="hero-art zh" aria-hidden="true">{{ s.currentUnitId === 0 ? '声' : '你好' }}</div>
        </section>

        <section class="tiles">
          <div class="tile panel"><div class="eyebrow">Due today</div><div class="num">{{ dueTotal() }}</div>
            <div class="muted small">@if (s.dueToday.tones) { {{ s.dueToday.tones }} tones · }{{ s.dueToday.words }} words · {{ s.dueToday.grammar }} grammar</div></div>
          <div class="tile panel"><div class="eyebrow">New left today</div><div class="num">{{ s.newLeftToday }}</div>
            <div class="muted small">{{ s.currentStep === 'GRAMMAR' ? 'grammar points' : s.currentStep === 'TONES' ? 'tone items' : 'words' }}</div></div>
          <div class="tile panel"><div class="eyebrow">Reviewed today</div><div class="num">{{ s.reviewedToday }}</div>
            <div class="muted small">cards</div></div>
          <div class="tile panel"><div class="eyebrow">Streak</div><div class="num">{{ s.streak }}<span class="unit">🔥</span></div>
            <div class="muted small">{{ s.streak === 1 ? 'day' : 'days' }}</div></div>
        </section>

        <section class="two">
          <div class="panel">
            <div class="row"><h2>Next 7 days</h2><span class="spacer"></span><span class="muted small">reviews due</span></div>
            <div class="chart">
              @for (d of s.forecast; track d.date) {
                <div class="bar-col" [title]="d.count + ' reviews on ' + d.date">
                  <span class="count">{{ d.count || '' }}</span>
                  <div class="bar" [style.height.%]="barHeight(d.count)"></div>
                  <span class="day">{{ weekday(d.date) }}</span>
                </div>
              }
            </div>
            <p class="muted small">HSK 1 words started: {{ s.wordsStarted }} of {{ s.wordsTotal }}.</p>
          </div>

          <div class="panel listen">
            <h2>Listen again</h2>
            @if (s.listenAgain; as l) {
              <p class="muted small">Unit {{ l.unitId }} · {{ l.unitTitle }}</p>
              <p class="big-title">{{ l.title }}</p>
              <p class="muted small">Last listened: {{ relative(l.lastListenedAt) }}. Hearing a known conversation again, spaced out, strengthens everything in it.</p>
              <a class="btn jade" [routerLink]="['/conversation', l.dialogueId]">▶ Play the conversation</a>
            } @else {
              <p class="muted">Once you complete a unit, its conversation shows up here now and then for a spaced re-listen. You can open any unit's conversation from the path at any time.</p>
              <a routerLink="/path" class="btn">See the path</a>
            }
          </div>
        </section>

        @if (s.demoTools) {
        <section class="panel demo">
          <div class="row">
            <div>
              <div class="eyebrow">Demo tools</div>
              <div class="small muted">App date: <b>{{ s.today }}</b>{{ s.dayOffset ? ' (+' + s.dayOffset + ' days)' : '' }}. Skip ahead to watch spaced repetition and daily limits play out.</div>
            </div>
            <span class="spacer"></span>
            <button class="btn" (click)="nextDay()">⏭ Skip to tomorrow</button>
            <button class="btn ghost" (click)="reset()">Reset progress</button>
          </div>
        </section>
        }
      </div>
    } @else if (error()) {
      <div class="page"><div class="panel"><h2>Can't reach the server</h2><p class="muted">Start HuaYuan (see the README), then reload this page.</p></div></div>
    }`,
  styles: `
    .hero { display: grid; grid-template-columns: 1fr auto; gap: 24px; align-items: center; padding: 32px;
            background: radial-gradient(circle at 100% 0, var(--red-soft), transparent 55%), var(--card); }
    .hero h1 { font-size: 2.2rem; margin: 6px 0 16px; }
    .hero .progress { max-width: 420px; margin-bottom: 6px; }
    .hero .row { margin-top: 18px; }
    .hero-art { font-family: var(--zh-serif); font-size: 104px; color: var(--red); opacity: .9; line-height: 1; padding-right: 12px; }
    .tiles { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin: 16px 0; }
    .tile { padding: 18px 20px; }
    .num { font-size: 2.1rem; font-weight: 700; letter-spacing: -.02em; }
    .unit { font-size: 1.2rem; margin-left: 4px; }
    .two { display: grid; grid-template-columns: 1.4fr 1fr; gap: 16px; }
    .chart { display: flex; gap: 10px; align-items: flex-end; height: 150px; margin: 12px 0 14px; }
    .bar-col { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; height: 100%; gap: 4px; }
    .bar { width: 100%; max-width: 38px; border-radius: 6px 6px 2px 2px; background: var(--jade); min-height: 3px; }
    .count { font-size: .8rem; font-weight: 600; color: var(--ink-2); }
    .day { font-size: .75rem; color: var(--ink-3); }
    .listen .big-title { font-size: 1.25rem; font-weight: 700; margin-bottom: 6px; }
    .demo { margin-top: 16px; padding: 16px 20px; background: var(--paper-2); box-shadow: none; border-style: dashed; }
    @media (max-width: 760px) { .tiles { grid-template-columns: repeat(2, 1fr); } .two, .hero { grid-template-columns: 1fr; } .hero-art { display: none; } }`,
})
export class Dashboard {
  private readonly api = inject(Api);
  readonly stats = signal<Stats | null>(null);
  readonly error = signal(false);
  readonly dueTotal = computed(() => {
    const d = this.stats()?.dueToday;
    return d ? d.tones + d.words + d.grammar : 0;
  });
  readonly relative = relativeDay;

  constructor() { this.load(); }

  async load() {
    try { this.stats.set(await this.api.stats()); } catch { this.error.set(true); }
  }
  label(s: Stats) { return stepLabel[s.currentStep]; }
  pct(s: Stats) { return s.stepTotal ? (100 * s.stepIntroduced) / s.stepTotal : 0; }
  barHeight(n: number) {
    const max = Math.max(1, ...(this.stats()?.forecast.map(f => f.count) ?? [1]));
    return (100 * n) / max * 0.85;
  }
  weekday(date: string) { return new Date(date + 'T12:00').toLocaleDateString('en', { weekday: 'short' }); }
  async nextDay() { await this.api.nextDay(); await this.load(); }
  async reset() {
    if (!confirm('Reset all progress and the demo clock?')) return;
    await this.api.reset(); await this.load();
  }
}
