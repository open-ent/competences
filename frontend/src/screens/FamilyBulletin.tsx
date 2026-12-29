import { Alert, LoadingScreen, useEdificeClient } from '@open-ent/react';
import { useQuery } from '@tanstack/react-query';
import { ReactNode, useEffect, useId, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { byYear, schoolYearLabel } from '../archivedBulletins';
import { currentPeriode, FamilyChild } from '../family';
import { todayLocal, useChildData, useFamilyOptional } from '../familyContext';
import { ArchivedBulletinView } from '../features/ArchivedBulletinView';
import { WithChild } from '../features/FamilyParts';
import { usePeriodeLabel } from '../features/Filters';

/**
 * Bulletin de l'enfant (`eval_parent_dispbulletin.html`) : le PDF que la direction a généré pour
 * la période, quand la publication des bulletins de cette période est ouverte. Si l'établissement l'a
 * autorisé, un choix d'année donne accès aux bulletins des années précédentes.
 */
export function FamilyBulletin() {
  return <WithChild render={(child, data) => <BulletinYears key={child.id} child={child} data={data} />} />;
}

/** Choix de l'année, affiché seulement si l'enfant a des bulletins consultables d'une année précédente. */
function BulletinYears({ child, data }: { child: FamilyChild; data: ReturnType<typeof useChildData> }) {
  const { t } = useTranslation(['competences']);
  const isParent = useFamilyOptional()?.isParent ?? false;
  const selectId = useId();
  const [year, setYear] = useState('');
  const query = useQuery({ queryKey: ['competences', 'famille', child.id, 'bulletins-archives'], queryFn: () => api.getArchivedBulletins(child.id) });
  const years = useMemo(() => byYear(query.data ?? []), [query.data]);
  const past = years.find((y) => y.year === year);

  const yearSelect = query.isError ? (
    <Alert type="warning">{t('competences.react.archived.bulletins.list.error')}</Alert>
  ) : years.length > 0 ? (
    <div data-bulletin-year>
      <label htmlFor={selectId} className="form-label">
        {t('competences.react.archived.bulletins.year')}
      </label>
      <select id={selectId} className="form-select" value={past ? year : ''} onChange={(e) => setYear(e.target.value)}>
        <option value="">{t('competences.react.archived.bulletins.current')}</option>
        {years.map((y) => (
          <option key={y.year} value={y.year}>
            {schoolYearLabel(y.year)}
          </option>
        ))}
      </select>
    </div>
  ) : null;

  if (!past) return <BulletinView child={child} data={data} yearSelect={yearSelect} />;
  const title = `${t('evaluations.bulletin')}${isParent ? ` — ${child.firstName}` : ''}`;
  return <ArchivedBulletinView key={year} child={child} bulletins={past.bulletins} title={title} yearSelect={yearSelect} />;
}

/** `teacher` : l'enseignant voit le bulletin généré même avant sa publication aux familles. */
export function BulletinView({ child, data, teacher, yearSelect }: { child: FamilyChild; data: ReturnType<typeof useChildData>; teacher?: boolean; yearSelect?: ReactNode }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const { user } = useEdificeClient();
  const isParent = useFamilyOptional()?.isParent ?? false;
  const periodeLabel = usePeriodeLabel();
  const periodeId = useId();
  const [periode, setPeriode] = useState<number | null>(() => currentPeriode(data.periodes, todayLocal()) ?? data.periodes[0]?.id_type ?? null);
  const selected = data.periodes.find((p) => p.id_type === periode);

  const bulletinQuery = useQuery({
    queryKey: ['competences', 'famille', child.id, 'bulletin', periode],
    queryFn: () =>
      api.seeBulletin({
        idEleve: child.id,
        idPeriode: periode!,
        idStructure: child.idStructure,
        idClasse: child.idClasse,
        idParent: isParent ? ((user as { externalId?: string } | undefined)?.externalId ?? null) : null,
      }),
    enabled: !!selected && (teacher || !!selected.publication_bulletin),
  });
  const url = useMemo(() => (bulletinQuery.data ? URL.createObjectURL(bulletinQuery.data) : null), [bulletinQuery.data]);
  useEffect(() => () => void (url && URL.revokeObjectURL(url)), [url]);

  return (
    <div className="d-flex flex-column gap-16">
      <h1 className="h3 mb-0">
        {t('evaluations.bulletin')}
        {isParent && ` — ${child.firstName}`}
      </h1>
      <div className="d-flex flex-wrap gap-12 align-items-end">
        {yearSelect}
        <div>
          <label htmlFor={periodeId} className="form-label">
            {t('viescolaire.utils.periode')}
          </label>
          <select id={periodeId} className="form-select" value={periode ?? ''} onChange={(e) => setPeriode(Number(e.target.value))}>
            {data.periodes.map((p) => (
              <option key={p.id_type} value={p.id_type}>
                {periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle })}
              </option>
            ))}
          </select>
        </div>
        {url && (
          <a className="btn btn-outline-primary" href={url} download={`bulletin-${child.lastName}-${child.firstName}.pdf`}>
            {t('evaluations.bulletin.open.pdf')}
          </a>
        )}
      </div>
      {bulletinQuery.isLoading && bulletinQuery.fetchStatus !== 'idle' ? (
        <LoadingScreen position={false} />
      ) : url ? (
        <iframe title={t('evaluations.bulletin')} src={url} className="w-100 border rounded" style={{ height: '80vh' }} />
      ) : (
        <Alert type="info">{t('evaluations.no.summary.bulletin')}</Alert>
      )}
    </div>
  );
}

export default FamilyBulletin;
