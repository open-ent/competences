// Corrigé d'un devoir : règles pures (taille, libellés, adresses), sans appel réseau.

/** Taille maximum d'un corrigé : 10 Mo (même valeur que le serveur). */
export const CORRIGE_MAX_SIZE = 10 * 1024 * 1024;

/** Corrigé vu par l'enseignant du devoir. */
export interface CorrigeEnseignant {
  exists: boolean;
  name?: string;
  content_type?: string;
  size?: number;
  published?: boolean;
  publication_date?: string | null;
}

/** Corrigé vu par l'élève ou son responsable (toujours publié). */
export interface CorrigeFamille {
  exists: boolean;
  name: string;
  content_type?: string;
  size: number;
  publication_date?: string | null;
}

/** Taille lisible. Exemples : 512 -> « 512 o » ; 2048 -> « 2 Ko » ; 3 145 728 -> « 3 Mo ». */
export function formatSize(size: number): string {
  if (size < 1024) return `${size} o`;
  if (size < 1024 * 1024) return `${Math.round(size / 1024)} Ko`;
  return `${Math.round((size / (1024 * 1024)) * 10) / 10} Mo`.replace('.', ',');
}

/** Vrai si le fichier choisi dépasse la taille maximum (refus avant l'envoi). */
export const isTooLarge = (file: { size: number }): boolean => file.size > CORRIGE_MAX_SIZE;

/** État affiché à l'enseignant : « none » (rien déposé), « draft » (déposé, caché), « published » (visible de la classe). */
export function corrigeState(corrige: CorrigeEnseignant | null | undefined): 'none' | 'draft' | 'published' {
  if (!corrige?.exists) return 'none';
  return corrige.published ? 'published' : 'draft';
}

/** Adresse du fichier pour l'enseignant du devoir. */
export const corrigeFileUrl = (idDevoir: number): string => `/competences/devoir/${idDevoir}/corrige/fichier`;

/** Adresse du fichier pour un élève (ou son responsable), contrôlée côté serveur sur la classe et la publication. */
export const corrigeFamilyFileUrl = (idDevoir: number, idEleve: string): string =>
  `/competences/devoir/${idDevoir}/corrige/eleve/${encodeURIComponent(idEleve)}/fichier`;
