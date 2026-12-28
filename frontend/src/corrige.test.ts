import { describe, expect, it } from 'vitest';

import { CORRIGE_MAX_SIZE, corrigeFamilyFileUrl, corrigeFileUrl, corrigeState, formatSize, isTooLarge } from './corrige';

describe('formatSize', () => {
  it('choisit l’unité lisible', () => {
    expect(formatSize(512)).toBe('512 o');
    expect(formatSize(2048)).toBe('2 Ko');
    expect(formatSize(3 * 1024 * 1024)).toBe('3 Mo');
    expect(formatSize(1.5 * 1024 * 1024)).toBe('1,5 Mo');
  });
});

describe('isTooLarge', () => {
  it('refuse au-delà de 10 Mo seulement', () => {
    expect(isTooLarge({ size: CORRIGE_MAX_SIZE })).toBe(false);
    expect(isTooLarge({ size: CORRIGE_MAX_SIZE + 1 })).toBe(true);
  });
});

describe('corrigeState', () => {
  it('distingue rien, brouillon et publié', () => {
    expect(corrigeState(null)).toBe('none');
    expect(corrigeState({ exists: false })).toBe('none');
    expect(corrigeState({ exists: true, name: 'a.pdf', published: false })).toBe('draft');
    expect(corrigeState({ exists: true, name: 'a.pdf', published: true })).toBe('published');
  });
});

describe('adresses', () => {
  it('enseignant et famille', () => {
    expect(corrigeFileUrl(12)).toBe('/competences/devoir/12/corrige/fichier');
    expect(corrigeFamilyFileUrl(12, 'abc-1')).toBe('/competences/devoir/12/corrige/eleve/abc-1/fichier');
  });
});
