/**
 * Niveau de maîtrise par défaut, par compétence d'une évaluation. Il est mémorisé dans le navigateur de
 * l'enseignant (une préférence personnelle : rien n'est partagé ni écrit en base tant qu'on ne l'applique pas)
 * et sert à remplir les cases encore vides à l'ouverture de la saisie.
 */

import type { CompetenceNote } from './types';

/** compétence → valeur enregistrée du niveau (ordre − 1). */
export type NiveauxParDefaut = Record<number, number>;

const cle = (userId: string, devoirId: number) => `competences.niveauxParDefaut.${userId}.${devoirId}`;

export function chargerNiveauxParDefaut(userId: string, devoirId: number): NiveauxParDefaut {
  try {
    const parsed = JSON.parse(window.localStorage.getItem(cle(userId, devoirId)) ?? '{}');
    const out: NiveauxParDefaut = {};
    for (const [k, v] of Object.entries(parsed ?? {})) if (Number.isInteger(Number(k)) && Number.isInteger(v)) out[Number(k)] = v as number;
    return out;
  } catch {
    return {};
  }
}

export function enregistrerNiveauxParDefaut(userId: string, devoirId: number, niveaux: NiveauxParDefaut): void {
  try {
    if (Object.keys(niveaux).length === 0) window.localStorage.removeItem(cle(userId, devoirId));
    else window.localStorage.setItem(cle(userId, devoirId), JSON.stringify(niveaux));
  } catch {
    // Stockage indisponible (navigation privée) : la préférence n'est simplement pas gardée.
  }
}

/** Retire ou pose le niveau par défaut d'une compétence (`value` null = aucun). */
export function avecNiveau(niveaux: NiveauxParDefaut, competenceId: number, value: number | null): NiveauxParDefaut {
  const next = { ...niveaux };
  if (value === null) delete next[competenceId];
  else next[competenceId] = value;
  return next;
}

/** Les cases vides (aucun niveau enregistré, ou « non évalué ») qui recevraient le niveau par défaut. */
export function casesAPrefiller(
  niveaux: NiveauxParDefaut,
  eleveIds: string[],
  grid: Map<string, CompetenceNote>,
  isExcluded: (eleveId: string) => boolean,
): Array<{ id_eleve: string; id_competence: number; evaluation: number }> {
  const out: Array<{ id_eleve: string; id_competence: number; evaluation: number }> = [];
  for (const id_eleve of eleveIds) {
    if (isExcluded(id_eleve)) continue;
    for (const [k, evaluation] of Object.entries(niveaux)) {
      const id_competence = Number(k);
      const existing = grid.get(`${id_eleve}|${id_competence}`);
      if (existing && existing.evaluation !== -1) continue;
      out.push({ id_eleve, id_competence, evaluation });
    }
  }
  return out;
}
