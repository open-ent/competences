import { describe, expect, it } from 'vitest';

import { evolutionPoints, proportions } from './suivi';

const ev = (id: number, evaluation: number, patch: Record<string, unknown> = {}) => ({ id_competences_notes: id, evaluation, id_devoir: id, id_competence: 1, ...patch });

describe('proportions de niveaux', () => {
  it('rien sans évaluation', () => {
    expect(proportions([])).toEqual([]);
  });
  it('part de chaque niveau, triée, parts vides omises', () => {
    const r = proportions([ev(1, 3), ev(2, 3), ev(3, 1), ev(4, -1)]);
    expect(r.map((s) => [s.value, s.count, Math.round(s.percent)])).toEqual([[-1, 1, 25], [1, 1, 25], [3, 2, 50]]);
  });
  it('une même note rencontrée deux fois ne compte qu’une fois', () => {
    const r = proportions([ev(1, 2), ev(1, 2), ev(2, 0)]);
    expect(r.map((s) => [s.value, Math.round(s.percent)])).toEqual([[0, 50], [2, 50]]);
  });
  it('compte une fois un même couple devoir/compétence', () => {
    const r = proportions([ev(1, 2, { id_devoir: 9 }), ev(2, 2, { id_devoir: 9 })]);
    expect(r[0]).toMatchObject({ value: 2, count: 1, percent: 100 });
  });
});

describe('points du graphique d’évolution', () => {
  it('écarte les non évalués et trie par date', () => {
    const r = evolutionPoints([
      { evaluation: 2, evaluation_date: '2026-03-01', evaluation_libelle: 'B', formative: false },
      { evaluation: -1, evaluation_date: '2026-01-01', evaluation_libelle: 'X', formative: false },
      { evaluation: 1, evaluation_date: '2026-02-01', evaluation_libelle: 'A', formative: true },
    ]);
    expect(r.map((p) => p.label)).toEqual(['A', 'B']);
    expect(r[0].formative).toBe(true);
  });
});

import { acquisitionsParDomaine, domaineIds, type CompetenceEvaluation } from './suivi';

describe('graphique des acquisitions', () => {
  const table = [
    { valmin: 1, valmax: 2, ordre: 1, libelle: 'a' },
    { valmin: 2, valmax: 3, ordre: 2, libelle: 'b' },
    { valmin: 3, valmax: 4, ordre: 3, libelle: 'c' },
    { valmin: 4, valmax: 4, ordre: 4, libelle: 'd' },
  ];
  const e = (id_domaine: number, evaluation: number, patch: Partial<CompetenceEvaluation> = {}) =>
    ({ id_domaine, evaluation, id_matiere: 'm1', niveau_final: null, niveau_final_annuel: null, formative: false, ...patch }) as CompetenceEvaluation;
  const arbre = [
    { id: 1, libelle: 'Langages', codification: 'D1', niveau: 1, domaines: [{ id: 11, libelle: 'Langue', codification: 'D1.1', niveau: 2 }] },
    { id: 2, libelle: 'Méthodes', codification: 'D2', niveau: 1 },
    { id: 3, libelle: 'Vide', codification: 'D3', niveau: 1 },
  ];
  const opts = { average: false, isYear: false };

  it('rassemble un domaine et ses sous-domaines', () => {
    expect([...domaineIds(arbre[0])].sort()).toEqual([1, 11]);
  });
  it('niveau sur 4 par domaine de premier niveau, null sans évaluation notée', () => {
    const r = acquisitionsParDomaine(arbre, [e(11, 1), e(11, 2), e(2, -1)], table, opts, ['atteint']);
    expect(r.map((x) => x.values.atteint)).toEqual([3, null, null]);
  });
  it('le niveau final prime sur le niveau atteint, qui reste disponible séparément', () => {
    const r = acquisitionsParDomaine(arbre, [e(1, 0, { niveau_final: 3 })], table, opts, ['atteint', 'final']);
    expect(r[0].values).toEqual({ atteint: 1, final: 4 });
  });
  it('un positionnement non demandé reste vide, et le formatif ne compte pas', () => {
    const r = acquisitionsParDomaine(arbre, [e(1, 3, { formative: true }), e(2, 2)], table, opts, ['final']);
    expect(r.map((x) => x.values)).toEqual([{ atteint: null, final: null }, { atteint: null, final: 3 }, { atteint: null, final: null }]);
  });
});
