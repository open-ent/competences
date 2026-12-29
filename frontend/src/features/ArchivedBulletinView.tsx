import { Alert, LoadingScreen } from '@open-ent/react';
import { useQuery } from '@tanstack/react-query';
import { ReactNode, useEffect, useId, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { ArchivedBulletin, bulletinLabel } from '../archivedBulletins';
import { FamilyChild } from '../family';
import { usePeriodeLabel } from './Filters';

/** Bulletins d'une année précédente : choix de la période, lecture à l'écran et téléchargement. */
export function ArchivedBulletinView({ child, bulletins, title, yearSelect }: { child: FamilyChild; bulletins: ArchivedBulletin[]; title: string; yearSelect: ReactNode }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const periodeLabel = usePeriodeLabel();
  const selectId = useId();
  const [chosen, setChosen] = useState<string | null>(null);
  const selected = bulletins.find((b) => b.id === chosen) ?? bulletins[0];
  const labelOf = (b: ArchivedBulletin) => bulletinLabel(b, bulletins, (p) => periodeLabel({ id: b.id_periode ?? 0, ...p }), t('evaluations.bulletin'));

  const query = useQuery({
    queryKey: ['competences', 'famille', child.id, 'bulletin-archive', selected.id],
    queryFn: () => api.getArchivedBulletin(child.id, selected.id),
  });
  const url = useMemo(() => (query.data ? URL.createObjectURL(query.data) : null), [query.data]);
  useEffect(() => () => void (url && URL.revokeObjectURL(url)), [url]);

  return (
    <div className="d-flex flex-column gap-16" data-archived-bulletin>
      <h1 className="h3 mb-0">{title}</h1>
      <div className="d-flex flex-wrap gap-12 align-items-end">
        {yearSelect}
        <div>
          <label htmlFor={selectId} className="form-label">
            {t('viescolaire.utils.periode')}
          </label>
          <select id={selectId} className="form-select" value={selected.id} onChange={(e) => setChosen(e.target.value)}>
            {bulletins.map((b) => (
              <option key={b.id} value={b.id}>
                {labelOf(b)}
              </option>
            ))}
          </select>
        </div>
        {url && (
          <a className="btn btn-outline-primary" href={url} download={`bulletin-${child.lastName}-${child.firstName}-${selected.id_annee}.pdf`}>
            {t('evaluations.bulletin.open.pdf')}
          </a>
        )}
      </div>
      {query.isLoading ? (
        <LoadingScreen position={false} />
      ) : url ? (
        // Adresse de la route, et non `blob:` : la politique de sécurité de l'ENT (frame-src) bloque un cadre `blob:`.
        <iframe title={`${t('evaluations.bulletin')} ${labelOf(selected)}`} src={api.archivedBulletinUrl(child.id, selected.id)} className="w-100 border rounded" style={{ height: '80vh' }} />
      ) : (
        <Alert type="warning">{t('competences.react.archived.bulletins.unavailable')}</Alert>
      )}
    </div>
  );
}
