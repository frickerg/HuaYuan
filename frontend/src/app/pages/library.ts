import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, LibraryEntry } from '../core/api';
import { relativeDay } from '../shared/labels';

@Component({
  selector: 'app-library',
  imports: [RouterLink],
  template: `
    <div class="page">
      <div class="eyebrow">Library</div>
      <h1>Everything you've completed</h1>
      <p class="muted">Every completed unit stays here for good: its introduction, words, grammar, conversation and quiz, open any time, in any order, as often as you like.</p>
      <div class="grid list">
        @for (e of entries(); track e.unit.id) {
          <article class="panel entry">
            <div class="seal zh">{{ e.unit.position }}</div>
            <div class="main">
              <div class="eyebrow">Unit {{ e.unit.position }} · completed {{ date(e.completedAt) }}</div>
              <h2>{{ e.unit.title }}</h2>
              <div class="row links">
                <a class="btn" [routerLink]="['/units', e.unit.id]">📖 Introduction & words</a>
                @if (e.grammarCount) { <a class="btn" [routerLink]="['/units', e.unit.id]" fragment="grammar">Grammar · {{ e.grammarCount }}</a> }
                @if (e.dialogueId) {
                  <a class="btn jade" [routerLink]="['/conversation', e.dialogueId]">▶ {{ e.dialogueTitle }}</a>
                  <a class="btn ghost" [routerLink]="['/practice', e.dialogueId]">Practise lines</a>
                }
              </div>
              @if (e.dialogueId) {
                <p class="muted small">
                  Last listened {{ rel(e.lastListenedAt) }} ·
                  @if (e.lastScore !== null) { quiz {{ e.lastScore }}/{{ e.lastTotal }} } @else { quiz not taken yet }
                </p>
              }
            </div>
          </article>
        } @empty {
          <div class="panel empty">
            <p class="zh big">空</p>
            <p>Nothing here yet. Your first unit lands in the library as soon as you complete it.</p>
            <a routerLink="/session" class="btn primary">Start studying</a>
          </div>
        }
      </div>
    </div>`,
  styles: `
    .list { margin-top: 24px; }
    .entry { display: grid; grid-template-columns: 64px 1fr; gap: 20px; }
    .seal { width: 64px; height: 64px; border-radius: 14px; background: var(--jade); color: var(--on-accent); display: grid; place-items: center;
            font-size: 28px; font-weight: 700; }
    h2 { margin: 4px 0 12px; }
    .links { margin-bottom: 8px; }
    .empty { text-align: center; padding: 40px; }
    .big { font-size: 56px; color: var(--ink-3); margin: 0; font-family: var(--zh-serif); }`,
})
export class Library {
  private readonly api = inject(Api);
  readonly entries = signal<LibraryEntry[]>([]);
  readonly rel = relativeDay;
  constructor() { this.api.library().then(e => this.entries.set(e)); }
  date(ms: number) { return new Date(ms).toLocaleDateString('en', { month: 'short', day: 'numeric' }); }
}
