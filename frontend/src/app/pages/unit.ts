import { lockMessage } from '../shared/labels';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, ToneItem, UnitDetail } from '../core/api';
import { stepLabel } from '../shared/labels';
import { PlayButton } from '../shared/play-button';
import { UnitIntroView } from '../shared/unit-intro';
import { GrammarPointView } from '../shared/grammar-point';

@Component({
  selector: 'app-unit',
  imports: [RouterLink, PlayButton, UnitIntroView, GrammarPointView],
  template: `
    @if (detail(); as d) {
      <div class="page">
        <a routerLink="/path" class="small">← Path</a>
        <div class="row head">
          <div>
            <div class="eyebrow">Unit {{ d.unit.position }}</div>
            <h1>{{ d.unit.title }}</h1>
          </div>
          <span class="spacer"></span>
          @if (d.state === 'COMPLETE') { <span class="chip jade">Complete · in your library</span> }
          @else if (d.state === 'CURRENT') { <span class="chip red">Current · {{ stepName(d) }}</span> }
          @else { <span class="chip">Open · starts after your current unit</span> }
        </div>

        <div class="layout">
          <div class="panel intro"><app-unit-intro [intro]="d.unit" /></div>

          <aside class="side">
            <div class="panel conv" [class.open]="d.dialogueId">
              <div class="eyebrow">Conversation</div>
              @if (d.dialogueId) {
                <h3>{{ d.dialogueTitle }}</h3>
                <p class="small muted">Open any time, as often as you like. Includes a comprehension quiz and optional practice cards.</p>
                <a class="btn jade" [routerLink]="['/conversation', d.dialogueId]">▶ Open conversation</a>
              } @else {
                <p class="small muted">Unit 0 has no conversation: it trains your ears for every unit after it.</p>
              }
            </div>
            @if (d.state === 'CURRENT') {
              <a routerLink="/session" class="btn primary big full">Continue studying</a>
            }
          </aside>
        </div>

        @if (d.tones.length) {
          <h2 class="section">Tone items</h2>
          @for (g of toneGroups(); track g.name) {
            <h3 class="group">{{ g.name }}</h3>
            <div class="tone-grid">
              @for (t of g.items; track t.id) {
                <div class="tone panel">
                  <div class="row">
                    <span class="zh big">{{ t.hanzi }}</span>
                    <span class="spacer"></span>
                    <app-play [text]="t.hanzi" voice="A" [rate]="0.8" />
                    <app-play [text]="t.hanzi" voice="B" [rate]="0.8" />
                  </div>
                  <div class="pinyin">{{ t.pinyin }}</div>
                  <div class="small">{{ t.meaning }}</div>
                  <div class="small tones">said
                    @for (n of t.spokenTones; track $index) { <b [class]="'tone-' + n">{{ n === 5 ? '·' : n }}</b> }
                    @if (t.writtenTones) { <span class="muted">(written {{ t.writtenTones.join('-') }})</span> }
                  </div>
                  @if (t.note) { <div class="muted small">{{ t.note }}</div> }
                </div>
              }
            </div>
          }
        }

        @if (d.words.length) {
          <h2 class="section">Words <span class="muted small">{{ d.words.length }}</span></h2>
          <div class="word-grid">
            @for (w of d.words; track w.id) {
              <div class="word panel">
                <div class="row"><span class="zh big">{{ w.hanzi }}</span><span class="spacer"></span><app-play [text]="w.hanzi" [rate]="0.8" /></div>
                <div class="pinyin">{{ w.pinyin }}</div>
                <div class="small">{{ w.meaning }}</div>
                @if (w.note) { <div class="muted small">{{ w.note }}</div> }
              </div>
            }
          </div>
        }

        @if (d.dialogueId) {
          <h2 class="section" id="grammar">Grammar</h2>
          @for (g of d.grammar; track g.id) {
            <div class="panel gp"><app-grammar-point [point]="g" /></div>
          } @empty {
            <p class="muted">No grammar points in this unit.</p>
          }
        }
      </div>
    } @else if (error(); as e) {
      <div class="page"><div class="panel">
        @if (e === 'missing') { <h2>Unit not found</h2> } @else { <h2>🔒 Locked</h2><p class="muted">{{ e }}</p> }
        <a routerLink="/path" class="btn">Back to the path</a>
      </div></div>
    }`,
  styles: `
    .head { margin: 10px 0 18px; }
    .layout { display: grid; grid-template-columns: 1fr 280px; gap: 16px; align-items: start; }
    .side { display: grid; gap: 12px; position: sticky; top: 80px; }
    .conv.open { border-color: var(--jade); background: linear-gradient(180deg, var(--jade-soft), var(--card) 60%); }
    .full { justify-content: center; }
    .section { margin: 36px 0 14px; }
    .group { text-transform: capitalize; color: var(--ink-2); margin: 18px 0 10px; }
    .tone-grid, .word-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(190px, 1fr)); gap: 12px; }
    .tone, .word { padding: 14px 16px; }
    .big { font-size: 1.8rem; }
    .tones b { font-size: 1rem; margin: 0 2px; }
    .gp { margin-bottom: 14px; }
    @media (max-width: 820px) { .layout { grid-template-columns: 1fr; } .side { position: static; } }`,
})
export class UnitPage {
  private readonly api = inject(Api);
  readonly id = input.required<string>();
  readonly detail = signal<UnitDetail | null>(null);
  readonly error = signal<string | null>(null);
  readonly toneGroups = computed(() => {
    const groups = new Map<string, ToneItem[]>();
    for (const t of this.detail()?.tones ?? []) groups.set(t.group, [...(groups.get(t.group) ?? []), t]);
    return [...groups].map(([name, items]) => ({ name, items }));
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      this.detail.set(null);
      this.error.set(null);
      this.api.unit(id).then(d => this.detail.set(d), e => this.error.set(lockMessage(e)));
    });
  }
  stepName(d: UnitDetail) { return d.currentStep ? stepLabel[d.currentStep] : ''; }
}
