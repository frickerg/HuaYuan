import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type UnitState = 'LOCKED' | 'OPEN' | 'CURRENT' | 'COMPLETE';
export type Step = 'TONES' | 'VOCABULARY' | 'GRAMMAR' | 'QUIZ' | 'DONE';
export type Grade = 'AGAIN' | 'HARD' | 'GOOD' | 'EASY';
export type CardType =
  | 'TONE_LISTEN' | 'HANZI_TO_MEANING' | 'AUDIO_TO_HANZI' | 'MEANING_TO_HANZI'
  | 'GRAMMAR_MEANING' | 'GRAMMAR_CLOZE' | 'GRAMMAR_PRODUCE'
  | 'LINE_LISTEN' | 'LINE_RESPOND' | 'LINE_PRODUCE';

export interface Sentence { hanzi: string; pinyin: string; translation: string; }
export interface Word {
  id: number; unitId: number; hanzi: string; pinyin: string; meaning: string;
  partOfSpeech: string | null; note: string | null; example: Sentence | null;
}
export interface ToneItem {
  id: string; group: string; hanzi: string; pinyin: string; spokenTones: number[];
  writtenTones: number[] | null; meaning: string; note: string | null;
}
export interface Example {
  id: number; hanzi: string; pinyin: string; translation: string; note: string | null;
  clozeAnswer: string; clozeChoices: string[];
}
export interface GrammarPoint {
  id: string; unitId: number; title: string; pattern: string; explanation: string;
  contrastGroup: string | null; introduced: boolean; examples: Example[];
}
export interface Line {
  id: number; position: number; speaker: 'A' | 'B'; speakerName: string;
  hanzi: string; pinyin: string; translation: string;
}
export interface UnitIntro {
  id: number; position: number; title: string; what: string; culture: string; pronunciation: string;
}
export interface Card {
  id: number; type: CardType; queue: 'MAIN' | 'PRACTICE'; isNew: boolean; unitId: number;
  word: Word | null; tone: ToneItem | null;
  example: { example: Example; point: GrammarPoint } | null;
  line: { line: Line; previous: Line | null; dialogueId: number; dialogueTitle: string } | null;
}
export interface Next {
  kind: 'UNIT_INTRO' | 'GRAMMAR_INTRO' | 'CARD' | 'DONE';
  card: Card | null; unit: UnitIntro | null; grammarPoint: GrammarPoint | null;
  counts: { dueNow: number; reviewedToday: number; newLeftToday: number };
  message: string | null; nextDueAt: number | null;
  /** Set when the session waits for this conversation's test. */
  dialogueId: number | null;
}
export interface ReviewResult { intervalDays: number; dueAt: number; events: string[]; }
export interface PathUnit {
  id: number; position: number; title: string; state: UnitState; currentStep: Step | null;
  introduced: number; total: number; wordCount: number; dialogueId: number | null; quizPassed: boolean;
}
export interface UnitDetail {
  unit: UnitIntro; state: UnitState; currentStep: Step | null; quizPassed: boolean; words: Word[]; tones: ToneItem[];
  grammar: GrammarPoint[]; dialogueId: number | null; dialogueTitle: string | null;
}
export interface LibraryEntry {
  unit: UnitIntro; completedAt: number; dialogueId: number | null; dialogueTitle: string | null;
  wordCount: number; grammarCount: number; lastListenedAt: number | null;
  lastScore: number | null; lastTotal: number | null;
}
export interface Token { text: string; kind: 'WORD' | 'NAME' | 'PUNCT' | 'UNKNOWN'; pinyin: string | null; meaning: string | null; }
export interface Dialogue {
  id: number; unitId: number; unitTitle: string; title: string; topic: string; setting: string;
  speakerA: string; speakerB: string;
  lines: { line: Line; tokens: Token[] }[];
  questions: { position: number; question: string; choices: string[] }[];
}
export interface QuizResult {
  score: number; total: number; correctAnswers: number[]; passed: boolean; passScore: number; unlockedUnitId: number | null;
}
export interface Stats {
  currentUnitId: number; currentUnitTitle: string; currentStep: Step; stepIntroduced: number; stepTotal: number;
  dueToday: { tones: number; words: number; grammar: number };
  newLeftToday: number; reviewedToday: number; streak: number;
  forecast: { date: string; count: number }[];
  listenAgain: { dialogueId: number; title: string; unitId: number; unitTitle: string; lastListenedAt: number | null } | null;
  wordsStarted: number; wordsTotal: number; today: string; dayOffset: number; demoTools: boolean;
  testDialogueId: number | null;
}

/** All calls to the Spring Boot backend, as promises. */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  private get<T>(url: string) { return firstValueFrom(this.http.get<T>('/api' + url)); }
  private post<T>(url: string, body: unknown = {}) { return firstValueFrom(this.http.post<T>('/api' + url, body)); }

  stats() { return this.get<Stats>('/stats'); }
  path() { return this.get<PathUnit[]>('/path'); }
  unit(id: number) { return this.get<UnitDetail>(`/units/${id}`); }
  library() { return this.get<LibraryEntry[]>('/library'); }
  grammar() { return this.get<GrammarPoint[]>('/grammar'); }
  next() { return this.get<Next>('/session/next'); }
  practiceNext(dialogueId: number) { return this.get<Next>(`/practice/next?dialogueId=${dialogueId}`); }
  grade(cardId: number, grade: Grade) { return this.post<ReviewResult>(`/reviews/${cardId}`, { grade }); }
  introSeen() { return this.post<void>('/session/intro-seen'); }
  grammarSeen(id: string) { return this.post<void>(`/grammar/${id}/seen`); }
  dialogue(id: number) { return this.get<Dialogue>(`/dialogues/${id}`); }
  listened(id: number) { return this.post<void>(`/dialogues/${id}/listened`); }
  quiz(id: number, answers: number[]) { return this.post<QuizResult>(`/dialogues/${id}/quiz`, { answers }); }
  nextDay() { return this.post<void>('/demo/next-day'); }
  reset() { return this.post<void>('/demo/reset'); }
}
