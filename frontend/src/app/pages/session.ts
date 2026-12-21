import { Component, HostListener, OnDestroy, computed, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { Api, Card, Grade, Next } from '../core/api';
import { Speech } from '../core/speech';
import { PlayButton } from '../shared/play-button';
import { UnitIntroView } from '../shared/unit-intro';
import { GrammarPointView } from '../shared/grammar-point';

type Check = 'right' | 'wrong' | null;

const PROMPTS: Record<string, string> = {
  TONE_LISTEN: 'Which tones do you hear?',
  HANZI_TO_MEANING: 'What does this mean?',
  AUDIO_TO_HANZI: 'Listen. Which word is it?',
  MEANING_TO_HANZI: 'Say it out loud in Chinese, then picture its characters',
  GRAMMAR_MEANING: 'What does this sentence mean?',
  GRAMMAR_CLOZE: 'Fill in the blank',
  GRAMMAR_PRODUCE: 'Say it out loud in Chinese',
  LINE_LISTEN: 'Listen. What was said?',
  LINE_RESPOND: 'How does the conversation continue?',
  LINE_PRODUCE: 'Say this line out loud in Chinese',
};

@Component({
  selector: 'app-session',
  imports: [RouterLink, PlayButton, UnitIntroView, GrammarPointView],
  template: `
    <div class="session">
      <div class="bar row">
        <a [routerLink]="practiceId() ? ['/conversation', practiceId()] : ['/']" class="btn ghost">✕ End</a>
        <span class="spacer"></span>
        @if (next(); as n) {
          @if (practiceId()) { <span class="chip jade">Optional practice</span> }
          <span class="chip">{{ n.counts.dueNow }} due</span>
          <span class="chip gold">{{ n.counts.newLeftToday }} new left</span>
          <span class="chip">{{ done() }} done this session</span>
        }
      </div>

      @if (toast(); as t) { <div class="toast">{{ t }}</div> }

      @if (next(); as n) {
        @switch (n.kind) {
          @case ('UNIT_INTRO') {
            <div class="panel stage wide">
              <div class="eyebrow">New unit · Unit {{ n.unit!.position }}</div>
              <h1>{{ n.unit!.title }}</h1>
              <app-unit-intro [intro]="n.unit!" />
              <div class="row actions">
                <button class="btn primary big" (click)="startUnit()">Let's start <span class="kbd">Space</span></button>
              </div>
            </div>
          }
          @case ('GRAMMAR_INTRO') {
            <div class="panel stage wide">
              <div class="eyebrow">New grammar point</div>
              <app-grammar-point [point]="n.grammarPoint!" />
              <div class="row actions">
                <button class="btn primary big" (click)="grammarSeen()">Got it, let's practise <span class="kbd">Space</span></button>
              </div>
            </div>
          }
          @case ('CARD') {
            <div class="panel stage card" [class.new]="n.card!.isNew">
              @let c = n.card!;
              <div class="row meta">
                <span class="eyebrow">{{ prompt(c) }}</span>
                <span class="spacer"></span>
                @if (c.isNew) { <span class="chip red">New</span> }
              </div>

              <!-- FRONT -->
              <div class="front">
                @switch (c.type) {
                  @case ('TONE_LISTEN') {
                    <div class="listen-big"><button class="play huge" (click)="playFront()">▶</button></div>
                    <div class="tone-pick">
                      @for (s of c.tone!.spokenTones; track $index; let i = $index) {
                        <div class="syl">
                          <div class="muted small">Syllable {{ i + 1 }}</div>
                          <div class="tone-buttons">
                            @for (t of [1,2,3,4,5]; track t) {
                              <button type="button" class="tone-btn" [class.picked]="tonePicks()[i] === t"
                                      [class.right]="check() && c.tone!.spokenTones[i] === t"
                                      [class.wrong]="check() && tonePicks()[i] === t && c.tone!.spokenTones[i] !== t"
                                      [disabled]="!!check()" (click)="pickTone(i, t)">
                                <span [class]="'tone-' + t">{{ toneGlyph(t) }}</span><small>{{ t === 5 ? 'neutral' : t }}</small>
                              </button>
                            }
                          </div>
                        </div>
                      }
                    </div>
                    @if (!check()) { <p class="muted small center">Keys 1–5 pick the tone of each syllable in order. R replays.</p> }
                  }
                  @case ('HANZI_TO_MEANING') { <div class="hanzi-xl zh">{{ c.word!.hanzi }}</div> }
                  @case ('AUDIO_TO_HANZI') {
                    <div class="listen-big"><button class="play huge" (click)="playFront()">▶</button>
                      <button class="play" title="Slowly" (click)="playFront(0.6)">🐢</button></div>
                  }
                  @case ('MEANING_TO_HANZI') {
                    <div class="english">{{ c.word!.meaning }}</div>
                    <div class="say">🗣️ Say it out loud before you reveal</div>
                  }
                  @case ('GRAMMAR_MEANING') {
                    <div class="sentence zh">{{ c.example!.example.hanzi }}</div>
                    <div class="center"><app-play [text]="c.example!.example.hanzi" /> <app-play [text]="c.example!.example.hanzi" [slow]="true" /></div>
                  }
                  @case ('GRAMMAR_CLOZE') {
                    <div class="sentence zh">{{ clozeText(c) }}</div>
                    <div class="english center">{{ c.example!.example.translation }}</div>
                    <div class="choices">
                      @for (ch of c.example!.example.clozeChoices; track ch; let i = $index) {
                        <button type="button" class="cloze zh" [class.right]="check() && ch === c.example!.example.clozeAnswer"
                                [class.wrong]="check() && clozePick() === ch && ch !== c.example!.example.clozeAnswer"
                                [disabled]="!!check()" (click)="pickCloze(ch)">
                          <span class="kbd">{{ i + 1 }}</span> {{ ch }}
                        </button>
                      }
                    </div>
                  }
                  @case ('GRAMMAR_PRODUCE') {
                    <div class="english">{{ c.example!.example.translation }}</div>
                    <div class="muted center small">Pattern hint: {{ c.example!.point.title }}</div>
                    <div class="say">🗣️ Say it out loud before you reveal</div>
                  }
                  @case ('LINE_LISTEN') {
                    <div class="muted center small">{{ c.line!.dialogueTitle }} · {{ c.line!.line.speakerName }}</div>
                    <div class="listen-big"><button class="play huge" (click)="playFront()">▶</button>
                      <button class="play" title="Slowly" (click)="playFront(0.6)">🐢</button></div>
                  }
                  @case ('LINE_RESPOND') {
                    <div class="chat">
                      <div class="bubble"><span class="who">{{ c.line!.previous!.speakerName }}</span>
                        <span class="zh">{{ c.line!.previous!.hanzi }}</span>
                        <app-play [text]="c.line!.previous!.hanzi" [voice]="c.line!.previous!.speaker" /></div>
                      <div class="bubble me"><span class="who">{{ c.line!.line.speakerName }}</span>
                        @if (revealed()) { <span class="zh">{{ c.line!.line.hanzi }}</span> } @else { <span class="dots">…?</span> }</div>
                    </div>
                  }
                  @case ('LINE_PRODUCE') {
                    <div class="muted center small">{{ c.line!.dialogueTitle }} · {{ c.line!.line.speakerName }} says:</div>
                    <div class="english">{{ c.line!.line.translation }}</div>
                    <div class="say">🗣️ Say it out loud before you reveal</div>
                  }
                }
              </div>

              <!-- BACK -->
              @if (revealed()) {
                <div class="back">
                  @if (check()) {
                    <div class="verdict" [class.ok]="check() === 'right'">{{ check() === 'right' ? '✓ Correct' : '✗ Not quite' }}</div>
                  }
                  @if (c.word) {
                    <div class="answer row">
                      <span class="zh hanzi-l">{{ c.word.hanzi }}</span>
                      <app-play [text]="c.word.hanzi" [rate]="0.8" /><app-play [text]="c.word.hanzi" [slow]="true" />
                    </div>
                    <div class="pinyin l">{{ c.word.pinyin }}</div>
                    <div class="meaning">{{ c.word.meaning }} <span class="muted small">{{ c.word.partOfSpeech }}</span></div>
                    @if (c.word.note) { <div class="note">💡 {{ c.word.note }}</div> }
                    @if (c.word.example; as ex) {
                      <div class="example row">
                        <app-play [text]="ex.hanzi" />
                        <div><div class="zh">{{ ex.hanzi }}</div><div class="small pinyin">{{ ex.pinyin }}</div><div class="small muted">{{ ex.translation }}</div></div>
                      </div>
                    }
                  }
                  @if (c.tone; as t) {
                    <div class="answer row"><span class="zh hanzi-l">{{ t.hanzi }}</span><app-play [text]="t.hanzi" voice="A" [rate]="0.8" /><app-play [text]="t.hanzi" voice="B" [rate]="0.8" /></div>
                    <div class="pinyin l">{{ t.pinyin }} · {{ t.meaning }}</div>
                    <div>Said with tones
                      @for (n of t.spokenTones; track $index) { <b [class]="'tone-' + n">{{ n === 5 ? 'neutral' : n }}</b>{{ $last ? '' : ' + ' }} }
                    </div>
                    @if (t.note) { <div class="note">💡 {{ t.note }}</div> }
                  }
                  @if (c.example; as e) {
                    <div class="answer row"><span class="zh sentence-l">{{ e.example.hanzi }}</span><app-play [text]="e.example.hanzi" /></div>
                    <div class="pinyin l">{{ e.example.pinyin }}</div>
                    <div class="meaning">{{ e.example.translation }}</div>
                    <div class="pattern zh">{{ e.point.pattern }}</div>
                    @if (c.type === 'GRAMMAR_MEANING' || check() === 'wrong') { <div class="note small">{{ plain(e.point.explanation) }}</div> }
                  }
                  @if (c.line; as l) {
                    <div class="answer row"><span class="zh sentence-l">{{ l.line.hanzi }}</span><app-play [text]="l.line.hanzi" [voice]="l.line.speaker" /></div>
                    <div class="pinyin l">{{ l.line.pinyin }}</div>
                    <div class="meaning">{{ l.line.translation }}</div>
                  }
                </div>
              }

              <!-- ACTIONS -->
              <div class="actions">
                @if (!revealed()) {
                  @if (!autoChecked(c)) { <button class="btn primary big" (click)="reveal()">Show answer <span class="kbd">Space</span></button> }
                } @else if (check() === 'wrong') {
                  <button class="btn primary big" (click)="grade('AGAIN')">Continue: I'll see it again soon <span class="kbd">Space</span></button>
                } @else {
                  <div class="grades">
                    @if (!check()) { <button class="g again" (click)="grade('AGAIN')"><span class="kbd">1</span> Again<small>&lt; 1 min</small></button> }
                    <button class="g hard" (click)="grade('HARD')"><span class="kbd">2</span> Hard</button>
                    <button class="g good" (click)="grade('GOOD')"><span class="kbd">{{ check() ? 'Space / 3' : '3 / Space' }}</span> Good</button>
                    <button class="g easy" (click)="grade('EASY')"><span class="kbd">4</span> Easy</button>
                  </div>
                }
              </div>
            </div>
          }
          @case ('DONE') {
            <div class="panel stage center done">
              <div class="zh big-seal">{{ unitCompleted() !== null ? '棒' : '好' }}</div>
              @if (unitCompleted() !== null) {
                <h1>Unit {{ unitCompleted() }} complete!</h1>
                <p>It's now in your library. Pass its conversation test to open the next unit.</p>
              } @else {
                <h1>{{ practiceId() ? 'Practice done' : 'Session done' }}</h1>
              }
              <p class="muted">{{ n.message }}</p>
              <p class="muted small">{{ done() }} cards this session · {{ n.counts.reviewedToday }} reviews today</p>
              <div class="row centered">
                @if (n.dialogueId ?? unitDialogue(); as d) {
                  <a class="btn primary big" [routerLink]="['/conversation', d]" fragment="test">▶ Conversation & test</a>
                }
                <a routerLink="/" class="btn">Back to today</a>
                <a routerLink="/library" class="btn ghost">Library</a>
              </div>
            </div>
          }
        }
      }
    </div>`,
  styles: `
    .session { max-width: 720px; margin: 0 auto; padding: 20px 20px 80px; }
    .bar { margin-bottom: 18px; }
    .stage { padding: 32px; }
    .stage.wide h1 { margin: 6px 0 18px; }
    .card.new { border-top: 4px solid var(--red); }
    .meta { margin-bottom: 18px; }
    .front { min-height: 150px; display: flex; flex-direction: column; justify-content: center; gap: 14px; }
    .center { text-align: center; justify-content: center; }
    .centered { justify-content: center; }
    .hanzi-xl { font-size: 6rem; text-align: center; line-height: 1.1; font-family: var(--zh); }
    .sentence { font-size: 2.2rem; text-align: center; }
    .english { font-size: 1.6rem; font-weight: 600; text-align: center; }
    .say { text-align: center; color: var(--ink-3); font-size: .95rem; }
    .listen-big { display: flex; justify-content: center; align-items: center; gap: 12px; }
    .huge { width: 96px; height: 96px; font-size: 30px; background: var(--red); color: var(--on-accent); }
    .huge:hover { background: var(--red-strong); }
    .tone-pick { display: flex; justify-content: center; gap: 28px; flex-wrap: wrap; }
    .syl { text-align: center; }
    .tone-buttons { display: flex; gap: 6px; margin-top: 6px; }
    .tone-btn { width: 54px; height: 62px; border-radius: 12px; border: 2px solid var(--btn-bg); background: var(--btn-bg); color: var(--btn-text); cursor: pointer;
                display: flex; flex-direction: column; align-items: center; justify-content: center; font: inherit; }
    .tone-btn span { font-size: 1.6rem; font-weight: 700; line-height: 1; }
    .tone-btn small { font-size: .65rem; color: var(--btn-muted); }
    .tone-btn:hover { background: var(--btn-hover); }
    .tone-btn.picked { border-color: var(--blue); background: var(--btn-picked); }
    .tone-btn.right { border-color: var(--jade); background: var(--jade); color: var(--on-accent); }
    .tone-btn.wrong { border-color: var(--red); background: var(--red); color: var(--on-accent); }
    .choices { display: flex; justify-content: center; gap: 12px; }
    .cloze { font-size: 1.5rem; padding: 12px 22px; border-radius: 12px; border: 2px solid var(--btn-bg); background: var(--btn-bg); color: var(--btn-text); cursor: pointer; }
    .cloze .kbd { font-family: var(--sans); vertical-align: middle; }
    .cloze:hover { background: var(--btn-hover); }
    .cloze.right { border-color: var(--jade); background: var(--jade); color: var(--on-accent); }
    .cloze.wrong { border-color: var(--red); background: var(--red); color: var(--on-accent); }
    .chat { display: flex; flex-direction: column; gap: 12px; }
    .bubble { align-self: flex-start; background: var(--paper); border: 1px solid var(--line); border-radius: 16px 16px 16px 4px;
              padding: 10px 14px; display: flex; gap: 10px; align-items: center; font-size: 1.4rem; }
    .bubble.me { align-self: flex-end; background: var(--jade-soft); border-radius: 16px 16px 4px 16px; }
    .who { font-size: .72rem; color: var(--ink-3); font-family: var(--sans); }
    .dots { color: var(--ink-3); }
    .back { margin-top: 24px; padding-top: 22px; border-top: 1px dashed var(--line); display: grid; gap: 8px; animation: rise .2s ease-out; }
    @keyframes rise { from { opacity: 0; transform: translateY(6px); } }
    .verdict { font-weight: 700; color: var(--red); } .verdict.ok { color: var(--jade); }
    .hanzi-l { font-size: 2.6rem; } .sentence-l { font-size: 1.7rem; }
    .pinyin.l { font-size: 1.2rem; }
    .meaning { font-size: 1.15rem; font-weight: 600; }
    .note { background: var(--gold-soft); border-radius: 10px; padding: 10px 14px; }
    .example { background: var(--paper); border-radius: 10px; padding: 10px 12px; align-items: flex-start; }
    .pattern { display: inline-block; justify-self: start; background: var(--ink); color: var(--paper); padding: 4px 10px; border-radius: 7px; font-size: .88rem; }
    .actions { margin-top: 26px; display: flex; justify-content: center; }
    .grades { display: grid; grid-auto-flow: column; grid-auto-columns: 1fr; gap: 10px; width: 100%; }
    .g { font: inherit; font-weight: 600; padding: 12px; border-radius: 12px; border: 2px solid var(--btn-bg); background: var(--btn-bg); color: var(--btn-text);
         cursor: pointer; display: flex; flex-direction: column; align-items: center; gap: 2px; }
    .g small { font-weight: 400; color: var(--btn-muted); font-size: .72rem; }
    /* dark text on every grade; the grade's colour is a stripe along the top */
    .g.again { border-top: 6px solid var(--grade-again); } .g.hard { border-top: 6px solid var(--grade-hard); }
    .g.good { border-top: 6px solid var(--grade-good); } .g.easy { border-top: 6px solid var(--grade-easy); }
    .g:hover { background: var(--btn-hover); }
    .toast { position: fixed; top: 80px; left: 50%; transform: translateX(-50%); background: var(--ink); color: var(--paper);
             padding: 10px 18px; border-radius: 999px; z-index: 30; font-weight: 600; animation: rise .2s; }
    .done { padding: 48px 32px; }
    .big-seal { display: inline-grid; place-items: center; width: 96px; height: 96px; border-radius: 22px; background: var(--red);
                color: var(--on-accent); font-size: 56px; font-family: var(--zh-serif); transform: rotate(-5deg); margin-bottom: 18px; }`,
})
export class Session implements OnDestroy {
  private readonly api = inject(Api);
  private readonly speech = inject(Speech);
  private readonly router = inject(Router);
  readonly dialogueId = input<string>();
  readonly practiceId = computed(() => (this.dialogueId() ? Number(this.dialogueId()) : null));

  readonly next = signal<Next | null>(null);
  readonly revealed = signal(false);
  readonly check = signal<Check>(null);
  readonly tonePicks = signal<number[]>([]);
  readonly clozePick = signal<string | null>(null);
  readonly done = signal(0);
  readonly toast = signal<string | null>(null);
  readonly unitCompleted = signal<number | null>(null);
  readonly unitDialogue = signal<number | null>(null);
  private busy = false;

  constructor() {
    effect(() => { this.practiceId(); this.load(); });
  }

  async load() {
    const id = this.practiceId();
    const n = id ? await this.api.practiceNext(id) : await this.api.next();
    this.revealed.set(false);
    this.check.set(null);
    this.tonePicks.set([]);
    this.clozePick.set(null);
    this.next.set(n);
    if (n.kind === 'CARD') setTimeout(() => this.autoplay(n.card!), 150);
    if (n.kind !== 'CARD') this.speech.stop();
  }

  prompt(c: Card) { return PROMPTS[c.type]; }
  autoChecked(c: Card) { return c.type === 'TONE_LISTEN' || c.type === 'GRAMMAR_CLOZE'; }
  toneGlyph(t: number) { return ['', 'ˉ', 'ˊ', 'ˇ', 'ˋ', '·'][t]; }
  plain(text: string) { return text.replace(/\{zh:([^}]+)\}/g, '$1'); }
  clozeText(c: Card) {
    const e = c.example!.example;
    return e.hanzi.replace(e.clozeAnswer, '＿＿');
  }

  private frontAudio(c: Card): { text: string; voice: 'A' | 'B' | 'random' } | null {
    switch (c.type) {
      case 'TONE_LISTEN': return { text: c.tone!.hanzi, voice: 'random' };
      case 'HANZI_TO_MEANING': return { text: c.word!.hanzi, voice: 'A' };
      case 'AUDIO_TO_HANZI': return { text: c.word!.hanzi, voice: 'A' };
      case 'GRAMMAR_MEANING': return { text: c.example!.example.hanzi, voice: 'A' };
      case 'LINE_LISTEN': return { text: c.line!.line.hanzi, voice: c.line!.line.speaker };
      case 'LINE_RESPOND': return { text: c.line!.previous!.hanzi, voice: c.line!.previous!.speaker };
      default: return null;
    }
  }

  private backAudio(c: Card): { text: string; voice: 'A' | 'B' } | null {
    if (c.word) return { text: c.word.hanzi, voice: 'A' };
    if (c.example) return { text: c.example.example.hanzi, voice: 'A' };
    if (c.line) return { text: c.line.line.hanzi, voice: c.line.line.speaker };
    return null;
  }

  private autoplay(c: Card) {
    const a = this.frontAudio(c);
    if (a) this.speech.speak(a.text, { voice: a.voice, rate: c.word || c.tone ? 0.8 : 0.92 });
  }

  playFront(rate?: number) {
    const c = this.next()?.card;
    const a = c && this.frontAudio(c);
    if (a) this.speech.speak(a.text, { voice: a.voice, rate: rate ?? (c.word || c.tone ? 0.8 : 0.92) });
  }

  reveal() {
    const c = this.next()?.card;
    if (!c || this.revealed()) return;
    this.revealed.set(true);
    // Word cards: the word was heard on the front (except English → Chinese, where it would give the answer away),
    // so the answer plays the example sentence.
    if (c.word) {
      const items: { text: string; voice: 'A' | 'B'; rate: number }[] = [];
      if (c.type === 'MEANING_TO_HANZI' || !c.word.example) items.push({ text: c.word.hanzi, voice: 'A', rate: 0.8 });
      if (c.word.example) items.push({ text: c.word.example.hanzi, voice: 'A', rate: 0.92 });
      this.speech.sequence(items);
      return;
    }
    const replayed = c.type === 'TONE_LISTEN' || c.type === 'GRAMMAR_MEANING' || c.type === 'LINE_LISTEN';
    const a = this.backAudio(c);
    if (a && !replayed) this.speech.speak(a.text, { voice: a.voice, rate: 0.92 });
  }

  pickTone(i: number, t: number) {
    const c = this.next()?.card;
    if (!c?.tone || this.check()) return;
    const picks = [...this.tonePicks()];
    picks[i] = t;
    this.tonePicks.set(picks);
    const expected = c.tone.spokenTones;
    if (expected.every((_, k) => picks[k] !== undefined)) {
      this.check.set(expected.every((v, k) => v === picks[k]) ? 'right' : 'wrong');
      this.revealed.set(true);
    }
  }

  pickCloze(choice: string) {
    const c = this.next()?.card;
    if (!c?.example || this.check()) return;
    this.clozePick.set(choice);
    this.check.set(choice === c.example.example.clozeAnswer ? 'right' : 'wrong');
    this.revealed.set(true);
    this.speech.speak(c.example.example.hanzi, { rate: 0.92 });
  }

  async grade(g: Grade) {
    const c = this.next()?.card;
    if (!c || this.busy) return;
    if (this.check() === 'wrong') g = 'AGAIN';
    this.busy = true;
    try {
      const r = await this.api.grade(c.id, g);
      this.done.update(n => n + 1);
      for (const e of r.events) {
        if (e.startsWith('STEP:GRAMMAR')) this.flash('Vocabulary step done: grammar opens now 🎉');
        if (e.startsWith('STEP:VOCABULARY')) this.flash('Vocabulary step starts');
        if (e.startsWith('UNIT_COMPLETE:')) {
          const unitId = Number(e.split(':')[1]);
          this.flash(`Unit ${unitId} complete 🎉`);
          this.unitCompleted.set(unitId);
          this.api.unit(unitId).then(u => this.unitDialogue.set(u.dialogueId));
        }
      }
      await this.load();
    } finally {
      this.busy = false;
    }
  }

  async startUnit() { await this.api.introSeen(); this.unitCompleted.set(null); this.unitDialogue.set(null); await this.load(); }
  async grammarSeen() { await this.api.grammarSeen(this.next()!.grammarPoint!.id); await this.load(); }

  private flash(text: string) {
    this.toast.set(text);
    setTimeout(() => { if (this.toast() === text) this.toast.set(null); }, 2600);
  }

  @HostListener('document:keydown', ['$event'])
  onKey(e: KeyboardEvent) {
    if (e.metaKey || e.ctrlKey || e.altKey) return;
    const n = this.next();
    if (!n) return;
    const key = e.key;
    if (n.kind === 'UNIT_INTRO' && key === ' ') { e.preventDefault(); this.startUnit(); return; }
    if (n.kind === 'GRAMMAR_INTRO' && key === ' ') { e.preventDefault(); this.grammarSeen(); return; }
    if (n.kind === 'DONE' && key === 'Enter') { this.router.navigateByUrl('/'); return; }
    if (n.kind !== 'CARD') return;
    const c = n.card!;
    if (key === 'r' || key === 'R') { this.playFront(); return; }
    if (c.type === 'TONE_LISTEN' && !this.check() && /^[1-5]$/.test(key)) {
      const i = this.tonePicks().filter(x => x !== undefined).length;
      this.pickTone(i, Number(key));
      return;
    }
    if (c.type === 'GRAMMAR_CLOZE' && !this.check() && /^[1-3]$/.test(key)) {
      this.pickCloze(c.example!.example.clozeChoices[Number(key) - 1]);
      return;
    }
    if (key === ' ' || key === 'Enter') {
      e.preventDefault();
      if (!this.revealed()) { if (!this.autoChecked(c)) this.reveal(); }
      else this.grade(this.check() === 'wrong' ? 'AGAIN' : 'GOOD');
      return;
    }
    if (this.revealed() && /^[1-4]$/.test(key)) {
      const g = (['AGAIN', 'HARD', 'GOOD', 'EASY'] as Grade[])[Number(key) - 1];
      if (g === 'AGAIN' && this.check() === 'right') return;
      this.grade(g);
    }
  }

  ngOnDestroy() { this.speech.stop(); }
}
