/** Vœux d'orientation : orientations proposées et campagnes de saisie. */
export interface WishOption {
  id: number;
  libelle: string;
  actif: boolean;
}

export interface CampaignInput {
  libelle: string;
  id_classes: string[];
  date_ouverture: string;
  date_fermeture: string;
  nb_voeux: number;
}

export interface WishCampaign extends CampaignInput {
  id: number;
  id_annee: string;
}

export const emptyCampaign: CampaignInput = { libelle: '', id_classes: [], date_ouverture: '', date_fermeture: '', nb_voeux: 3 };

/** Mêmes règles que le serveur. Exemple : ouverture et fermeture le même jour -> valide ; 11 vœux -> refusé. */
export function isValidCampaign(c: CampaignInput): boolean {
  const libelle = c.libelle.trim();
  return libelle.length > 0 && libelle.length <= 120 && c.id_classes.length > 0
    && !!c.date_ouverture && !!c.date_fermeture && c.date_fermeture >= c.date_ouverture
    && Number.isInteger(c.nb_voeux) && c.nb_voeux >= 1 && c.nb_voeux <= 10;
}

/** « 2026 » -> « 2026-2027 ». */
export const schoolYearLabel = (start: string) => `${start}-${Number(start) + 1}`;

export type Reply = 'FAVORABLE' | 'RESERVE' | 'DEFAVORABLE';
export const REPLIES: Reply[] = ['FAVORABLE', 'RESERVE', 'DEFAVORABLE'];

export interface Wish {
  id_option: number;
  libelle: string;
  rang: number;
  commentaire: string | null;
  /** Absents côté famille tant que la réponse n'est pas publiée. */
  reponse?: Reply | null;
  reponse_commentaire?: string | null;
  publie: boolean;
}

export interface LastChange {
  nom_auteur: string;
  modifie: string;
}

export interface FamilyCampaign extends Omit<WishCampaign, 'id_classes'> {
  ouverte: boolean;
  orientations: WishOption[];
  voeux: Wish[];
  derniere_saisie: LastChange | null;
}

export interface StudentWishes {
  id: string;
  name: string;
  voeux: Wish[];
  derniere_saisie: LastChange | null;
}

export interface WishInput {
  id_option: number;
  commentaire: string;
}

export const moveWish = <T>(list: T[], index: number, delta: -1 | 1): T[] => {
  const to = index + delta;
  if (to < 0 || to >= list.length) return list;
  const copy = [...list];
  [copy[index], copy[to]] = [copy[to], copy[index]];
  return copy;
};

/** « 2027-03-15 » -> « 15/03/2027 ». */
export const frenchDate = (iso: string) => iso.split('-').reverse().join('/');
