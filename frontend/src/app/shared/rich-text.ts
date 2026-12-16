import { Component, computed, inject, input } from '@angular/core';
import { Speech } from '../core/speech';

/** Renders text where {zh:你好} marks Chinese: shown in the Chinese font, click to hear it. */
@Component({
  selector: 'app-rich-text',
  template: `@for (part of parts(); track $index) {@if (part.zh) {<button type="button" class="zh-inline zh"
      (click)="speak(part.text)" title="Listen">{{ part.text }}</button>} @else {{{ part.text }}}}`,
  styles: `
    :host { display: inline; }
    .zh-inline {
      font: inherit; font-family: var(--zh); font-size: 1.05em; border: none; background: var(--gold-soft);
      color: var(--ink); padding: 0 .25em; margin: 0 .05em; border-radius: 5px; cursor: pointer;
    }
    .zh-inline:hover { background: var(--red-soft); color: var(--red); }`,
})
export class RichText {
  private readonly speech = inject(Speech);
  readonly text = input.required<string>();
  readonly parts = computed(() => {
    const parts: { text: string; zh: boolean }[] = [];
    const re = /\{zh:([^}]+)\}/g;
    let last = 0;
    for (const m of this.text().matchAll(re)) {
      if (m.index! > last) parts.push({ text: this.text().slice(last, m.index), zh: false });
      parts.push({ text: m[1], zh: true });
      last = m.index! + m[0].length;
    }
    if (last < this.text().length) parts.push({ text: this.text().slice(last), zh: false });
    return parts;
  });

  speak(text: string) { this.speech.speak(text, { rate: 0.85 }); }
}
