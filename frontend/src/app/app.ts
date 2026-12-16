import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Speech } from './core/speech';
import { Theme } from './core/theme';
import { Notifier } from './core/notifier';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="top">
      <a routerLink="/" class="brand"><span class="seal zh">话</span><span>HuaYuan <span class="zh muted">话园</span></span></a>
      <nav>
        <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Today</a>
        <a routerLink="/path" routerLinkActive="active">Path</a>
        <a routerLink="/library" routerLinkActive="active">Library</a>
        <a routerLink="/grammar" routerLinkActive="active">Grammar</a>
      </nav>
      <button type="button" class="theme" (click)="theme.cycle()" [title]="'Theme: ' + theme.choice() + ' (click to change)'"
              [attr.aria-label]="'Theme: ' + theme.choice()">
        @switch (theme.choice()) { @case ('light') { ☀️ } @case ('dark') { 🌙 } @default { 🌗 } }
      </button>
      <a routerLink="/session" class="btn primary">Study</a>
    </header>
    @if (notifier.message(); as m) {
      <div class="notice" role="alert" (click)="notifier.dismiss()">{{ m }} <span class="close">✕</span></div>
    }
    <main><router-outlet /></main>
    <footer class="muted small">
      Prototype · audio: browser voice
      <b>{{ speech.voiceName() }}</b>
      · a placeholder until real clips are generated (AUDIO.md)
    </footer>`,
  styles: `
    .top {
      position: sticky; top: 0; z-index: 10; display: flex; align-items: center; gap: 28px;
      padding: 12px 28px; background: color-mix(in srgb, var(--paper) 88%, transparent); backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--line);
    }
    .brand { display: flex; align-items: center; gap: 10px; color: var(--ink); font-weight: 700; font-size: 1.05rem; text-decoration: none; }
    .seal {
      display: grid; place-items: center; width: 34px; height: 34px; border-radius: 8px; background: var(--red);
      color: var(--on-accent); font-family: var(--zh-serif); font-size: 20px; transform: rotate(-4deg);
    }
    nav { display: flex; gap: 4px; flex: 1; }
    nav a { color: var(--ink-2); padding: 7px 14px; border-radius: 999px; font-weight: 500; text-decoration: none; }
    nav a:hover { background: var(--paper-2); }
    nav a.active { background: var(--ink); color: var(--paper); }
    .theme { border: 1px solid var(--line); background: var(--card); border-radius: 999px; width: 38px; height: 38px; cursor: pointer; font-size: 16px; }
    .theme:hover { background: var(--paper-2); }
    .notice { position: fixed; bottom: 24px; left: 50%; transform: translateX(-50%); z-index: 50; background: var(--red); color: var(--on-accent);
              padding: 12px 20px; border-radius: 12px; box-shadow: var(--shadow); cursor: pointer; font-weight: 500; max-width: 90vw; }
    .close { opacity: .7; margin-left: 10px; }
    footer { text-align: center; padding: 24px; border-top: 1px solid var(--line); }
    @media (max-width: 640px) { .top { gap: 10px; padding: 10px 14px; } .brand > span:last-child { display: none; } }`,
})
export class App {
  protected readonly speech = inject(Speech);
  protected readonly theme = inject(Theme);
  protected readonly notifier = inject(Notifier);
}
