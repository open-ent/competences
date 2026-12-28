/**
 * Arrondi d'affichage des moyennes, réglé par établissement (miroir de `AverageRounding` côté serveur).
 * La moyenne calculée n'est jamais modifiée : seul l'affichage (relevé de notes de l'élève en PDF) change.
 */
export const AVERAGE_ROUNDINGS = ['TENTH', 'HALF', 'UNIT'] as const;
export type AverageRoundingMode = (typeof AVERAGE_ROUNDINGS)[number];

/** Mode lu côté serveur ; toute valeur inconnue vaut le dixième, comme le serveur. */
export function toAverageRounding(value: string | null | undefined): AverageRoundingMode {
  const v = (value ?? '').trim().toUpperCase();
  return (AVERAGE_ROUNDINGS as readonly string[]).includes(v) ? (v as AverageRoundingMode) : 'TENTH';
}

/** Arrondit une moyenne selon le mode (exemple : 12,37 donne 12,4, 12,5 ou 12). */
export function roundAverage(value: number, mode: AverageRoundingMode): number {
  if (mode === 'HALF') return Math.round(value * 2) / 2;
  if (mode === 'UNIT') return Math.round(value);
  return Math.round(value * 10) / 10;
}

/** Clé i18n du libellé d'un mode. */
export const averageRoundingLabelKey = (mode: AverageRoundingMode) => `competences.react.average.rounding.${mode.toLowerCase()}`;
