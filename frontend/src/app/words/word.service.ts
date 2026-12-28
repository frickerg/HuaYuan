import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CreateWord, Word } from './word';

@Injectable({ providedIn: 'root' })
export class WordService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/words';

  getAll(query = ''): Observable<Word[]> {
    const params = query ? new HttpParams().set('q', query) : undefined;
    return this.http.get<Word[]>(this.baseUrl, { params });
  }

  create(word: CreateWord): Observable<Word> {
    return this.http.post<Word>(this.baseUrl, word);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
