import { Component, input } from '@angular/core';
import { UnitIntro } from '../core/api';
import { RichText } from './rich-text';

/** The three parts of a unit introduction: what and why, culture, pronunciation. */
@Component({
  selector: 'app-unit-intro',
  imports: [RichText],
  template: `
    <section class="part">
      <div class="icon">🎯</div>
      <div><h3>What you'll learn, and why</h3><p><app-rich-text [text]="intro().what" /></p></div>
    </section>
    <section class="part culture">
      <div class="icon">🏮</div>
      <div><h3>Culture note</h3><p><app-rich-text [text]="intro().culture" /></p></div>
    </section>
    <section class="part">
      <div class="icon">🗣️</div>
      <div><h3>Pronunciation tip</h3><p><app-rich-text [text]="intro().pronunciation" /></p></div>
    </section>
    <p class="muted small">Tip: click any highlighted Chinese to hear it.</p>`,
  styles: `
    .part { display: grid; grid-template-columns: 44px 1fr; gap: 14px; padding: 18px 0; border-top: 1px solid var(--line); }
    .part:first-child { border-top: none; padding-top: 4px; }
    .icon { font-size: 26px; line-height: 1; padding-top: 2px; }
    .culture { background: linear-gradient(90deg, var(--gold-soft), transparent 70%); margin: 0 -24px; padding: 18px 24px;
               grid-template-columns: 44px 1fr; border-top: none; }
    h3 { margin-bottom: .35em; }
    p { margin: 0; line-height: 1.7; }`,
})
export class UnitIntroView {
  readonly intro = input.required<UnitIntro>();
}
