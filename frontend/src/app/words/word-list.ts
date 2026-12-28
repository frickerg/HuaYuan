import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { WordCard } from './word-card';
import { Word } from './word';
import { WordService } from './word.service';

@Component({
  selector: 'app-word-list',
  imports: [WordCard],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <input type="search" placeholder="Search" [value]="query()" (input)="onSearch($event)" />
    <p>{{ count() }} words</p>

    @for (word of words(); track word.id) {
      <app-word-card [word]="word" (deleted)="remove($event)" />
    } @empty {
      <p>No words found.</p>
    }
  `,
})
export class WordList implements OnInit {
  private readonly wordService = inject(WordService);

  protected readonly words = signal<Word[]>([]);
  protected readonly query = signal('');
  protected readonly count = computed(() => this.words().length);

  ngOnInit(): void {
    this.load();
  }

  protected onSearch(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
    this.load();
  }

  protected remove(word: Word): void {
    this.wordService.delete(word.id).subscribe(() => {
      this.words.update((words) => words.filter((w) => w.id !== word.id));
    });
  }

  private load(): void {
    this.wordService.getAll(this.query()).subscribe((words) => this.words.set(words));
  }
}
