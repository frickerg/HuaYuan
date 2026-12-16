import { Component, computed, inject, input } from '@angular/core';
import { Speech, Voice } from '../core/speech';

/** A round play button. Click to play, again to stop. */
@Component({
  selector: 'app-play',
  template: `
    <button type="button" class="play" [class.playing]="isPlaying()" (click)="toggle($event)"
            [attr.aria-label]="isPlaying() ? 'Stop' : 'Play ' + text()" [title]="slow() ? 'Play slowly' : 'Play'">
      @if (isPlaying()) { ■ } @else if (slow()) { 🐢 } @else { ▶ }
    </button>`,
})
export class PlayButton {
  private readonly speech = inject(Speech);
  readonly text = input.required<string>();
  readonly voice = input<Voice>('A');
  readonly rate = input(0.9);
  readonly slow = input(false);
  private readonly key = computed(() => `btn:${this.text()}:${this.voice()}:${this.slow()}`);
  readonly isPlaying = computed(() => this.speech.playing() === this.key());

  toggle(event: Event) {
    event.stopPropagation();
    if (this.isPlaying()) { this.speech.stop(); return; }
    this.speech.speak(this.text(), { voice: this.voice(), rate: this.slow() ? 0.6 : this.rate(), id: this.key() });
  }
}
