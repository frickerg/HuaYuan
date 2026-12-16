import { Step } from '../core/api';

export const stepLabel: Record<Step, string> = {
  TONES: 'Sounds & tones',
  VOCABULARY: 'Vocabulary',
  GRAMMAR: 'Grammar',
  DONE: 'All units done',
};

export function toneNumberToMark(tone: number): string {
  return ['', 'ˉ', 'ˊ', 'ˇ', 'ˋ', '·'][tone] ?? '?';
}

export function relativeDay(ms: number | null): string {
  if (ms == null) return 'never';
  const days = Math.round((Date.now() - ms) / 86_400_000);
  if (days <= 0) return 'today';
  if (days === 1) return 'yesterday';
  return `${days} days ago`;
}
