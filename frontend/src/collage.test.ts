import { describe, expect, it } from 'vitest';

import { parseClipboard, parseLevelCell, planCollage, splitClipboard } from './collage';
import type { CollageOptions } from './collage';
import { avecNiveau, casesAPrefiller } from './niveauxParDefaut';
import type { Level } from './saisie';
import type { Annotation, NoteDevoir } from './types';

const levels: Level[] = [4, 3, 2, 1].map((ordre) => ({ value: ordre - 1, ordre, libelle: `Niveau ${ordre}`, couleur: '#000', lettre: ['', 'D', 'C', 'B', 'A'][ordre] }));
const annotations: Annotation[] = [
  { id: 1, libelle: 'Absent', libelle_court: 'ABS' },
  { id: 2, libelle: 'Non noté', libelle_court: 'NN' },
];
const eleves = [
  { id: 'e1', lastName: 'Dupont', firstName: 'Léa' },
  { id: 'e2', lastName: 'Martin', firstName: 'Jean-Paul' },
  { id: 'e3', lastName: 'Durand', firstName: 'Marc' },
  { id: 'e4', lastName: 'Durand', firstName: 'Marc' },
];
const opts = (over: Partial<CollageOptions> = {}): CollageOptions => ({
  eleves, parOrdre: false, isEvaluated: true, diviseur: 20, annotations, levels, competenceIds: [10], ...over,
});

describe('splitClipboard', () => {
  it('découpe par tabulation, ignore les lignes vides et les fins de ligne Windows', () => {
    expect(splitClipboard('Dupont Léa\t12,5\t3\r\n\r\n"Martin Jean-Paul"\t8\t\n')).toEqual([
      ['Dupont Léa', '12,5', '3'],
      ['Martin Jean-Paul', '8', ''],
    ]);
  });
  it('se rabat sur le point-virgule sans tabulation', () => {
    expect(splitClipboard('Dupont Léa;12;3')).toEqual([['Dupont Léa', '12', '3']]);
  });
});

describe('parseLevelCell', () => {
  it('accepte numéro, lettre, libellé ; vide = intact ; inconnu = null', () => {
    expect(parseLevelCell('3', levels)).toBe(2);
    expect(parseLevelCell('a', levels)).toBe(3);
    expect(parseLevelCell('niveau 1', levels)).toBe(0);
    expect(parseLevelCell('', levels)).toBeUndefined();
    expect(parseLevelCell('9', levels)).toBeNull();
  });
});

describe('parseClipboard', () => {
  it('nom, note, niveau : virgule décimale, nom inversé et accents ignorés', () => {
    const l = parseClipboard('Dupont Lea\t12,5\t3\nJean-Paul Martin\t8\t1', opts());
    expect(l[0]).toMatchObject({ eleveId: 'e1', erreur: null, note: { kind: 'note', valeur: 12.5 }, niveaux: [{ idCompetence: 10, value: 2 }] });
    expect(l[1]).toMatchObject({ eleveId: 'e2', erreur: null, note: { kind: 'note', valeur: 8 } });
  });
  it('signale un élève inconnu, un homonyme, un doublon, une note et un niveau invalides, trop de colonnes', () => {
    const l = parseClipboard(
      ['Inconnu Paul\t10\t1', 'Durand Marc\t10\t1', 'Dupont Léa\t10\t1', 'Dupont Léa\t11\t1', 'Martin Jean-Paul\tabc\t1', 'Martin Jean-Paul\t10\t9', 'Martin Jean-Paul\t10\t1\t1\t1'].join('\n'),
      opts(),
    );
    expect(l.map((x) => x.erreur)).toEqual(['inconnu', 'ambigu', null, 'doublon', 'note', 'niveau', 'colonnes']);
  });
  it('mode par ordre de la liste, sans colonne de noms ; ligne au-delà de la liste = inconnue', () => {
    const l = parseClipboard('10\t1\n\n12\t2\n1\t1\n2\t1\n3\t1', opts({ parOrdre: true }));
    expect(l.map((x) => x.eleveId)).toEqual(['e1', 'e2', 'e3', 'e4', null]);
    expect(l[4].erreur).toBe('inconnu');
  });
  it('évaluation sans note : pas de colonne note ; annotation acceptée', () => {
    const l = parseClipboard('Dupont Léa\t2', opts({ isEvaluated: false }));
    expect(l[0].note).toBeNull();
    expect(l[0].niveaux).toEqual([{ idCompetence: 10, value: 1 }]);
    expect(parseClipboard('Dupont Léa\tabs', opts())[0].note).toMatchObject({ kind: 'annotation' });
  });
});

describe('planCollage', () => {
  const notes = new Map<string, NoteDevoir>();
  it('écrit notes et niveaux des lignes valides seulement ; cellules vides intactes', () => {
    const l = parseClipboard('Dupont Léa\t12\t3\nInconnu\t5\t1\nMartin Jean-Paul\t\t', opts());
    const p = planCollage(l, notes, annotations, true, () => false);
    expect(p.notes).toEqual([{ eleveId: 'e1', write: { kind: 'note', valeur: 12, replacesAnnotation: false } }]);
    expect(p.niveaux).toEqual([{ id_eleve: 'e1', id_competence: 10, evaluation: 2 }]);
    expect(p.lignesAppliquees).toBe(1);
  });
  it('une annotation ou un élève déjà retiré : niveaux ignorés', () => {
    const l = parseClipboard('Dupont Léa\tabs\t3\nMartin Jean-Paul\t\t2', opts());
    const p = planCollage(l, notes, annotations, true, (id) => id === 'e2');
    expect(p.niveaux).toEqual([]);
    expect(p.niveauxIgnores).toBe(2);
  });
});

describe('niveaux par défaut', () => {
  it('remplit les cases vides ou non évaluées, pas les élèves retirés ni les cases déjà évaluées', () => {
    const grid = new Map([
      ['e1|10', { id: 1, id_eleve: 'e1', id_competence: 10, evaluation: 2 }],
      ['e2|10', { id: 2, id_eleve: 'e2', id_competence: 10, evaluation: -1 }],
    ]);
    const t = casesAPrefiller(avecNiveau({}, 10, 1), ['e1', 'e2', 'e3', 'e4'], grid, (id) => id === 'e4');
    expect(t).toEqual([
      { id_eleve: 'e2', id_competence: 10, evaluation: 1 },
      { id_eleve: 'e3', id_competence: 10, evaluation: 1 },
    ]);
    expect(avecNiveau({ 10: 1 }, 10, null)).toEqual({});
  });
});
