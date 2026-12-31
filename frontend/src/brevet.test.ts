import { describe, expect, it } from 'vitest';

import { lireMoyenne, periodesReglementaires, tableauBrevet } from './brevet';

const matieres = [
  { id: 'fr', name: 'Français' },
  { id: 'ma', name: 'Mathématiques' },
  { id: 'la', name: 'Latin' },
  { id: 'eps', name: 'EPS' },
];
const periode = (moyennes: Record<string, unknown>) => ({ eleves: [{ id: 'e1', displayName: 'Alice', moyenneFinale: moyennes }], matieresFacultatives: ['la'] });

describe('contrôle continu du brevet', () => {
  it('fait la moyenne des périodes puis des disciplines, et ajoute les points du latin au-dessus de 10', () => {
    const t = tableauBrevet([periode({ fr: '11,0', ma: 13, la: 16 }), periode({ fr: 13, ma: '15', la: 'NN' })], matieres);
    expect(t.matieres.map((m) => m.id)).toEqual(['fr', 'ma', 'la']);
    expect(t.lignes[0].moyennes).toEqual([12, 14, 16]);
    expect(t.lignes[0].note).toBe(16);
  });

  it('ne pénalise pas un latin inférieur à 10 et plafonne à 20', () => {
    expect(tableauBrevet([periode({ fr: 12, ma: 14, la: 6 })], matieres).lignes[0].note).toBe(13);
    expect(tableauBrevet([periode({ fr: 19, ma: 20, la: 18 })], matieres).lignes[0].note).toBe(20);
  });

  it('signale la discipline obligatoire notée dans la classe mais pas pour l’élève, sans la compter comme zéro', () => {
    const t = tableauBrevet(
      [{ eleves: [{ id: 'e1', displayName: 'Alice', moyenneFinale: { fr: 12, eps: 15 } }, { id: 'e2', displayName: 'Bruno', moyenneFinale: { fr: 8, eps: 'NN' } }] }],
      matieres,
    );
    expect(t.lignes[1]).toMatchObject({ name: 'Bruno', note: 8, manquantes: ['EPS'] });
    expect(t.lignes[0].manquantes).toEqual([]);
  });

  it('ne donne aucune note à un élève sans moyenne', () => {
    expect(tableauBrevet([periode({})], matieres).lignes[0].note).toBeNull();
  });

  it('écarte l’année et les périodes spécifiques', () => {
    const p = (id: number | null, type: number, libelle?: string) => ({ id, id_type: id ?? 0, type, ordre: id ?? 0, libelle, timestamp_dt: '', timestamp_fn: '', date_fin_saisie: null });
    expect(periodesReglementaires([p(null, 0), p(2, 3), p(1, 3), p(9, 4, 'Brevet blanc')]).map((x) => x.id)).toEqual([1, 2]);
  });

  it('lit les moyennes écrites avec une virgule', () => {
    expect([lireMoyenne('12,5'), lireMoyenne('NN'), lireMoyenne(''), lireMoyenne(undefined)]).toEqual([12.5, null, null, null]);
  });
});
