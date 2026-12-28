import { useState } from 'react';
import { useTranslation } from 'react-i18next';

import { acquisitionsParDomaine, type CompetenceEvaluation, type Conversion, type DomaineArbre, type Positionnement } from '../suivi';
import { BarChart, RadarChart } from './Charts';

const COLORS: Record<Positionnement, string> = { atteint: '#00ADF9', final: '#fd9236' };

/**
 * Graphique des acquisitions du suivi d'un élève : un axe par domaine du socle, le niveau de l'élève
 * (de 1 à 4) en radar ou en bâtons. L'enseignant choisit le ou les positionnements affichés — niveau
 * atteint, niveau final — et le graphique se redessine aussitôt, sans rechargement. Il s'appuie sur
 * les évaluations déjà chargées par le suivi ; la période est celle choisie en haut de l'écran.
 */
export function AcquisitionsGraph({
  domaines,
  evaluations,
  table,
  options,
}: {
  domaines: DomaineArbre[];
  evaluations: CompetenceEvaluation[];
  table: Conversion[];
  options: { average: boolean; isYear: boolean };
}) {
  const { t } = useTranslation(['competences', 'common']);
  const [type, setType] = useState<'radar' | 'baton'>('radar');
  const [shown, setShown] = useState<Positionnement[]>(['final']);
  // Au moins un positionnement reste coché : sans lui, le graphique serait vide.
  const toggle = (p: Positionnement) => setShown((cur) => (cur.includes(p) ? (cur.length > 1 ? cur.filter((x) => x !== p) : cur) : [...cur, p]));

  const rows = acquisitionsParDomaine(domaines, evaluations, table, options, shown).filter((r) => shown.some((p) => r.values[p] !== null));
  const Chart = type === 'radar' ? RadarChart : BarChart;
  const title = t('competences.react.suivi.acquisitions.title');

  return (
    <details className="card p-16" data-acquisitions-graph>
      <summary className="h6 mb-0">{title}</summary>
      <div className="d-flex flex-column gap-12 mt-12">
        <p className="small text-muted mb-0">{t('competences.react.suivi.acquisitions.hint')}</p>
        <div className="d-flex flex-wrap gap-16 align-items-center">
          <div className="btn-group" role="group" aria-label={t('competences.react.graph.type')}>
            {(['radar', 'baton'] as const).map((v) => (
              <button key={v} type="button" className={`btn btn-sm ${type === v ? 'btn-primary' : 'btn-outline-primary'}`} aria-pressed={type === v} onClick={() => setType(v)}>
                {t(`evaluation.bilan.periodique.graphiques.${v}`)}
              </button>
            ))}
          </div>
          <fieldset className="d-flex flex-wrap gap-12 mb-0">
            <legend className="visually-hidden">{t('competences.react.suivi.acquisitions.positionnement')}</legend>
            {(['atteint', 'final'] as const).map((p) => (
              <div key={p} className="form-check">
                <input id={`acquisitions-${p}`} type="checkbox" className="form-check-input" checked={shown.includes(p)} onChange={() => toggle(p)} />
                <label htmlFor={`acquisitions-${p}`} className="form-check-label">
                  {t(`competences.react.suivi.acquisitions.${p}`)}
                </label>
              </div>
            ))}
          </fieldset>
        </div>
        {rows.length === 0 ? (
          <p className="mb-0 text-muted">{t('competences.react.graph.empty')}</p>
        ) : (
          <Chart
            title={title}
            categories={rows.map((r) => r.label)}
            series={shown.map((p) => ({ label: t(`competences.react.suivi.acquisitions.${p}`), color: COLORS[p], values: rows.map((r) => r.values[p]) }))}
            max={4}
            step={1}
          />
        )}
      </div>
    </details>
  );
}

export default AcquisitionsGraph;
