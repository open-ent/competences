/**
 * Saisie rapide : collage depuis un tableur (Excel, LibreOffice, Sheets) dans la saisie d'une évaluation.
 * Le presse-papiers d'un tableur est du texte : une ligne par rangée, les colonnes séparées par une tabulation.
 * Colonnes attendues : élève (« Nom Prénom » ou « Prénom Nom »), note (si l'évaluation est notée), puis un niveau
 * par compétence, dans l'ordre affiché. Rien n'est écrit ici : on analyse, puis on planifie ce qui serait écrit.
 */

import { annotationClearsCompetences, noteWrite, parseSaisie } from './saisie';
import type { Level, NoteWrite, Saisie } from './saisie';
import type { Annotation, EleveDevoir, NoteDevoir } from './types';

export type CollageErreur = 'inconnu' | 'ambigu' | 'doublon' | 'note' | 'niveau' | 'colonnes';

export interface CollageLigne {
  /** Numéro de la ligne collée, à partir de 1 (les lignes vides ne comptent pas). */
  numero: number;
  cellules: string[];
  /** Nom tel que collé (vide en mode « par ordre de la liste »). */
  nomCollé: string;
  eleveId: string | null;
  /** Saisie de la case « Note » : `null` si la cellule est vide (on n'y touche pas). */
  note: Saisie | null;
  /** Niveaux à poser (valeur enregistrée = ordre − 1) ; une cellule vide n'y figure pas. */
  niveaux: Array<{ idCompetence: number; value: number }>;
  erreur: CollageErreur | null;
}

export interface CollageOptions {
  eleves: Array<Pick<EleveDevoir, 'id' | 'firstName' | 'lastName' | 'displayName'>>;
  /** Vrai : pas de colonne de noms, la ligne n repose sur l'élève n de la liste affichée. */
  parOrdre: boolean;
  isEvaluated: boolean;
  diviseur: number;
  annotations: Annotation[];
  levels: Level[];
  /** Compétences de l'évaluation, dans l'ordre des colonnes. */
  competenceIds: number[];
}

const fold = (s: string) =>
  s
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .replace(/[-'’]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();

/** Découpe le texte collé en lignes de cellules. Tabulation ; à défaut, point-virgule (CSV français). */
export function splitClipboard(text: string): string[][] {
  const lines = text
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .filter((l) => l.trim() !== '');
  const sep = lines.some((l) => l.includes('\t')) ? '\t' : ';';
  return lines.map((l) => l.split(sep).map((c) => c.trim().replace(/^"(.*)"$/, '$1').trim()));
}

/** Une cellule de niveau : le numéro du niveau (1 à N), sa lettre ou son libellé. `undefined` si vide, `null` si inconnue. */
export function parseLevelCell(raw: string, levels: Level[]): number | undefined | null {
  const v = raw.trim();
  if (v === '') return undefined;
  const key = fold(v);
  const level = levels.find((l) => String(l.ordre) === v || (l.lettre !== '' && fold(l.lettre) === key) || fold(l.libelle) === key);
  return level ? level.value : null;
}

/** Analyse le texte collé. Une ligne en erreur est signalée et ne sera pas appliquée. */
export function parseClipboard(text: string, opts: CollageOptions): CollageLigne[] {
  const byName = new Map<string, string[]>();
  for (const e of opts.eleves) {
    const last = e.lastName ?? '';
    const first = e.firstName ?? '';
    const keys = new Set([fold(`${last} ${first}`), fold(`${first} ${last}`)]);
    if (e.displayName) keys.add(fold(e.displayName));
    for (const k of keys) byName.set(k, [...(byName.get(k) ?? []), e.id]);
  }
  const seen = new Set<string>();
  const offset = (opts.parOrdre ? 0 : 1) + (opts.isEvaluated ? 1 : 0);
  const expected = offset + opts.competenceIds.length;

  return splitClipboard(text).map((cellules, i): CollageLigne => {
    const ligne: CollageLigne = {
      numero: i + 1,
      cellules,
      nomCollé: opts.parOrdre ? '' : (cellules[0] ?? ''),
      eleveId: null,
      note: null,
      niveaux: [],
      erreur: null,
    };
    if (cellules.length > expected) return { ...ligne, erreur: 'colonnes' };

    if (opts.parOrdre) {
      ligne.eleveId = opts.eleves[i]?.id ?? null;
      if (!ligne.eleveId) return { ...ligne, erreur: 'inconnu' };
    } else {
      const ids = byName.get(fold(ligne.nomCollé)) ?? [];
      if (ids.length === 0) return { ...ligne, erreur: 'inconnu' };
      if (ids.length > 1) return { ...ligne, erreur: 'ambigu' };
      ligne.eleveId = ids[0];
    }
    if (seen.has(ligne.eleveId)) return { ...ligne, erreur: 'doublon' };

    let col = opts.parOrdre ? 0 : 1;
    if (opts.isEvaluated) {
      const raw = cellules[col++] ?? '';
      if (raw.trim() !== '') {
        const saisie = parseSaisie(raw, opts.annotations, opts.diviseur, true);
        if (saisie.kind !== 'note' && saisie.kind !== 'annotation') return { ...ligne, erreur: 'note' };
        ligne.note = saisie;
      }
    }
    for (const idCompetence of opts.competenceIds) {
      const value = parseLevelCell(cellules[col++] ?? '', opts.levels);
      if (value === null) return { ...ligne, erreur: 'niveau' };
      if (value !== undefined) ligne.niveaux.push({ idCompetence, value });
    }
    // Seule une ligne valide occupe l'élève : un doublon est signalé sur la 2e occurrence d'une ligne bonne.
    seen.add(ligne.eleveId);
    return ligne;
  });
}

export interface CollagePlan {
  notes: Array<{ eleveId: string; write: NoteWrite }>;
  niveaux: Array<{ id_eleve: string; id_competence: number; evaluation: number }>;
  /** Niveaux non posés : l'élève est retiré de l'évaluation par compétences par une annotation. */
  niveauxIgnores: number;
  lignesAppliquees: number;
}

/** Ce qu'il faut écrire pour les lignes sans erreur (les autres sont laissées de côté). */
export function planCollage(
  lignes: CollageLigne[],
  notesByEleve: Map<string, NoteDevoir>,
  annotations: Annotation[],
  isEvaluated: boolean,
  isExcluded: (eleveId: string) => boolean,
): CollagePlan {
  const plan: CollagePlan = { notes: [], niveaux: [], niveauxIgnores: 0, lignesAppliquees: 0 };
  for (const l of lignes) {
    if (l.erreur || !l.eleveId) continue;
    if (!l.note && l.niveaux.length === 0) continue;
    plan.lignesAppliquees++;
    let excluded = isExcluded(l.eleveId);
    if (l.note) {
      const write = noteWrite(l.note, notesByEleve.get(l.eleveId));
      if (write.kind !== 'nothing') plan.notes.push({ eleveId: l.eleveId, write });
      // Une annotation posée par le collage efface les niveaux (sauf « non noté » sur une évaluation notée).
      excluded = l.note.kind === 'annotation' && annotationClearsCompetences(l.note.annotation, isEvaluated);
    }
    if (excluded) plan.niveauxIgnores += l.niveaux.length;
    else for (const n of l.niveaux) plan.niveaux.push({ id_eleve: l.eleveId, id_competence: n.idCompetence, evaluation: n.value });
  }
  return plan;
}
