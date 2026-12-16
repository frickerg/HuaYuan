import { Injectable, signal } from '@angular/core';

/** One message at a time, shown at the bottom of the screen. */
@Injectable({ providedIn: 'root' })
export class Notifier {
  readonly message = signal<string | null>(null);
  private timer?: ReturnType<typeof setTimeout>;

  error(text: string) {
    this.message.set(text);
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.message.set(null), 6000);
  }

  dismiss() { this.message.set(null); }
}
