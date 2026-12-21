import { Injectable, signal } from '@angular/core';

export type Voice = 'A' | 'B' | 'random';

/**
 * Prototype audio: the browser's own Mandarin voice (Web Speech API).
 * The real app plays pre-generated clips instead (TODO.md task 4, AUDIO.md).
 * Voice A is the main voice; voice B is a second voice when the browser has one, otherwise A pitched down.
 */
@Injectable({ providedIn: 'root' })
export class Speech {
  readonly playing = signal<string | null>(null);
  readonly voiceName = signal<string>('…');
  readonly available = typeof window !== 'undefined' && 'speechSynthesis' in window;

  private voices: SpeechSynthesisVoice[] = [];
  private queue: Promise<void> = Promise.resolve();
  private generation = 0;

  constructor() {
    if (!this.available) { this.voiceName.set('none'); return; }
    const load = () => {
      const zh = speechSynthesis.getVoices().filter(v => /^zh[-_]CN/i.test(v.lang) || /普通话|Mandarin/i.test(v.name));
      const rank = (v: SpeechSynthesisVoice) =>
        /Google/i.test(v.name) ? 0 : /Tingting|Ting-Ting|Lili|Yu-shu/i.test(v.name) ? 1
          : /Premium|Enhanced|Siri/i.test(v.name) ? 2 : /Eddy|Flo|Grandma|Grandpa|Reed|Rocko|Sandy|Shelley/i.test(v.name) ? 9 : 5;
      this.voices = zh.sort((a, b) => rank(a) - rank(b));
      this.voiceName.set(this.voices[0]?.name ?? 'none found');
    };
    load();
    speechSynthesis.addEventListener('voiceschanged', load);
  }

  /** Speaks text; resolves when done. `id` marks what's playing (for highlighting). */
  speak(text: string, opts: { voice?: Voice; rate?: number; id?: string } = {}): Promise<void> {
    if (!this.available) return Promise.resolve();
    this.stop();
    return this.utter(text, opts, this.generation);
  }

  /** Speaks several texts in order; stops early if stop() or speak() is called. */
  async sequence(items: { text: string; voice?: Voice; id?: string; rate?: number }[], rate = 0.95, gapMs = 450) {
    this.stop();
    const gen = this.generation;
    for (const item of items) {
      if (gen !== this.generation) return;
      await this.utter(item.text, { ...item, rate: item.rate ?? rate }, gen);
      await new Promise(r => setTimeout(r, gapMs));
    }
  }

  stop() {
    this.generation++;
    // Cancel only when something is actually playing: Chrome fires 'end' slightly before the audio has fully
    // played out, and cancelling right then chops off the tail with a harsh click.
    if (this.available && (speechSynthesis.speaking || speechSynthesis.pending)) speechSynthesis.cancel();
    this.playing.set(null);
  }

  private utter(text: string, opts: { voice?: Voice; rate?: number; id?: string }, gen: number): Promise<void> {
    return new Promise(resolve => {
      if (gen !== this.generation) return resolve();
      // End every text with a full stop, so the voice closes the phrase naturally instead of stopping dead.
      const u = new SpeechSynthesisUtterance(/[。！？.!?]$/.test(text.trim()) ? text : text.trim() + '。');
      u.lang = 'zh-CN';
      let voice = opts.voice ?? 'A';
      if (voice === 'random') voice = Math.random() < 0.5 ? 'A' : 'B';
      const a = this.voices[0];
      const second = this.voices.find(v => v !== a && !/Eddy|Flo|Grandma|Grandpa|Reed|Rocko|Sandy|Shelley/i.test(v.name));
      if (voice === 'B' && second) { u.voice = second; u.pitch = 0.9; }
      else { if (a) u.voice = a; u.pitch = voice === 'B' ? 0.7 : 1.05; }
      u.rate = opts.rate ?? 0.9;
      this.playing.set(opts.id ?? text);
      const done = () => { if (this.playing() === (opts.id ?? text)) this.playing.set(null); resolve(); };
      // Let the last of the audio play out before anything else starts.
      u.onend = () => setTimeout(done, 120);
      u.onerror = done;
      speechSynthesis.speak(u);
    });
  }
}
