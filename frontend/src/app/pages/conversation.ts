import { lockMessage } from '../shared/labels';
import { Component, OnDestroy, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, Dialogue, QuizResult, Token } from '../core/api';
import { Speech } from '../core/speech';

@Component({
  selector: 'app-conversation',
  imports: [RouterLink],
  template: `
    @if (dialogue(); as d) {
      <div class="page narrow">
        <a [routerLink]="['/units', d.unitId]" class="small">← Unit {{ d.unitId }} · {{ d.unitTitle }}</a>
        <div class="eyebrow top">Conversation · {{ d.topic }}</div>
        <h1>{{ d.title }}</h1>
        <p class="setting">{{ d.setting }}</p>

        <div class="panel controls">
          <div class="row">
            @if (playingAll()) {
              <button class="btn primary" (click)="stop()">■ Stop</button>
            } @else {
              <button class="btn primary" (click)="playAll()">▶ Play the whole conversation</button>
            }
            <button class="btn" (click)="playAll(0.7)" [disabled]="playingAll()">🐢 Slowly</button>
            <span class="spacer"></span>
            <label class="toggle"><input type="checkbox" [checked]="showPinyin()" (change)="showPinyin.set(!showPinyin())"> Pinyin</label>
            <label class="toggle"><input type="checkbox" [checked]="showTranslation()" (change)="showTranslation.set(!showTranslation())"> English</label>
          </div>
          <p class="muted small hint">First time? Listen once with both switched off and see how much you catch. Then turn them on, read along, and tap any word to look it up.</p>
        </div>

        <div class="chat">
          @for (l of d.lines; track l.line.id) {
            <div class="msg" [class.b]="l.line.speaker === 'B'" [class.active]="activeLine() === l.line.id">
              <div class="who">{{ l.line.speakerName }}</div>
              <div class="bubble" (click)="playLine(l.line.id, l.line.hanzi, l.line.speaker)">
                <div class="zh hanzi">
                  @for (t of l.tokens; track $index) {
                    @if (t.kind === 'WORD' || t.kind === 'NAME') {
                      <span class="tok" [class.sel]="selected() === t" (click)="select(t, $event)">{{ t.text }}</span>
                    } @else { <span>{{ t.text }}</span> }
                  }
                </div>
                @if (showPinyin()) { <div class="pinyin small">{{ l.line.pinyin }}</div> }
                @if (showTranslation()) { <div class="small tr">{{ l.line.translation }}</div> }
              </div>
            </div>
          }
        </div>

        @if (selected(); as t) {
          <div class="lookup panel" (click)="selected.set(null)">
            <span class="zh big">{{ t.text }}</span>
            <span class="pinyin">{{ t.pinyin }}</span>
            <span>{{ t.meaning }}</span>
            <span class="spacer"></span>
            <button class="play" (click)="speak(t.text, $event)">▶</button>
            <span class="muted small">✕</span>
          </div>
        }

        <section class="panel quiz" id="test">
          <h2>Conversation test</h2>
          <p class="muted small">Get {{ passScore(d.questions.length) }} of {{ d.questions.length }} right to open the next unit. Retake it as often as you like: listen again first if you're unsure.</p>
          @for (q of d.questions; track q.position; let qi = $index) {
            <div class="q">
              <div class="qtext">{{ qi + 1 }}. {{ q.question }}</div>
              <div class="choices">
                @for (c of q.choices; track $index; let ci = $index) {
                  <button type="button" class="choice" [class.zh]="hasHanzi(c)"
                          [class.picked]="answers()[qi] === ci"
                          [class.right]="result() && result()!.correctAnswers[qi] === ci"
                          [class.wrong]="result() && answers()[qi] === ci && result()!.correctAnswers[qi] !== ci"
                          [disabled]="!!result()" (click)="answer(qi, ci)">{{ c }}</button>
                }
              </div>
            </div>
          }
          <div class="row">
            @if (result(); as r) {
              <div class="score" [class.pass]="r.passed">{{ r.score }} / {{ r.total }} {{ r.score === r.total ? '🎉' : '' }}</div>
              <div class="verdict">
                @if (r.passed) {
                  <strong>Passed!</strong>
                  @if (r.unlockedUnitId !== null) { <span class="muted"> Unit {{ r.unlockedUnitId }} is open.</span> }
                } @else {
                  <strong>Not yet.</strong> <span class="muted">You need {{ r.passScore }}. Listen again, then retake it.</span>
                }
              </div>
              <button class="btn" (click)="retake()">Retake</button>
              <span class="spacer"></span>
              <a class="btn jade" [routerLink]="['/practice', d.id]">Practise these lines →</a>
            } @else {
              <button class="btn primary" [disabled]="answeredCount() < d.questions.length" (click)="submit()">Check answers</button>
              <span class="muted small">{{ answeredCount() }} / {{ d.questions.length }} answered</span>
            }
          </div>
        </section>
      </div>
    } @else if (error(); as e) {
      <div class="page narrow"><div class="panel">
        @if (e === 'missing') { <h2>Conversation not found</h2> } @else { <h2>🔒 Locked</h2><p class="muted">{{ e }}</p> }
        <a routerLink="/path" class="btn">Back to the path</a>
      </div></div>
    }`,
  styles: `
    .narrow { max-width: 760px; }
    .top { margin-top: 14px; }
    .setting { color: var(--ink-2); font-style: italic; }
    .controls { margin: 20px 0; padding: 16px 20px; }
    .hint { margin: 10px 0 0; }
    .toggle { display: inline-flex; gap: 6px; align-items: center; font-weight: 500; cursor: pointer; }
    .chat { display: flex; flex-direction: column; gap: 14px; margin-bottom: 28px; }
    .msg { max-width: 82%; align-self: flex-start; }
    .msg.b { align-self: flex-end; text-align: right; }
    .who { font-size: .75rem; color: var(--ink-3); margin: 0 12px 3px; }
    .bubble { background: var(--bubble-a); border: 1px solid var(--bubble-a-line); border-radius: 18px 18px 18px 4px; padding: 12px 16px;
              cursor: pointer; box-shadow: var(--shadow); transition: transform .15s, border-color .15s; text-align: left; }
    .b .bubble { background: var(--bubble-b); border-color: var(--bubble-b-line); border-radius: 18px 18px 4px 18px; }
    .active .bubble { border-color: var(--bubble-active); transform: scale(1.02); box-shadow: 0 0 0 4px var(--bubble-glow); }
    .hanzi { font-size: 1.5rem; line-height: 1.5; }
    .tok { border-radius: 4px; padding: 0 1px; }
    .tok:hover { background: var(--gold-soft); }
    .tok.sel { background: var(--red); color: var(--on-accent); }
    .tr { color: var(--ink-2); margin-top: 2px; }
    .lookup { position: fixed; bottom: 24px; left: 50%; transform: translateX(-50%); display: flex; gap: 14px; align-items: center;
              padding: 12px 18px; min-width: 340px; z-index: 20; border-color: var(--red); cursor: pointer; }
    .big { font-size: 1.8rem; }
    .quiz h2 { margin-bottom: 4px; }
    .score.pass { color: var(--jade); }
    .verdict { flex: 1 1 200px; }
    .q { margin: 18px 0; }
    .qtext { font-weight: 600; margin-bottom: 8px; }
    .choices { display: flex; flex-wrap: wrap; gap: 8px; }
    .choice { font: inherit; border: 2px solid var(--btn-bg); background: var(--btn-bg); color: var(--btn-text); padding: 8px 14px; border-radius: 10px; cursor: pointer; }
    .choice.zh { font-family: var(--zh); font-size: 1.05rem; }
    .choice:hover:not(:disabled) { background: var(--btn-hover); }
    .choice.picked { border-color: var(--blue); background: var(--btn-picked); font-weight: 600; }
    .choice.right { border-color: var(--jade); background: var(--jade); color: var(--on-accent); font-weight: 600; }
    .choice.wrong { border-color: var(--red); background: var(--red); color: var(--on-accent); text-decoration: line-through; }
    .choice:disabled { cursor: default; }
    .choice:disabled:not(.right):not(.wrong) { opacity: .6; }
    .score { font-size: 1.5rem; font-weight: 700; }`,
})
export class Conversation implements OnDestroy {
  private readonly api = inject(Api);
  private readonly speech = inject(Speech);
  readonly id = input.required<string>();
  readonly dialogue = signal<Dialogue | null>(null);
  readonly error = signal<string | null>(null);
  readonly showPinyin = signal(false);
  readonly showTranslation = signal(false);
  readonly activeLine = signal<number | null>(null);
  readonly playingAll = signal(false);
  readonly selected = signal<Token | null>(null);
  readonly answers = signal<(number | undefined)[]>([]);
  readonly result = signal<QuizResult | null>(null);
  private recorded = false;

  constructor() {
    effect(() => {
      const id = Number(this.id());
      this.api.dialogue(id).then(d => this.dialogue.set(d), e => this.error.set(lockMessage(e)));
    });
  }

  answeredCount() { return this.answers().filter(a => a !== undefined).length; }
  hasHanzi(s: string) { return /[一-鿿]/.test(s); }

  async playAll(rate = 0.95) {
    const d = this.dialogue();
    if (!d) return;
    this.playingAll.set(true);
    this.speech.stop();
    const run = this.runId = (this.runId ?? 0) + 1;
    for (const l of d.lines) {
      if (run !== this.runId) return;
      this.activeLine.set(l.line.id);
      await this.speech.speak(l.line.hanzi, { voice: l.line.speaker, rate, id: 'line:' + l.line.id });
      if (run !== this.runId) return;
      await new Promise(r => setTimeout(r, 450));
    }
    this.activeLine.set(null);
    this.playingAll.set(false);
    if (!this.recorded) { this.recorded = true; this.api.listened(d.id); }
  }
  private runId?: number;

  stop() {
    this.runId = (this.runId ?? 0) + 1;
    this.speech.stop();
    this.playingAll.set(false);
    this.activeLine.set(null);
  }

  async playLine(id: number, hanzi: string, speaker: 'A' | 'B') {
    this.stop();
    this.activeLine.set(id);
    await this.speech.speak(hanzi, { voice: speaker, rate: 0.9 });
    if (this.activeLine() === id) this.activeLine.set(null);
  }

  select(t: Token, event: Event) {
    event.stopPropagation();
    this.selected.set(this.selected() === t ? null : t);
    this.speech.speak(t.text, { rate: 0.8 });
  }

  speak(text: string, event: Event) { event.stopPropagation(); this.speech.speak(text, { rate: 0.8 }); }

  answer(q: number, c: number) {
    const a = [...this.answers()];
    a[q] = c;
    this.answers.set(a);
  }

  async submit() {
    const d = this.dialogue()!;
    this.result.set(await this.api.quiz(d.id, d.questions.map((_, i) => this.answers()[i] ?? -1)));
  }

  /** Mirrors huayuan.quiz-pass-percent (75 %); the server decides. */
  passScore(total: number) { return Math.ceil(total * 0.75); }

  retake() { this.result.set(null); this.answers.set([]); }

  ngOnDestroy() { this.stop(); }
}
