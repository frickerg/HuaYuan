import { Component, input } from '@angular/core';
import { GrammarPoint } from '../core/api';
import { PlayButton } from './play-button';
import { RichText } from './rich-text';

/** A grammar point: pattern, explanation and examples with audio. */
@Component({
  selector: 'app-grammar-point',
  imports: [PlayButton, RichText],
  template: `
    <h3 class="title zh">{{ point().title }}</h3>
    <div class="pattern zh">{{ point().pattern }}</div>
    <p class="explanation"><app-rich-text [text]="point().explanation" /></p>
    <ul class="examples">
      @for (e of point().examples; track e.id) {
        <li>
          <app-play [text]="e.hanzi" [rate]="0.85" />
          <div>
            <div class="zh hanzi">{{ e.hanzi }}</div>
            <div class="pinyin small">{{ e.pinyin }}</div>
            <div class="small">{{ e.translation }}</div>
            @if (e.note) { <div class="muted small note">{{ e.note }}</div> }
          </div>
        </li>
      }
    </ul>`,
  styles: `
    .title { font-size: 1.15rem; margin-bottom: 8px; }
    .pattern { display: inline-block; background: var(--ink); color: var(--paper); padding: 6px 12px; border-radius: 8px;
               font-size: .92rem; margin-bottom: 12px; }
    .explanation { line-height: 1.7; }
    .examples { list-style: none; padding: 0; margin: 0; display: grid; gap: 10px; }
    li { display: flex; gap: 12px; align-items: flex-start; padding: 10px 12px; background: var(--paper); border-radius: 10px; }
    .hanzi { font-size: 1.25rem; }
    .note { font-style: italic; margin-top: 2px; }`,
})
export class GrammarPointView {
  readonly point = input.required<GrammarPoint>();
}
