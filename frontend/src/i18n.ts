import i18n from 'i18next';
import Backend from 'i18next-http-backend';
import { initReactI18next } from 'react-i18next';
import { INTERPOLATION } from './i18nConfig';

// Clés i18n ENT PLATES avec des points → keySeparator/nsSeparator désactivés.
// `viescolaire` porte les libellés de période (`viescolaire.periode.N`), que l'AngularJS
// trouvait dans le dictionnaire commun de la page.
i18n
  .use(Backend)
  .use(initReactI18next)
  .init({
    backend: {
      loadPath: (_lngs: string[], namespaces: string[]) =>
        namespaces.map((ns: string) => (ns === 'common' ? `/i18n` : `/${ns}/i18n`)),
      parse: (data: string) => JSON.parse(data),
    },
    defaultNS: 'common',
    ns: ['common', 'competences', 'viescolaire'],
    fallbackLng: 'fr',
    lng: 'fr',
    keySeparator: false,
    nsSeparator: false,
    interpolation: { ...INTERPOLATION },
    debug: false,
  });

export default i18n;
