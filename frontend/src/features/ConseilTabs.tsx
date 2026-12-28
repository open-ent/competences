import { Alert, Button, LoadingScreen, Modal } from '@open-ent/react';
import { useQueries, useQuery, useQueryClient } from '@tanstack/react-query';
import { FormEvent, useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { Avis, avisOfType, avisSynthesePeriode, digitalDomaines, evenementsHistorique, EvenementLigne } from '../conseil';
import { comparisonSeries, graphRows } from '../graphiques';
import { appreciationsByElement, elementTitle, MAX_PROJET_APPRECIATION } from '../projets';
import { levelsForCycle } from '../saisie';
import { useStructure } from '../structure';
import type { Classe, PeriodeClasse } from '../types';
import { BarChart, RadarChart, RepartitionBars, Series } from './Charts';
import { usePeriodeLabel } from './Filters';
import { AppreciationInput, CompteurRestants } from './SaisieInputs';

/** Synthèse, appréciation du CPE : 600 caractères (`LengthLimit.MAX_600`). */
const MAX_600 = 600;
const CUSTOM = '__custom__';

type Ctx = { classe: Classe; periode: PeriodeClasse; eleveId: string; periodes: PeriodeClasse[] };

const avisKey = (structureId: string, eleveId: string) => ['competences', structureId, 'avis-syntheses', eleveId];

/**
 * Avis du conseil et avis d'orientation (`left-side-bilanperiodique.html`) : un avis de la liste
 * de l'établissement, ou un nouvel avis personnalisé, créé puis posé.
 */
export function AvisPanel({ periode, eleveId, editable }: Ctx & { editable: boolean }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const conseilId = useId();
  const orientationId = useId();
  const [error, setError] = useState(false);
  const [custom, setCustom] = useState<'conseil' | 'orientation' | null>(null);
  const query = useQuery({ queryKey: avisKey(structureId, eleveId), queryFn: () => api.getAvisSyntheses(structureId, eleveId) });
  if (query.isLoading) return <LoadingScreen position={false} />;
  if (query.isError || !query.data) return <Alert type="danger">{t('evaluations.avis.synthses.bilan.periodique.get.error')}</Alert>;
  const current = avisSynthesePeriode(query.data, periode.id_type);
  const k = { structureId, eleveId, periode: periode.id_type };

  const save = async (kind: 'conseil' | 'orientation', value: string) => {
    if (value === CUSTOM) {
      setCustom(kind);
      return;
    }
    try {
      setError(false);
      await api.saveAvis(kind, k, value === '' ? null : Number(value));
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: avisKey(structureId, eleveId) });
    }
  };
  const select = (kind: 'conseil' | 'orientation', id: string, label: string, options: Avis[], value: number | null) => (
    <div className="col-12 col-md-6">
      <label htmlFor={id} className="form-label">
        {t(label)}
      </label>
      <select id={id} className="form-select" value={value ?? ''} disabled={!editable} onChange={(e) => save(kind, e.target.value)}>
        <option value="">—</option>
        {options.map((a) => (
          <option key={a.id} value={a.id}>
            {a.libelle}
          </option>
        ))}
        <option value={CUSTOM}>{t('competences.react.conseil.avis.custom')}</option>
      </select>
    </div>
  );

  return (
    <section className="card p-16 d-flex flex-column gap-8">
      <h3 className="h6 mb-0">{t('viescolaire.utils.avis')}</h3>
      {error && <Alert type="danger">{t('evaluations.avis.conseil.bilan.periodique.save.error')}</Alert>}
      <div className="row g-12">
        {select('conseil', conseilId, 'evaluations.evaluation.avis.conseil', avisOfType(query.data.libelleAvis, 1), current.avisConseil)}
        {select('orientation', orientationId, 'evaluations.evaluation.avis.orientation', avisOfType(query.data.libelleAvis, 2), current.avisOrientation)}
      </div>
      {custom && (
        <CustomAvisModal
          onClose={() => setCustom(null)}
          onSave={async (libelle) => {
            try {
              setError(false);
              const id = await api.createAvis(structureId, custom === 'conseil' ? 1 : 2, libelle);
              await api.saveAvis(custom, k, id);
            } catch {
              setError(true);
            } finally {
              setCustom(null);
              await queryClient.invalidateQueries({ queryKey: avisKey(structureId, eleveId) });
            }
          }}
        />
      )}
    </section>
  );
}

function CustomAvisModal({ onClose, onSave }: { onClose: () => void; onSave: (libelle: string) => Promise<void> }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const [libelle, setLibelle] = useState('');
  const [busy, setBusy] = useState(false);
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!libelle.trim()) return;
    setBusy(true);
    await onSave(libelle.trim());
  };
  return (
    <Modal id="conseil-avis-custom" isOpen size="sm" onModalClose={onClose}>
      <Modal.Header onModalClose={onClose}>{t('viescolaire.utils.avis')}</Modal.Header>
      <form onSubmit={submit}>
        <Modal.Body>
          <input
            type="text"
            className="form-control"
            maxLength={150}
            aria-describedby="conseil-avis-compteur"
            aria-label={t('evaluations.evaluation.avis.personalize')}
            placeholder={t('evaluations.evaluation.avis.personalize')}
            value={libelle}
            onChange={(e) => setLibelle(e.target.value)}
            autoFocus
          />
          <CompteurRestants id="conseil-avis-compteur" valeur={libelle} max={150} />
        </Modal.Body>
        <Modal.Footer>
          <Button type="button" color="tertiary" variant="ghost" onClick={onClose}>
            {t('competences.react.cancel')}
          </Button>
          <Button type="submit" color="primary" variant="filled" disabled={!libelle.trim()} isLoading={busy}>
            {t('viescolaire.utils.save')}
          </Button>
        </Modal.Footer>
      </form>
    </Modal>
  );
}

/** Synthèse du bilan périodique (`display_synthese.html`), avec l'historique des périodes. */
export function Synthese({ classe, periode, eleveId, periodes, editable }: Ctx & { editable: boolean }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const periodeLabel = usePeriodeLabel();
  const [history, setHistory] = useState(false);
  const [error, setError] = useState(false);
  const query = useQuery({ queryKey: avisKey(structureId, eleveId), queryFn: () => api.getAvisSyntheses(structureId, eleveId) });
  if (query.isLoading || !query.data) return null;
  const data = query.data;
  const current = avisSynthesePeriode(data, periode.id_type);
  const libelleAvis = (id: number | null) => data.libelleAvis.find((a) => a.id === id)?.libelle ?? '—';
  const label = (p: PeriodeClasse) => periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle });

  return (
    <section className="card p-16 d-flex flex-column gap-8">
      <div className="d-flex justify-content-between align-items-center gap-12">
        <h3 className="h6 mb-0">
          {t('evaluations.synthese.acquis.bilan.periodique')} {label(periode)}
        </h3>
        <Button type="button" size="sm" color="secondary" variant="outline" onClick={() => setHistory(true)}>
          {t('history')}
        </Button>
      </div>
      {error && <Alert type="danger">{t('evaluation.synthese.bilan.periodique.save.error')}</Alert>}
      <AppreciationInput
        label={t('evaluations.synthese.acquis.bilan.periodique')}
        value={current.synthese}
        disabled={!editable}
        multiline
        maxLength={MAX_600}
        onCommit={async (value) => {
          if (value === current.synthese) return;
          try {
            setError(false);
            await api.saveSynthese({ structureId, classeId: classe.id, eleveId, periode: periode.id_type }, value);
          } catch {
            setError(true);
          } finally {
            await queryClient.invalidateQueries({ queryKey: avisKey(structureId, eleveId) });
          }
        }}
      />
      {history && (
        <Modal id="conseil-synthese-history" isOpen size="lg" onModalClose={() => setHistory(false)}>
          <Modal.Header onModalClose={() => setHistory(false)}>{t('history')}</Modal.Header>
          <Modal.Body>
            <div className="d-flex flex-column gap-16">
              {periodes.map((p) => {
                const old = avisSynthesePeriode(data, p.id_type);
                return (
                  <article key={p.id_type} className="border-bottom pb-12">
                    <h4 className="h6">
                      {t('evaluations.synthese.acquis.bilan.periodique')} {label(p)}
                    </h4>
                    <p className="mb-4">{old.synthese || '—'}</p>
                    <div className="small">
                      {t('evaluations.evaluation.avis.conseil')} : {libelleAvis(old.avisConseil)}
                    </div>
                    <div className="small">
                      {t('evaluations.evaluation.avis.orientation')} : {libelleAvis(old.avisOrientation)}
                    </div>
                  </article>
                );
              })}
            </div>
          </Modal.Body>
        </Modal>
      )}
    </section>
  );
}

const PROJET_KINDS: Array<{ type: number; label: string }> = [
  { type: 1, label: 'enseignements.pratiques.interdisciplinaires' },
  { type: 2, label: 'accompagnements.personnalises' },
  { type: 3, label: 'parcours.educatifs' },
];

/** Onglet « Projets » (`display_projets.html`) : l'appréciation de l'élève sur chaque élément de la classe. */
export function ProjetsEleve({ classe, periode, eleveId, editable }: Ctx & { editable: boolean }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const [error, setError] = useState(false);
  const elementsQuery = useQuery({
    queryKey: ['competences', structureId, 'projet-elements', classe.id, 'tous'],
    queryFn: () => api.getProjetElements(structureId, classe.id),
  });
  const ids = (elementsQuery.data ?? []).map((e) => e.id);
  const teachersQuery = useQuery({
    queryKey: ['competences', structureId, 'projet-teachers', classe.id, ids],
    queryFn: () => api.getProjetTeachers(structureId, classe.id, ids),
    enabled: elementsQuery.isSuccess,
  });
  const appKey = ['competences', structureId, 'projet-appreciations', classe.id, periode.id_type, ids];
  const appQuery = useQuery({
    queryKey: appKey,
    queryFn: () => api.getProjetAppreciations(structureId, classe.id, periode.id_type, ids),
    enabled: elementsQuery.isSuccess,
  });
  if (elementsQuery.isLoading || appQuery.isLoading) return <LoadingScreen position={false} />;
  const elements = elementsQuery.data ?? [];
  if (elements.length === 0) return <Alert type="info">{t('evaluation.bilan.periodique.projet.empty')}</Alert>;
  const byElement = appreciationsByElement(appQuery.data ?? []);

  return (
    <div className="d-flex flex-column gap-16">
      {error && <Alert type="danger">{t('competences.react.saisie.save.error')}</Alert>}
      {PROJET_KINDS.map((kind) => {
        const list = elements.filter((e) => e.type === kind.type);
        if (list.length === 0) return null;
        return (
          <section key={kind.type} className="card p-16 d-flex flex-column gap-12">
            <h3 className="h6 mb-0">{t(kind.label)}</h3>
            {list.map((element) => {
              const previous = byElement.get(element.id)?.eleves.get(eleveId) ?? '';
              return (
                <div key={element.id} className="row g-12 align-items-start">
                  <div className="col-12 col-md-4">
                    <div className="fw-bold">{elementTitle(element)}</div>
                    {element.type === 1 && element.theme && <div className="small">{element.theme.libelle}</div>}
                    <div className="small fst-italic">{[...new Set(teachersQuery.data?.get(element.id) ?? [])].sort().join(', ')}</div>
                  </div>
                  <div className="col-12 col-md-8">
                    <AppreciationInput
                      label={`${elementTitle(element)} — ${t('viescolaire.utils.appreciation')}`}
                      value={previous}
                      disabled={!editable}
                      multiline
                      maxLength={MAX_PROJET_APPRECIATION}
                      onCommit={async (value) => {
                        if (value === previous) return;
                        try {
                          setError(false);
                          await api.saveAppreciationElementConseil(
                            { structureId, classe, periode: periode.id_type, elementId: element.id, eleveId },
                            value,
                          );
                        } catch {
                          setError(true);
                        } finally {
                          await queryClient.invalidateQueries({ queryKey: appKey });
                        }
                      }}
                    />
                  </div>
                </div>
              );
            })}
          </section>
        );
      })}
    </div>
  );
}

const COLONNES: Array<{ key: 'retard' | 'abs_just' | 'abs_non_just' | 'abs_totale_heure'; label: string; unit?: string }> = [
  { key: 'retard', label: 'viescolaire.retards' },
  { key: 'abs_just', label: 'viescolaire.abs.justified', unit: 'half.days' },
  { key: 'abs_non_just', label: 'viescolaire.abs.not.justified', unit: 'half.days' },
  { key: 'abs_totale_heure', label: 'viescolaire.nb.courses.lost', unit: 'hours' },
];

/**
 * Onglet « Vie scolaire » (`display_vie_scolaire.html`) : retards et absences de la période —
 * modifiables sauf quand ils viennent du module Présences —, appréciation du CPE, et l'historique
 * des périodes avec le total de l'année.
 */
export function VieScolaire({
  classe,
  periode,
  eleveId,
  periodes,
  canEdit,
  canAppreciation,
}: Ctx & { canEdit: boolean; canAppreciation: boolean }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const periodeLabel = usePeriodeLabel();
  const [error, setError] = useState(false);
  const key = ['competences', structureId, 'evenements', classe.id, eleveId];
  const evenementsQuery = useQuery({ queryKey: key, queryFn: () => api.getEvenements(structureId, classe.id, eleveId) });
  const cpeKey = ['competences', structureId, 'appreciation-cpe', eleveId, periode.id_type];
  const cpeQuery = useQuery({ queryKey: cpeKey, queryFn: () => api.getAppreciationCPE(structureId, eleveId, periode.id_type) });
  if (evenementsQuery.isLoading || cpeQuery.isLoading) return <LoadingScreen position={false} />;

  const evenements = evenementsQuery.data ?? [];
  const fromPresences = !!evenements[0]?.from_presences;
  const lignes = evenementsHistorique(
    evenements,
    periodes.map((p) => p.id_type),
  );
  const ligne = lignes.find((l) => l.id_periode === periode.id_type)!;
  const label = (l: EvenementLigne) => {
    const p = periodes.find((x) => x.id_type === l.id_periode);
    return p ? periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle }) : t('viescolaire.utils.annee');
  };
  const run = async (write: () => Promise<unknown>, invalidate: unknown[]) => {
    try {
      setError(false);
      await write();
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: invalidate });
    }
  };

  return (
    <div className="d-flex flex-column gap-16">
      {error && <Alert type="danger">{t('competences.react.saisie.save.error')}</Alert>}
      <section className="card p-16 d-flex flex-column gap-12">
        <h3 className="h6 mb-0">{t('competences.on.periode')}</h3>
        {fromPresences && <p className="small text-muted mb-0">{t('competences.react.conseil.from.presences')}</p>}
        <div className="row g-12">
          {COLONNES.map((c) => (
            <div key={c.key} className="col-12 col-md-3">
              <label htmlFor={`vie-${c.key}`} className="form-label">
                {t(c.label).trim()}
                {c.unit && ` (${t(c.unit).trim()})`}
              </label>
              <input
                id={`vie-${c.key}`}
                key={`${c.key}-${ligne[c.key]}`}
                type="number"
                min={0}
                className="form-control"
                defaultValue={ligne[c.key]}
                disabled={!canEdit || fromPresences}
                onBlur={(e) => {
                  const value = Math.max(0, Number(e.target.value) || 0);
                  if (value !== ligne[c.key]) void run(() => api.saveEvenement(eleveId, periode.id_type, c.key, value), key);
                }}
              />
            </div>
          ))}
        </div>
        <AppreciationInput
          label={t('bilan.periodique.appreciationCPE.placeholder')}
          value={cpeQuery.data ?? ''}
          disabled={!canAppreciation}
          multiline
          maxLength={MAX_600}
          onCommit={async (value) => {
            if (value !== (cpeQuery.data ?? '')) await run(() => api.saveAppreciationCPE(eleveId, periode.id_type, value), cpeKey);
          }}
        />
      </section>
      <section className="card p-16">
        <h3 className="h6">{t('history')}</h3>
        <div className="table-responsive">
          <table className="table table-sm mb-0">
            <thead>
              <tr>
                <th scope="col">{t('viescolaire.utils.periode')}</th>
                {COLONNES.map((c) => (
                  <th key={c.key} scope="col">
                    {t(c.label)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {lignes.map((l) => (
                <tr key={l.id_periode ?? 'annee'} className={l.id_periode === null ? 'fw-bold' : undefined}>
                  <th scope="row" className="fw-normal">
                    {label(l)}
                  </th>
                  {COLONNES.map((c) => (
                    <td key={c.key}>
                      {l[c.key]}
                      {c.unit && ` ${t(c.unit).trim()}`}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}

const COLORS = { eleve: '#00ADF9', classe: '#787c87', min: '#46BFBD', max: '#fd9236' };

/**
 * Onglet « Graphiques » (`display_graphiques.html`) : par matière puis par domaine, en bâtons ou
 * en radar, les niveaux de compétence (élève, classe, répartition) et, pour les matières, les
 * moyennes ; ou la comparaison de l'élève entre plusieurs périodes.
 */
const PERIODE_COLORS = ['#00ADF9', '#fd9236', '#dc151c', '#46BFBD', '#949fb1', '#5f626c'];

export function Graphiques({ classe, periode, eleveId, periodes }: Ctx) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const { structureId } = useStructure();
  const [type, setType] = useState<'baton' | 'radar'>('baton');
  const [show, setShow] = useState({ competences: true, notes: false });
  const matieresQuery = useQuery({
    queryKey: ['competences', structureId, 'graph', 'matiere', classe.id, eleveId, periode.id_type],
    queryFn: () => api.getGraphData('matiere', structureId, classe, eleveId, periode.id_type),
  });
  const domainesQuery = useQuery({
    queryKey: ['competences', structureId, 'graph', 'domaine', classe.id, eleveId, periode.id_type],
    queryFn: () => api.getGraphData('domaine', structureId, classe, eleveId, periode.id_type),
  });
  const levelsQuery = useQuery({ queryKey: ['competences', structureId, 'maitrise'], queryFn: () => api.getMaitriseLevels(structureId) });
  const levels = levelsForCycle(levelsQuery.data ?? [], classe.id_cycle);
  const Chart = type === 'radar' ? RadarChart : BarChart;
  const periodeLabel = usePeriodeLabel();
  const [comparing, setComparing] = useState(false);
  const [compared, setCompared] = useState<Set<number>>(() => new Set(periodes.map((p) => p.id_type)));
  const chosen = periodes.filter((p) => compared.has(p.id_type));
  const comparisonQueries = useQueries({
    queries: comparing
      ? chosen.flatMap((p) =>
          (['matiere', 'domaine'] as const).map((kind) => ({
            queryKey: ['competences', structureId, 'graph', kind, classe.id, eleveId, p.id_type],
            queryFn: () => api.getGraphData(kind, structureId, classe, eleveId, p.id_type),
          })),
        )
      : [],
  });
  // Au moins un des deux affichages reste coché (`unlessOneChecked`).
  const toggle = (k: 'competences' | 'notes') => setShow((s) => (s[k] && !s[k === 'notes' ? 'competences' : 'notes'] ? s : { ...s, [k]: !s[k] }));

  const section = (title: string, rows: ReturnType<typeof graphRows>, withNotes: boolean) => {
    const categories = rows.map((r) => r.label);
    const niveaux: Series[] = [
      { label: t('level.student'), color: COLORS.eleve, values: rows.map((r) => r.niveauEleve) },
      { label: t('level.class'), color: COLORS.classe, values: rows.map((r) => r.niveauClasse) },
    ];
    const notes: Series[] = [
      { label: t('average.student'), color: COLORS.eleve, values: rows.map((r) => r.moyenneEleve) },
      { label: t('average.class'), color: COLORS.classe, values: rows.map((r) => r.moyenneClasse) },
      { label: t('competences.react.graph.min'), color: COLORS.min, values: rows.map((r) => r.min) },
      { label: t('competences.react.graph.max'), color: COLORS.max, values: rows.map((r) => r.max) },
    ];
    return (
      <section className="card p-16 d-flex flex-column gap-12">
        <h3 className="h6 mb-0">{t(title)}</h3>
        {rows.length === 0 ? (
          <Alert type="info">{t('competences.react.graph.empty')}</Alert>
        ) : (
          <>
            {show.competences && (
              <>
                <Chart title={`${t(title)} — ${t('evaluation.bilan.periodique.graphiques.competences')}`} categories={categories} series={niveaux} max={4} step={1} />
                <div>
                  <h4 className="h6 small text-muted">{t('competences.react.graph.repartition')}</h4>
                  <RepartitionBars rows={rows} levels={levels} />
                </div>
              </>
            )}
            {withNotes && show.notes && (
              <Chart title={`${t(title)} — ${t('evaluation.bilan.periodique.graphiques.notes')}`} categories={categories} series={notes} max={20} step={2} />
            )}
          </>
        )}
      </section>
    );
  };

  const comparison = (kind: 'matiere' | 'domaine', title: string, value: (r: ReturnType<typeof graphRows>[number]) => number | null, max: number, step: number) => {
    const byPeriode = chosen.map((p, i) => ({
      label: periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle }),
      rows: graphRows((comparisonQueries[i * 2 + (kind === 'domaine' ? 1 : 0)]?.data as never) ?? []),
    }));
    const { categories, series } = comparisonSeries(byPeriode, value);
    if (categories.length === 0) return <Alert type="info">{t('competences.react.graph.empty')}</Alert>;
    return <Chart title={title} categories={categories} series={series.map((x, i) => ({ ...x, color: PERIODE_COLORS[i % PERIODE_COLORS.length] }))} max={max} step={step} />;
  };

  return (
    <div className="d-flex flex-column gap-16">
      <div className="d-flex flex-wrap gap-16 align-items-center">
        <div className="form-check form-switch">
          <input id="graph-comparison" type="checkbox" role="switch" className="form-check-input" checked={comparing} onChange={(e) => setComparing(e.target.checked)} />
          <label htmlFor="graph-comparison" className="form-check-label">
            {t('evaluation.bilan.periodique.open.comparison')}
          </label>
        </div>
        <div className="btn-group" role="group" aria-label={t('competences.react.graph.type')}>
          {(['baton', 'radar'] as const).map((v) => (
            <button key={v} type="button" className={`btn btn-sm ${type === v ? 'btn-primary' : 'btn-outline-primary'}`} aria-pressed={type === v} onClick={() => setType(v)}>
              {t(`evaluation.bilan.periodique.graphiques.${v}`)}
            </button>
          ))}
        </div>
        {(['competences', 'notes'] as const).map((k) => (
          <div key={k} className="form-check">
            <input id={`graph-${k}`} type="checkbox" className="form-check-input" checked={show[k]} onChange={() => toggle(k)} />
            <label htmlFor={`graph-${k}`} className="form-check-label">
              {t(`evaluation.bilan.periodique.graphiques.${k}`)}
            </label>
          </div>
        ))}
      </div>
      {comparing && (
        <fieldset className="d-flex flex-wrap gap-12">
          <legend className="h6 w-100 mb-0">{t('evaluation.comparison.options')}</legend>
          {periodes.map((p) => (
            <div key={p.id_type} className="form-check">
              <input
                id={`graph-compare-${p.id_type}`}
                type="checkbox"
                className="form-check-input"
                checked={compared.has(p.id_type)}
                onChange={() =>
                  setCompared((sel) => {
                    const next = new Set(sel);
                    if (next.has(p.id_type)) next.delete(p.id_type);
                    else next.add(p.id_type);
                    return next;
                  })
                }
              />
              <label htmlFor={`graph-compare-${p.id_type}`} className="form-check-label">
                {periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle })}
              </label>
            </div>
          ))}
        </fieldset>
      )}
      {comparing ? (
        chosen.length < 2 ? (
          <Alert type="info">{t('evaluations.choose.at.least.two.periode')}</Alert>
        ) : comparisonQueries.some((q) => q.isLoading) ? (
          <LoadingScreen position={false} />
        ) : (
          <>
            {show.competences && (
              <section className="card p-16 d-flex flex-column gap-12">
                <h3 className="h6 mb-0">{t('evaluations.bilan.by.subject')}</h3>
                {comparison('matiere', `${t('evaluations.bilan.by.subject')} — ${t('level.student')}`, (r) => r.niveauEleve, 4, 1)}
              </section>
            )}
            {show.notes && (
              <section className="card p-16 d-flex flex-column gap-12">
                <h3 className="h6 mb-0">{t('evaluations.bilan.by.subject')}</h3>
                {comparison('matiere', `${t('evaluations.bilan.by.subject')} — ${t('average.student')}`, (r) => r.moyenneEleve, 20, 2)}
              </section>
            )}
            {show.competences && (
              <section className="card p-16 d-flex flex-column gap-12">
                <h3 className="h6 mb-0">{t('evaluations.bilan.by.domaine')}</h3>
                {comparison('domaine', `${t('evaluations.bilan.by.domaine')} — ${t('level.student')}`, (r) => r.niveauEleve, 4, 1)}
              </section>
            )}
          </>
        )
      ) : matieresQuery.isLoading || domainesQuery.isLoading ? (
        <LoadingScreen position={false} />
      ) : matieresQuery.isError || domainesQuery.isError ? (
        <Alert type="danger">{t('competences.react.loading.error')}</Alert>
      ) : (
        <>
          {section('evaluations.bilan.by.subject', graphRows(matieresQuery.data ?? []), true)}
          {show.competences && section('evaluations.bilan.by.domaine', graphRows(domainesQuery.data ?? []), false)}
        </>
      )}
    </div>
  );
}

/**
 * Onglet « Compétences numériques » (`diplay_digital_skills.html`), pour une classe de cycle 3 :
 * le niveau de l'élève sur chaque compétence du référentiel, par domaine, et les appréciations de
 * l'élève et de la classe.
 */
export function DigitalSkillsTab({ classe, eleveId, editable }: Ctx & { editable: boolean }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const [error, setError] = useState(false);
  const key = ['competences', structureId, 'digital-skills', classe.id, eleveId];
  const allQuery = useQuery({ queryKey: ['competences', structureId, 'digital-skills-ref'], queryFn: () => api.getDigitalSkills(structureId) });
  const eleveQuery = useQuery({ queryKey: key, queryFn: () => api.getDigitalSkillsEleve(structureId, classe.id, eleveId) });
  if (allQuery.isLoading || eleveQuery.isLoading) return <LoadingScreen position={false} />;
  if (allQuery.isError || eleveQuery.isError) return <Alert type="danger">{t('evaluation.digital.skills.sync.error')}</Alert>;

  const state = eleveQuery.data ?? {};
  const domaines = digitalDomaines(allQuery.data ?? [], state.evaluatedDigitalSkills);
  const run = async (write: () => Promise<unknown>) => {
    try {
      setError(false);
      await write();
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
    }
  };
  const levelLabel = (level: number) => (level === 0 ? t('not.evaluated') : `${t('level')} ${level}`);

  return (
    <div className="d-flex flex-column gap-16">
      {error && <Alert type="danger">{t('evaluation.digital.skills.save.error')}</Alert>}
      <section className="card p-16">
        <div className="table-responsive">
          <table className="table align-middle mb-0">
            <thead>
              <tr>
                <th scope="col" />
                {[0, 1, 2, 3].map((level) => (
                  <th key={level} scope="col" className="text-center">
                    {levelLabel(level)}
                  </th>
                ))}
              </tr>
            </thead>
            {domaines.map((d) => (
              <tbody key={d.id}>
                <tr>
                  <th scope="rowgroup" colSpan={5} className="table-light">
                    {d.libelle}
                  </th>
                </tr>
                {d.skills.map((skill) => (
                  <tr key={skill.id_digital_skill}>
                    <th scope="row" className="fw-normal">
                      {skill.libelle}
                    </th>
                    {[0, 1, 2, 3].map((level) => (
                      <td key={level} className="text-center">
                        <input
                          type="radio"
                          className="form-check-input"
                          name={`digital-${skill.id_digital_skill}`}
                          aria-label={`${skill.libelle} : ${levelLabel(level)}`}
                          checked={skill.level === level}
                          disabled={!editable}
                          onChange={() => run(() => api.saveDigitalSkillLevel(structureId, eleveId, skill.id_digital_skill, level, skill.evaluationId))}
                        />
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            ))}
          </table>
        </div>
      </section>
      <section className="card p-16 d-flex flex-column gap-12">
        <div>
          <h3 className="h6">{t('evaluation.bilan.periodique.digital.skills.appreciation.student')}</h3>
          <AppreciationInput
            label={t('evaluation.bilan.periodique.digital.skills.appreciation.student')}
            value={state.studentAppreciation?.appreciation ?? ''}
            disabled={!editable}
            multiline
            maxLength={MAX_600}
            onCommit={async (value) => {
              if (value !== (state.studentAppreciation?.appreciation ?? ''))
                await run(() => api.saveDigitalAppreciationEleve(structureId, eleveId, value, state.studentAppreciation?.id));
            }}
          />
        </div>
        <div>
          <h3 className="h6">{t('evaluation.bilan.periodique.digital.skills.appreciation.class')}</h3>
          <AppreciationInput
            label={t('evaluation.bilan.periodique.digital.skills.appreciation.class')}
            value={state.classAppreciation?.appreciation ?? ''}
            disabled={!editable}
            multiline
            maxLength={MAX_600}
            onCommit={async (value) => {
              if (value !== (state.classAppreciation?.appreciation ?? ''))
                await run(() => api.saveDigitalAppreciationClasse(classe, value, state.classAppreciation?.id));
            }}
          />
        </div>
      </section>
    </div>
  );
}
