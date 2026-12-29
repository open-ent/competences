/** Bulletin d'une année précédente, tel que le renvoie `GET /competences/family/archive-bulletins`. */
export interface ArchivedBulletin {
  id: string;
  /** Première année civile de l'année scolaire : « 2025 » pour 2025-2026. */
  id_annee: string;
  id_etablissement: string;
  id_periode: number | null;
  /** Famille de période (2 semestre, 3 trimestre) ; absente si la période n'existe plus. */
  type: number | null;
  ordre: number | null;
  /** Classe de l'époque, vide si inconnue. */
  class_name: string;
}

/** « 2025 » -> « 2025 - 2026 » ; une valeur inattendue est affichée telle quelle. */
export function schoolYearLabel(year: string): string {
  return /^\d{4}$/.test(year) ? `${year} - ${Number(year) + 1}` : year;
}

/** Bulletins regroupés par année, de la plus récente à la plus ancienne ; l'ordre du serveur est gardé dans l'année. */
export function byYear(bulletins: ArchivedBulletin[]): Array<{ year: string; bulletins: ArchivedBulletin[] }> {
  const years = new Map<string, ArchivedBulletin[]>();
  for (const b of bulletins) years.set(b.id_annee, [...(years.get(b.id_annee) ?? []), b]);
  return [...years.entries()].sort((a, b) => b[0].localeCompare(a[0])).map(([year, list]) => ({ year, bulletins: list }));
}

/**
 * Libellé d'un bulletin. La classe n'est ajoutée que si l'année en compte plusieurs (changement de classe) :
 * « Trimestre 1 », ou « Trimestre 1 (4EME2) ».
 */
export function bulletinLabel(b: ArchivedBulletin, sameYear: ArchivedBulletin[], periodeLabel: (p: { type: number; ordre: number }) => string, unknown: string): string {
  const label = b.type !== null && b.ordre !== null ? periodeLabel({ type: b.type, ordre: b.ordre }) : unknown;
  const severalClasses = new Set(sameYear.map((x) => `${x.id_etablissement}|${x.class_name}`)).size > 1;
  return severalClasses && b.class_name ? `${label} (${b.class_name})` : label;
}
