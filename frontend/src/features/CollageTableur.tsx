import { Alert, Button, Modal } from '@open-ent/react';
import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { parseClipboard } from '../collage';
import type { CollageErreur, CollageOptions, CollagePlan } from '../collage';
import type { Level } from '../saisie';
import { competenceLabel } from '../saisie';
import type { CompetenceDevoir } from '../types';

/**
 * Saisie rapide : l'enseignant colle des cellules copiées dans un tableur, vérifie l'aperçu, puis confirme.
 * Annuler ou fermer l'aperçu n'écrit rien : seule la confirmation appelle `onApply`.
 */
export function CollageTableur({
  options,
  competences,
  levels,
  plan,
  onClose,
  onApply,
}: {
  options: Omit<CollageOptions, 'parOrdre'>;
  competences: CompetenceDevoir[];
  levels: Level[];
  /** Calcule ce qui serait écrit pour l'aperçu (avec les droits et l'état courant de la grille). */
  plan: (lignes: ReturnType<typeof parseClipboard>) => CollagePlan;
  onClose: () => void;
  onApply: (plan: CollagePlan) => Promise<void>;
}) {
  const { t } = useTranslation(['competences', 'common']);
  const [text, setText] = useState('');
  const [parOrdre, setParOrdre] = useState(false);
  const [busy, setBusy] = useState(false);
  const lignes = useMemo(() => (text.trim() === '' ? [] : parseClipboard(text, { ...options, parOrdre })), [text, parOrdre, options]);
  const aPlan = useMemo(() => plan(lignes), [lignes, plan]);
  const nomEleve = (id: string | null) => {
    const e = options.eleves.find((x) => x.id === id);
    return e ? e.displayName ?? `${e.lastName ?? ''} ${e.firstName ?? ''}`.trim() : '—';
  };
  const erreurs = lignes.filter((l) => l.erreur).length;
  const colonnes = [
    ...(parOrdre ? [] : [t('viescolaire.utils.student')]),
    ...(options.isEvaluated ? [t('evaluations.grade')] : []),
    ...competences.map((c) => competenceLabel(c)),
  ].join(' | ');

  const apply = async () => {
    setBusy(true);
    try {
      await onApply(aPlan);
      onClose();
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal id="collage-tableur" isOpen size="lg" onModalClose={onClose}>
      <Modal.Header onModalClose={onClose}>{t('competences.react.collage.title')}</Modal.Header>
      <Modal.Body>
        <div className="d-flex flex-column gap-12">
          <p className="mb-0">{t('competences.react.collage.help')}</p>
          <p className="mb-0 small text-muted">{t('competences.react.collage.example')}</p>
          <p className="mb-0 small">
            {t('competences.react.collage.columns')} <strong>{colonnes}</strong>
          </p>
          <p className="mb-0 small text-muted">
            {t('competences.react.collage.levels')} {levels.slice().reverse().map((l) => `${l.ordre} = ${l.libelle}`).join(' · ')}
          </p>
          <div className="form-check">
            <input id="collage-par-ordre" type="checkbox" className="form-check-input" checked={parOrdre} onChange={(e) => setParOrdre(e.target.checked)} />
            <label htmlFor="collage-par-ordre" className="form-check-label">
              {t('competences.react.collage.by.order')}
            </label>
            <div className="small text-muted">{t('competences.react.collage.by.order.hint')}</div>
          </div>
          <textarea
            className="form-control"
            rows={6}
            aria-label={t('competences.react.collage.area')}
            placeholder={t('competences.react.collage.placeholder')}
            value={text}
            onChange={(e) => setText(e.target.value)}
          />
          {lignes.length > 0 && (
            <>
              <p className="mb-0" role="status">
                {t('competences.react.collage.summary', { ok: aPlan.lignesAppliquees, errors: erreurs })}
              </p>
              {aPlan.niveauxIgnores > 0 && <Alert type="warning">{t('competences.react.collage.levels.ignored', { count: aPlan.niveauxIgnores })}</Alert>}
              <div className="table-responsive" style={{ maxHeight: 280 }}>
                <table className="table table-sm align-middle mb-0">
                  <thead>
                    <tr>
                      <th scope="col">#</th>
                      <th scope="col">{t('competences.react.collage.pasted')}</th>
                      <th scope="col">{t('competences.react.collage.recognized')}</th>
                      <th scope="col">{t('competences.react.collage.status')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {lignes.map((l) => (
                      <tr key={l.numero} className={l.erreur ? 'table-warning' : undefined}>
                        <td>{l.numero}</td>
                        <td>{l.cellules.join(' | ')}</td>
                        <td>{nomEleve(l.eleveId)}</td>
                        <td>{l.erreur ? t(erreurKey[l.erreur]) : !l.note && l.niveaux.length === 0 ? t('competences.react.collage.nothing') : t('competences.react.collage.ready')}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </div>
      </Modal.Body>
      <Modal.Footer>
        <Button color="tertiary" variant="ghost" onClick={onClose}>
          {t('competences.react.cancel')}
        </Button>
        <Button color="primary" variant="filled" isLoading={busy} disabled={aPlan.lignesAppliquees === 0} onClick={apply}>
          {t('competences.react.collage.apply', { count: aPlan.lignesAppliquees })}
        </Button>
      </Modal.Footer>
    </Modal>
  );
}

const erreurKey: Record<CollageErreur, string> = {
  inconnu: 'competences.react.collage.error.unknown',
  ambigu: 'competences.react.collage.error.ambiguous',
  doublon: 'competences.react.collage.error.duplicate',
  note: 'competences.react.collage.error.note',
  niveau: 'competences.react.collage.error.level',
  colonnes: 'competences.react.collage.error.columns',
};
