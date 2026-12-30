/*
 * Lien « Vœux d'orientation » de l'ancien écran des élèves et des parents (view-src/eval_parents.html).
 * JavaScript natif, hors de l'application AngularJS, comme ui-switch.js.
 *
 * Le lien reste masqué tant qu'aucune campagne de vœux ne concerne la famille. Exemple : un parent
 * de deux enfants, l'un en 4ème avec une campagne, l'autre en 6ème sans campagne, voit le lien ;
 * un parent dont aucun enfant n'est concerné ne voit rien de nouveau.
 */
(function () {
  var link = document.getElementById('competences-voeux-link');
  if (!link) return;

  function get(url) {
    return fetch(url, { credentials: 'include' })
      .then(function (res) { return res.ok ? res.json() : null; })
      .catch(function () { return null; });
  }

  get('/auth/oauth2/userinfo')
    .then(function (user) {
      if (!user) return [];
      if (user.type === 'ELEVE') return [user.userId];
      return get('/competences/enfants').then(function (enfants) {
        return (enfants || []).map(function (enfant) { return enfant.id; });
      });
    })
    .then(function (ids) {
      return Promise.all(ids.map(function (id) {
        return get('/competences/voeux/famille?idEleve=' + encodeURIComponent(id));
      }));
    })
    .then(function (lists) {
      link.hidden = !lists.some(function (list) { return list && list.length > 0; });
    });
})();
