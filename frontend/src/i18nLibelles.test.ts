import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import i18next from 'i18next';
import { INTERPOLATION } from './i18nConfig';

// Les libellés sont rendus avec l'interpolation [[ ]] : une variable écrite {{x}} resterait
// affichée telle quelle (ex. « {{count}} élèves distincts dans : {{groups}} »).
const dossier = resolve(__dirname, '../../src/main/resources/i18n');
const langues = ['fr', 'en'] as const;

function charger(lng: string): Record<string, string> {
  return JSON.parse(readFileSync(resolve(dossier, `${lng}.json`), 'utf8'));
}

describe('libellés React de competences', () => {
  for (const lng of langues) {
    it(`${lng} : aucune clé react n'utilise l'interpolation {{ }}`, () => {
      const fautives = Object.entries(charger(lng))
        .filter(([k, v]) => k.startsWith('competences.react.') && /\{\{.*?\}\}/.test(v))
        .map(([k]) => k);
      expect(fautives).toEqual([]);
    });

    it(`${lng} : le relevé multi-groupes affiche ses variables`, async () => {
      const i18n = i18next.createInstance();
      await i18n.init({
        lng, fallbackLng: lng, keySeparator: false, nsSeparator: false,
        interpolation: { ...INTERPOLATION },
        resources: { [lng]: { translation: charger(lng) } },
      });
      const lu = i18n.t('competences.react.releve.multi.readonly', { count: 42, groups: '6A, 6B' });
      expect(lu).toContain('42');
      expect(lu).toContain('6A, 6B');
      expect(lu).not.toMatch(/\{\{|\[\[/);
      const ecartes = i18n.t('competences.react.releve.multi.skipped', { groups: '5C' });
      expect(ecartes).toContain('5C');
      expect(ecartes).not.toMatch(/\{\{|\[\[/);
    });
  }
});
