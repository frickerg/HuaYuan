import { Component } from '@angular/core';
import { WordList } from './words/word-list';

@Component({
  imports: [WordList],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {}
