import { Step } from '../core/api';

export const stepLabel: Record<Step, string> = {
  TONES: 'Sounds & tones',
  VOCABULARY: 'Vocabulary',
  GRAMMAR: 'Grammar',
  QUIZ: 'Conversation test',
  DONE: 'All units done',
};

/** 'missing' for a 404, or the server's explanation of why a unit is locked. */
export function lockMessage(e: unknown): string {
  const err = e as { status?: number; error?: { detail?: string } };
  return err?.status === 403 ? err.error?.detail ?? 'Pass the previous unit\'s conversation test to open this unit.' : 'missing';
}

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
