import { describe, expect, it } from 'vitest';
import i18next from 'i18next';
import fr from '../../src/main/resources/i18n/fr.json';
import en from '../../src/main/resources/i18n/en.json';
import { INTERPOLATION } from './i18nConfig';

// Les libellés sont rendus avec l'interpolation [[ ]] : une variable écrite {{x}} resterait
// affichée telle quelle (ex. « {{count}} élèves distincts dans : {{groups}} »).
const libelles: Record<'fr' | 'en', Record<string, string>> = { fr, en };
const langues = ['fr', 'en'] as const;

describe('libellés React de competences', () => {
  for (const lng of langues) {
    it(`${lng} : aucune clé react n'utilise l'interpolation {{ }}`, () => {
      const fautives = Object.entries(libelles[lng])
        .filter(([k, v]) => k.startsWith('competences.react.') && /\{\{.*?\}\}/.test(v))
        .map(([k]) => k);
      expect(fautives).toEqual([]);
    });

    it(`${lng} : le relevé multi-groupes affiche ses variables`, async () => {
      const i18n = i18next.createInstance();
      await i18n.init({
        lng, fallbackLng: lng, keySeparator: false, nsSeparator: false,
        interpolation: { ...INTERPOLATION },
        resources: { [lng]: { translation: libelles[lng] } },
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
