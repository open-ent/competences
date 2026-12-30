import { describe, expect, it } from 'vitest';

import { emptyCampaign, frenchDate, isValidCampaign, moveWish, schoolYearLabel } from './voeux';

const ok = { ...emptyCampaign, libelle: 'Vœux de 3ème', id_classes: ['c1'], date_ouverture: '2027-03-01', date_fermeture: '2027-03-15' };

describe('campagne de vœux', () => {
  it('accepte une campagne complète, même d’un seul jour', () => {
    expect(isValidCampaign(ok)).toBe(true);
    expect(isValidCampaign({ ...ok, date_fermeture: ok.date_ouverture })).toBe(true);
  });
  it('refuse ce que le serveur refuse', () => {
    for (const change of [{ libelle: ' ' }, { libelle: 'x'.repeat(121) }, { id_classes: [] }, { date_ouverture: '' },
      { date_fermeture: '2027-02-28' }, { nb_voeux: 0 }, { nb_voeux: 11 }, { nb_voeux: 2.5 }]) {
      expect(isValidCampaign({ ...ok, ...change }), JSON.stringify(change)).toBe(false);
    }
  });
  it('écrit l’année scolaire', () => expect(schoolYearLabel('2026')).toBe('2026-2027'));
});

describe('liste de vœux', () => {
  it('monte et descend un vœu sans sortir de la liste', () => {
    expect(moveWish(['a', 'b', 'c'], 2, -1)).toEqual(['a', 'c', 'b']);
    expect(moveWish(['a', 'b'], 0, -1)).toEqual(['a', 'b']);
    expect(moveWish(['a', 'b'], 1, 1)).toEqual(['a', 'b']);
  });
  it('écrit la date à la française', () => expect(frenchDate('2027-03-15')).toBe('15/03/2027'));
});
