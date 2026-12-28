export interface Word {
  id: number;
  hanzi: string;
  pinyin: string;
  meaning: string;
}

export type CreateWord = Omit<Word, 'id'>;
