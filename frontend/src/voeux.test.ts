import { describe, expect, it } from 'vitest';

import { emptyCampaign, isValidCampaign, schoolYearLabel } from './voeux';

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
