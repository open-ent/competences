/**
 * Contrôle continu du diplôme national du brevet (règle 40 % contrôle continu / 60 % épreuves) : moyenne des
 * moyennes annuelles de toutes les disciplines obligatoires, au même coefficient ; les points au-dessus de 10
 * d'un enseignement facultatif (latin, grec…) s'ajoutent au total, sans que la note dépasse 20.
 * Exemple : français 12, mathématiques 14 et latin 16 donnent (12 + 14 + 6) / 2 = 16.
 *
 * La moyenne annuelle d'une discipline est la moyenne de ses moyennes de trimestre ou de semestre ; les périodes
 * spécifiques (brevet blanc…) n'en font pas partie.
 */
import type { PeriodeClasse } from './types';

/** Ce qui est lu du tableau des moyennes d'une période (`POST /competences/releve/exportTotale`). */
export interface MoyennesPeriode {
  eleves: Array<{ id?: string; displayName: string; moyenneFinale?: Record<string, unknown> }>;
  matieresFacultatives?: string[];
}

export interface LigneBrevet {
  id: string;
  name: string;
  /** Moyenne annuelle par discipline, dans l'ordre des colonnes ; `null` sans aucune moyenne. */
  moyennes: Array<number | null>;
  /** Note de contrôle continu sur 20 ; `null` sans aucune discipline obligatoire notée. */
  note: number | null;
  /** Disciplines obligatoires notées dans la classe mais pas pour cet élève. */
  manquantes: string[];
}

export interface TableauBrevet {
  matieres: Array<{ id: string; name: string; facultatif: boolean }>;
  lignes: LigneBrevet[];
}

/** Trimestres et semestres de la classe (ni l'année, ni les périodes spécifiques). */
export const periodesReglementaires = (periodes: PeriodeClasse[]) =>
  periodes.filter((p) => p.id !== null && !p.libelle && (p.type === 2 || p.type === 3)).sort((a, b) => a.ordre - b.ordre);

/** « 12,5 », 12.5 → 12.5 ; « NN », vide ou absent → `null`. */
export function lireMoyenne(v: unknown): number | null {
  if (typeof v === 'number') return Number.isFinite(v) ? v : null;
  if (typeof v !== 'string' || v.trim() === '') return null;
  const n = Number(v.replace(',', '.'));
  return Number.isFinite(n) ? n : null;
}

const moyenne = (valeurs: number[]) => (valeurs.length ? valeurs.reduce((s, v) => s + v, 0) / valeurs.length : null);

export function tableauBrevet(periodes: MoyennesPeriode[], matieres: Array<{ id: string; name: string }>): TableauBrevet {
  const facultatives = new Set(periodes.flatMap((p) => p.matieresFacultatives ?? []));
  const eleves = new Map<string, { name: string; parMatiere: Map<string, number[]> }>();
  for (const periode of periodes) {
    for (const e of periode.eleves) {
      const id = e.id ?? e.displayName;
      const eleve = eleves.get(id) ?? { name: e.displayName, parMatiere: new Map<string, number[]>() };
      eleves.set(id, eleve);
      for (const m of matieres) {
        const v = lireMoyenne(e.moyenneFinale?.[m.id]);
        if (v !== null) eleve.parMatiere.set(m.id, [...(eleve.parMatiere.get(m.id) ?? []), v]);
      }
    }
  }
  // Une discipline sans aucune moyenne dans la classe n'a pas de colonne.
  const notees = matieres
    .filter((m) => [...eleves.values()].some((e) => e.parMatiere.has(m.id)))
    .map((m) => ({ id: m.id, name: m.name, facultatif: facultatives.has(m.id) }));

  const lignes = [...eleves.entries()]
    .map(([id, e]) => {
      const moyennes = notees.map((m) => moyenne(e.parMatiere.get(m.id) ?? []));
      let total = 0;
      let obligatoires = 0;
      const manquantes: string[] = [];
      notees.forEach((m, i) => {
        const v = moyennes[i];
        if (m.facultatif) total += v === null ? 0 : Math.max(0, v - 10);
        else if (v === null) manquantes.push(m.name);
        else {
          total += v;
          obligatoires += 1;
        }
      });
      return { id, name: e.name, moyennes, note: obligatoires ? Math.min(20, total / obligatoires) : null, manquantes };
    })
    .sort((a, b) => a.name.localeCompare(b.name));

  return { matieres: notees, lignes };
}
