// Interpolation partagée par l'application (i18n.ts) et par les tests : les variables des
// libellés s'écrivent [[nom]], jamais {{nom}} (ex. « [[count]] élèves distincts »).
export const INTERPOLATION = { escapeValue: false, prefix: '[[', suffix: ']]' } as const;
