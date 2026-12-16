import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, GrammarPoint } from '../core/api';
import { GrammarPointView } from '../shared/grammar-point';

@Component({
  selector: 'app-grammar',
  imports: [RouterLink, GrammarPointView],
  template: `
    <div class="page narrow">
      <div class="eyebrow">Grammar</div>
      <h1>Patterns you've met</h1>
      <p class="muted">Every grammar point you've been introduced to, with its examples. They also come back as cards in your reviews.</p>
      @for (g of points(); track g.id) {
        <div class="panel gp"><div class="eyebrow">Unit {{ g.unitId }}</div><app-grammar-point [point]="g" /></div>
      } @empty {
        <div class="panel"><p class="muted">No grammar yet: it starts after the vocabulary step of unit 1.</p><a routerLink="/session" class="btn primary">Study</a></div>
      }
    </div>`,
  styles: `.narrow { max-width: 760px; } .gp { margin-top: 16px; }`,
})
export class GrammarPage {
  private readonly api = inject(Api);
  readonly points = signal<GrammarPoint[]>([]);
  constructor() { this.api.grammar().then(p => this.points.set(p)); }
}
