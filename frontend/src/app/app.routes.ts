import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./pages/dashboard').then(m => m.Dashboard), title: 'HuaYuan 话园' },
  { path: 'session', loadComponent: () => import('./pages/session').then(m => m.Session), title: 'Study · HuaYuan' },
  { path: 'practice/:dialogueId', loadComponent: () => import('./pages/session').then(m => m.Session), title: 'Practice · HuaYuan' },
  { path: 'path', loadComponent: () => import('./pages/path').then(m => m.PathPage), title: 'Path · HuaYuan' },
  { path: 'units/:id', loadComponent: () => import('./pages/unit').then(m => m.UnitPage), title: 'Unit · HuaYuan' },
  { path: 'conversation/:id', loadComponent: () => import('./pages/conversation').then(m => m.Conversation), title: 'Conversation · HuaYuan' },
  { path: 'library', loadComponent: () => import('./pages/library').then(m => m.Library), title: 'Library · HuaYuan' },
  { path: 'grammar', loadComponent: () => import('./pages/grammar').then(m => m.GrammarPage), title: 'Grammar · HuaYuan' },
  { path: '**', redirectTo: '' },
];
