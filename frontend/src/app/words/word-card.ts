import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Word } from './word';

@Component({
  selector: 'app-word-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article>
      <span class="hanzi">{{ word().hanzi }}</span>
      <span class="pinyin">{{ word().pinyin }}</span>
      <span>{{ word().meaning }}</span>
      <button type="button" (click)="deleted.emit(word())">Delete</button>
    </article>
  `,
  styles: `
    article {
      display: flex;
      align-items: baseline;
      gap: 1rem;
      padding: 0.5rem 0;
    }
    .hanzi {
      font-size: 1.5rem;
    }
    .pinyin {
      color: #666;
    }
  `,
})
export class WordCard {
  readonly word = input.required<Word>();
  readonly deleted = output<Word>();
}
