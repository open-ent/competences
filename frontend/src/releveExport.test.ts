import { describe, expect, it } from 'vitest';

import { csvOnly, defaultReleveExportOptions, releveCsv, releveExportBody } from './releveExport';

const t = (k: string) => ({ students: 'Élèves', 'average.auto': 'Moyenne auto', 'average.final': 'Moyenne finale', average: 'Moyenne', 'average.class': 'Moyenne de classe', 'evaluations.releve.positionnement': 'Positionnement', 'viescolaire.utils.appreciations': 'Appréciations', 'evaluations.releve.appreciation.classe': 'Appréciation de la classe', 'viescolaire.periode.3': 'Trimestre' })[k] ?? k;

describe('export du relevé périodique', () => {
  it('corps du PDF : colonnes comptées comme l’AngularJS', () => {
    const o = defaultReleveExportOptions([1]);
    const body = releveExportBody(o, { idMatiere: 'm', idClasse: 'c', idEtablissement: 's', idPeriode: 1, typeClasse: 0, classeName: '4A', matiere: 'Maths' });
    // 6 options cochées + 1 moyenne et 1 positionnement de sous-matière, moins un.
    expect(body.colspan).toBe(7);
    // positionnement de sous-matière + positionnement final + appréciation.
    expect(body.moyspan).toBe(3);
    expect(body).toMatchObject({ fileType: 'pdf', classeName: '4A', matiere: 'Maths' });
  });

  it('notes et périodes précédentes n’existent qu’en CSV', () => {
    expect(csvOnly(defaultReleveExportOptions([]))).toBe(false);
    expect(csvOnly({ ...defaultReleveExportOptions([]), withNotes: true })).toBe(true);
  });

  it('CSV : notes et annotations, moyenne « NN », appréciation sur une ligne, moyenne et appréciation de classe', () => {
    const o = { ...defaultReleveExportOptions([]), fileType: 'csv' as const, withNotes: true, positionnementFinal: false, previousAverages: true };
    const csv = releveCsv(
      o,
      {
        eleves: [
          { id: 'e1', displayName: 'Baron Inès', moyenne: 15, moyenneFinale: 16, appreciation_matiere_periode: `Bien${String.fromCharCode(10)}lancée`, averages: [{ id_periode: 3, moyenne: 14 }] },
          { id: 'e2', displayName: 'Bernard Léa', moyenne: 12, moyenneFinale: null },
        ],
        notes: [
          { id_devoir: 1, id_eleve: 'e1', valeur: '15', annotation: null },
          { id_devoir: 1, id_eleve: 'e2', valeur: null, annotation: 1 },
        ],
        _moyenne_classe: { null: { moyenne: 13.5 }, nullFinal: { moyenne: 14 } },
        appreciation_classe: { appreciation: 'Classe sérieuse' },
      },
      { t, devoirs: [{ id: 1, name: 'Contrôle' }], annotationOf: () => 'ABS', sousMatieres: [], previous: [{ id_type: 3, type: 3, ordre: 1 }] },
    );
    const [header, l1, l2, classe, apprec] = csv.replace('﻿', '').split('\r\n');
    expect(header).toBe('Élèves; Contrôle; Moyenne auto; Moyenne finale; Moyenne; Appréciations; MoyenneT1');
    expect(l1).toBe('Baron Inès;15;15;16;16;Bien lancée;14');
    expect(l2).toBe('Bernard Léa;ABS;12;NN;NN; ;');
    expect(classe).toBe('Moyenne de classe;13.5;14');
    expect(apprec).toBe('Appréciation de la classe;Classe sérieuse');
  });
});

import { recapEvalCsv } from './releveExport';

describe('récapitulatif des niveaux en CSV', () => {
  it('codes des domaines, moyennes par élève, puis légende', () => {
    const csv = recapEvalCsv(
      {
        classe: '4ème-1',
        periode: 'Semestre 1',
        domaines: [{ codification: 'D1.1', libelle: 'Langue française' }, { codification: 'D2', libelle: 'Méthodes' }],
        eleves: [{ nom: 'Baron Inès', notes: [{}, { moyenne: '2,0' }] }],
      },
      (k) => ({ 'evaluations.classe.groupe': 'Classe / Groupe', 'viescolaire.utils.periode': 'Période' })[k] ?? k,
    );
    expect(csv.replace('\ufeff', '').split('\n')).toEqual([
      'Classe / Groupe : ;4ème-1',
      'Période : ;Semestre 1',
      ';D1.1;D2',
      'Baron Inès;;2,0',
      '',
      'D1.1 /Langue française',
      'D2 /Méthodes',
    ]);
  });
});

import { tableauMoyennesCsv } from './releveExport';

describe('tableau des moyennes en CSV', () => {
  const t = (k: string) => ({ matieres: 'Matières', teachers: 'Enseignants', 'average.min': 'Moy. gén.', 'viescolaire.classe.moyenne': 'Moyenne de la classe', 'evaluations.classe.groupe': 'Classe', 'viescolaire.utils.periode': 'Période' })[k] ?? k;
  const options = { moyenneMat: true, positionnementFinal: false, averageFinal: true, statistiques: true, appreciation: false, avisConseil: false, avisOrientation: false };

  it('le CSV nomme la matière facultative en toutes lettres', () => {
    const csv = tableauMoyennesCsv(
      { eleves: [], statistiques: { m1: { moyenne: { moyenne: 16, minimum: 15, maximum: 17 } } }, matieresFacultatives: ['m1'] },
      [{ id: 'm1', name: 'Latin' }],
      options,
      { t: (k: string) => (k === 'service.facultatif' ? 'facultatif' : t(k)), classeName: '4ème-1', periodeName: 'Semestre 1', teachersOf: () => '' },
    )!;
    expect(csv).toContain('Matières;Latin (facultatif);Moy. gén.');
  });

  it('matières notées seulement, nombres à la française, statistiques de classe', () => {
    const csv = tableauMoyennesCsv(
      {
        eleves: [{ displayName: 'Baron Inès', moyenneFinale: { m1: 16.5 }, moyenne_generale: 16.5 }, { displayName: 'Bernard Léa' }],
        statistiques: {
          m1: { moyenne: { moyenne: 16, minimum: 15.5, maximum: 16.5 } },
          m2: { moyenne: { moyenne: null } },
          moyenne_generale: { moyenne: 16, minimum: 15.5, maximum: 16.5 },
        },
      },
      [{ id: 'm1', name: 'Mathématiques' }, { id: 'm2', name: 'Musique' }],
      options,
      { t, classeName: '4ème-1', periodeName: 'Semestre 1', teachersOf: () => 'Martin Amélie' },
    )!;
    expect(csv.replace('﻿', '').split('\r\n').slice(0, 9)).toEqual([
      'Classe : 4ème-1',
      'Période : Semestre 1',
      'Matières;Mathématiques;Moy. gén.',
      'Enseignants;Martin Amélie',
      'Baron Inès;16,5;16,5',
      'Bernard Léa;;NN',
      'Moyenne de la classe;16;16',
      'Minimum;15,5;15,5',
      'Maximum;16,5;16,5',
    ]);
  });

  it('aucune matière notée : pas de fichier', () => {
    expect(tableauMoyennesCsv({ eleves: [], statistiques: {} }, [{ id: 'm', name: 'M' }], options, { t, classeName: '', periodeName: '', teachersOf: () => '' })).toBeNull();
  });
});

import { moyennesTable } from './releveExport';

describe('tableau des moyennes affiché', () => {
  const data = {
    eleves: [
      { displayName: 'Zoé B', moyenneFinale: { m1: 12.5, m2: 'NN' }, moyenne_generale: 12.5 },
      { displayName: 'Anne A', moyenneFinale: { m1: 9, m2: 15 }, moyenne_generale: 12 },
    ],
    statistiques: {
      m1: { moyenne: { moyenne: 10.75, minimum: 9, maximum: 12.5 } },
      m2: { moyenne: { moyenne: 15, minimum: 15, maximum: 15 } },
      m3: { moyenne: { moyenne: 'NN', minimum: 'NN', maximum: 'NN' } },
      moyenne_generale: { moyenne: 12.25, minimum: 12, maximum: 12.5 },
    },
  } as never;
  const matieres = [{ id: 'm1', name: 'Maths' }, { id: 'm2', name: 'Français' }, { id: 'm3', name: 'Arts' }];
  const ctx = { teachersOf: (id: string) => `prof-${id}`, labels: { moyenne: 'Moyenne', minimum: 'Min', maximum: 'Max' } };

  it('écarte les matières sans moyenne, trie les élèves, formate à la française', () => {
    const t = moyennesTable(data, matieres, ctx)!;
    expect(t.matieres.map((m) => m.name)).toEqual(['Maths', 'Français']);
    expect(t.lignes.map((l) => l.name)).toEqual(['Anne A', 'Zoé B']);
    expect(t.lignes[1].cells).toEqual(['12,5', 'NN']);
    expect(t.pied[0]).toEqual({ label: 'Moyenne', cells: ['10,75', '15'], generale: '12,25' });
    expect(t.pied[2].generale).toBe('12,5');
  });
  it('marque les matières facultatives sans les écarter', () => {
    const t = moyennesTable({ ...(data as object), matieresFacultatives: ['m2'] } as never, matieres, ctx)!;
    expect(t.matieres.map((m) => [m.id, m.facultatif])).toEqual([['m1', false], ['m2', true]]);
    expect(moyennesTable(data, matieres, ctx)!.matieres.every((m) => !m.facultatif)).toBe(true);
  });
  it('rien à afficher sans aucune moyenne', () => {
    expect(moyennesTable({ eleves: [], statistiques: {} }, matieres, ctx)).toBeNull();
  });
});
