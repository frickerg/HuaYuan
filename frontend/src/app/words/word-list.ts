import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
import { WordCard } from './word-card';
import { Word } from './word';

@Component({
  selector: 'app-word-list',
  imports: [WordCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <input type="search" placeholder="Search" [value]="query()" (input)="onSearch($event)" />
    <p>{{ count() }} words</p>

    @for (word of filtered(); track word.id) {
      <app-word-card [word]="word" (deleted)="remove($event)" />
    } @empty {
      <p>No words found.</p>
    }
  `,
})
export class WordList {
  protected readonly words = signal<Word[]>([
    { id: 1, hanzi: '你好', pinyin: 'nǐ hǎo', meaning: 'hello' },
    { id: 2, hanzi: '茶', pinyin: 'chá', meaning: 'tea' },
  ]);
  protected readonly query = signal('');
  protected readonly filtered = computed(() =>
    this.words().filter((w) => w.meaning.includes(this.query())),
  );
  protected readonly count = computed(() => this.filtered().length);

  protected onSearch(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
  }

  protected remove(word: Word): void {
    this.words.update((words) => words.filter((w) => w.id !== word.id));
  }
}
