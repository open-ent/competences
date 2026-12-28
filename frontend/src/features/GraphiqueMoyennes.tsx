import { Alert, LoadingScreen, Modal } from '@open-ent/react';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { graphRows, moyennesSeries } from '../graphiques';
import { useStructure } from '../structure';
import type { Classe } from '../types';
import { BarChart, RadarChart } from './Charts';

const COLORS = { eleve: '#00ADF9', classe: '#787c87' };

/**
 * Graphique des résultats d'un élève (ouvert depuis le relevé de notes) : une moyenne sur 20 par
 * matière, celle de l'élève superposée à celle de la classe, en radar ou en bâtons. Mêmes données
 * et mêmes composants de dessin que l'onglet « Graphiques » du conseil de classe. Chaque graphique
 * est doublé de son tableau de valeurs.
 */
export function GraphiqueMoyennes({
  classe,
  eleveId,
  eleveNom,
  periodeId,
  onClose,
}: {
  classe: Pick<Classe, 'id' | 'type_groupe'>;
  eleveId: string;
  eleveNom: string;
  periodeId: number;
  onClose: () => void;
}) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const { structureId } = useStructure();
  const [type, setType] = useState<'radar' | 'baton'>('radar');
  const query = useQuery({
    queryKey: ['competences', structureId, 'graph', 'matiere', classe.id, eleveId, periodeId],
    queryFn: () => api.getGraphData('matiere', structureId, classe, eleveId, periodeId),
  });
  const { categories, eleve, classe: moyClasse } = moyennesSeries(graphRows(query.data ?? []));
  const Chart = type === 'radar' ? RadarChart : BarChart;
  const title = `${t('competences.react.releve.graph.title')} — ${eleveNom}`;

  return (
    <Modal id="releve-graphique-moyennes" isOpen onModalClose={onClose} size="lg">
      <Modal.Header onModalClose={onClose}>{title}</Modal.Header>
      <Modal.Body>
        <p className="small text-muted">{t('competences.react.releve.graph.hint')}</p>
        {query.isLoading ? (
          <LoadingScreen position={false} />
        ) : query.isError ? (
          <Alert type="danger">{t('competences.react.loading.error')}</Alert>
        ) : categories.length === 0 ? (
          <Alert type="info">{t('competences.react.releve.graph.empty')}</Alert>
        ) : (
          <div className="d-flex flex-column gap-12">
            <div className="btn-group align-self-start" role="group" aria-label={t('competences.react.graph.type')}>
              {(['radar', 'baton'] as const).map((v) => (
                <button key={v} type="button" className={`btn btn-sm ${type === v ? 'btn-primary' : 'btn-outline-primary'}`} aria-pressed={type === v} onClick={() => setType(v)}>
                  {t(`evaluation.bilan.periodique.graphiques.${v}`)}
                </button>
              ))}
            </div>
            <Chart
              title={title}
              categories={categories}
              series={[
                { label: t('average.student'), color: COLORS.eleve, values: eleve },
                { label: t('average.class'), color: COLORS.classe, values: moyClasse },
              ]}
              max={20}
              step={5}
            />
          </div>
        )}
      </Modal.Body>
    </Modal>
  );
}

export default GraphiqueMoyennes;
