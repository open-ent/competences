import { Alert, Button, LoadingScreen, Modal } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useId, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useSearchParams } from 'react-router-dom';

import * as api from '../api';
import { BilanFinCycle } from '../features/BilanFinCycle';
import type { FamilyChild } from '../family';
import { useChildData } from '../familyContext';
import { BulletinView } from './FamilyBulletin';
import { ReleveView } from './FamilyReleve';
import { AcquisitionsGraph } from '../features/AcquisitionsGraph';
import { EvaluationLibre } from '../features/EvaluationLibre';
import { ExportSuivi } from '../features/ExportSuivi';
import { FicheEleve } from '../features/FicheEleve';
import { ClasseSelect, usePeriodeLabel } from '../features/Filters';
import { DomaineBlock, EnseignementBlocs, Legend, VueToggle } from '../features/SuiviTree';
import { formatDate, isChefEtabOrHeadTeacher, isValidClasse, sortClasses } from '../rules';
import { levelsForCycle, sortEleves } from '../saisie';
import { useStructure, useStructureData, useViewer } from '../structure';
import { CompetenceEvaluation, enseignementBlocs, finalMatieres, myTeachers, nextFinal } from '../suivi';
import type { PeriodeClasse } from '../types';

/**
 * Suivi des compétences d'un élève (`#/competences/eleve`) : par domaine du socle, le niveau de
 * chaque compétence — sur toutes les évaluations, ou sur les miennes avec niveau atteint et niveau
 * final modifiable —, et le détail des évaluations qui l'ont produit.
 *
 * Accepte `?idEleve=…&idClasse=…`, posés par la recherche d'élève de l'accueil (comme l'AngularJS).
 *
 * Présentation par domaine ou par enseignement ; onglets suivi des notes, bulletins et bilan de fin de cycle ; évaluation
 * libre (ajout et suppression), export, fiche de l'élève (photo, répartition des niveaux, vie scolaire), barre de
 * proportion et graphique d'évolution de chaque compétence. La vue « cycle » n'existe que dans l'espace parents.
 */
export function SuiviEleve() {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const [params, setParams] = useSearchParams();
  const { structureId, structures, rightsLoaded, isLoading: structuresLoading } = useStructure();
  const data = useStructureData();
  const viewer = useViewer();
  const periodeLabel = usePeriodeLabel();
  const periodeId = useId();
  const eleveSelectId = useId();

  const classeId = params.get('idClasse');
  const eleveId = params.get('idEleve');
  const [periodeKey, setPeriodeKey] = useState<string>('');
  const [vue, setVue] = useState<'suivi' | 'notes' | 'bulletins' | 'bfc'>('suivi');
  const [exporting, setExporting] = useState(false);
  const setParam = (patch: Record<string, string | null>) => {
    const next = new URLSearchParams(params);
    Object.entries(patch).forEach(([k, v]) => (v === null ? next.delete(k) : next.set(k, v)));
    setParams(next, { replace: true });
  };

  const classes = useMemo(
    () => (viewer ? sortClasses(data.classes.filter((c) => isValidClasse(c.id, undefined, data.classes, viewer))) : []),
    [data.classes, viewer],
  );
  const classe = data.classes.find((c) => c.id === classeId);

  const elevesQuery = useQuery({
    queryKey: ['competences', 'eleves-classe', classeId],
    queryFn: () => api.getElevesDevoir(classe!),
    enabled: !!classe,
  });
  const periodesQuery = useQuery({
    queryKey: ['competences', 'periodes-classe', classeId],
    queryFn: () => api.getPeriodesClasse(classeId!),
    enabled: !!classeId,
  });
  const periodes = useMemo(() => (periodesQuery.data ?? []).filter((p) => p.id !== null).sort((a, b) => a.id_type - b.id_type), [periodesQuery.data]);
  // Période par défaut : celle en cours, sinon l'année (`getCurrentPeriode`).
  useEffect(() => {
    if (!periodesQuery.data || periodeKey !== '') return;
    const today = viewer?.today ?? '';
    const current = periodes.find((p) => p.timestamp_dt.slice(0, 10) <= today && today <= p.timestamp_fn.slice(0, 10));
    setPeriodeKey(current ? String(current.id_type) : 'annee');
  }, [periodesQuery.data, periodes, periodeKey, viewer?.today]);
  const periode = periodes.find((p) => String(p.id_type) === periodeKey);

  const eleves = useMemo(() => sortEleves(elevesQuery.data ?? []), [elevesQuery.data]);
  const eleveIndex = eleves.findIndex((e) => e.id === eleveId);
  const eleve = eleves[eleveIndex];

  if (structuresLoading || !rightsLoaded) return <LoadingScreen position={false} />;
  if (structures.length === 0) return <Alert type="info">{t('competences.react.no.structure')}</Alert>;
  if (data.isLoading || !viewer) return <LoadingScreen position={false} />;

  const nameOf = (e: (typeof eleves)[number]) => e.displayName ?? `${e.lastName ?? ''} ${e.firstName ?? ''}`.trim();

  return (
    <div className="d-flex flex-column gap-16">
      <h1 className="h3 mb-0">{t('evaluations.suivi.eleve.title')}</h1>

      <section className="card p-16">
        <h2 className="h6">{t('viescolaire.utils.criterion')}</h2>
        <div className="row g-12">
          <ClasseSelect
            className="col-12 col-md-3"
            label={t('viescolaire.utils.class.groupe')}
            emptyLabel="—"
            classes={classes}
            value={classeId}
            onChange={(id) => {
              setPeriodeKey('');
              setParam({ idClasse: id, idEleve: null });
            }}
          />
          <div className="col-12 col-md-3">
            <label htmlFor={periodeId} className="form-label">
              {t('viescolaire.utils.periode')}
            </label>
            <select id={periodeId} className="form-select" value={periodeKey} disabled={!classeId} onChange={(e) => setPeriodeKey(e.target.value)}>
              {periodes.map((p) => (
                <option key={p.id_type} value={String(p.id_type)}>
                  {periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle })}
                </option>
              ))}
              <option value="annee">{t('viescolaire.utils.annee')}</option>
            </select>
          </div>
          <div className="col-12 col-md-3">
            <label htmlFor={eleveSelectId} className="form-label">
              {t('viescolaire.utils.student')}
            </label>
            <select
              id={eleveSelectId}
              className="form-select"
              value={eleveId ?? ''}
              disabled={!classeId}
              onChange={(e) => setParam({ idEleve: e.target.value || null })}
            >
              <option value="">—</option>
              {eleves.map((e) => (
                <option key={e.id} value={e.id}>
                  {nameOf(e)}
                </option>
              ))}
            </select>
          </div>
        </div>
      </section>

      {!classe || !eleve ? (
        <Alert type="info">{t('evaluation.suivi.eleve.empty')}</Alert>
      ) : classe.id_cycle == null ? (
        <Alert type="info">{t('evaluation.creation.no.cycle')}</Alert>
      ) : (
        <>
          <div className="d-flex align-items-center justify-content-between gap-12">
            <Button
              type="button"
              color="tertiary"
              variant="ghost"
              disabled={eleveIndex <= 0}
              onClick={() => setParam({ idEleve: eleves[eleveIndex - 1].id })}
            >
              ← {eleveIndex > 0 ? nameOf(eleves[eleveIndex - 1]) : ''}
            </Button>
            <h2 className={`h4 mb-0 ${eleve.deleteDate ? 'text-decoration-line-through' : ''}`}>{nameOf(eleve)}</h2>
            <Button
              type="button"
              color="tertiary"
              variant="ghost"
              disabled={eleveIndex >= eleves.length - 1}
              onClick={() => setParam({ idEleve: eleves[eleveIndex + 1].id })}
            >
              {eleveIndex < eleves.length - 1 ? nameOf(eleves[eleveIndex + 1]) : ''} →
            </Button>
          </div>
          <FicheEleve key={`${eleve.id}-${periodeKey}`} classe={classe} eleve={eleve} periode={periodeKey === 'annee' ? null : (periode ?? null)} periodes={periodes} />
          <div className="d-flex gap-8" role="tablist" aria-label={t('evaluations.suivi.eleve.title')}>
            {(
              [
                ['suivi', 'evaluation.eleve.header.followItems'],
                ['notes', 'evaluation.eleve.header.followNotes'],
                ['bulletins', 'evaluation.eleve.header.bulletins'],
                ['bfc', 'evaluations.bilan.fin.cycle.title'],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                role="tab"
                aria-selected={vue === id}
                className={`btn ${vue === id ? 'btn-primary' : 'btn-outline-primary'}`}
                onClick={() => setVue(id)}
              >
                {t(label)}
              </button>
            ))}
          </div>
          <div className="d-flex justify-content-end">
            <Button type="button" color="secondary" variant="outline" onClick={() => setExporting(true)}>
              {t('evaluations.export.file')}
            </Button>
          </div>
          {exporting && (
            <ExportSuivi classe={classe} periode={periodeKey === 'annee' ? null : (periode ?? null)} eleveId={eleve.id} onClose={() => setExporting(false)} />
          )}
          {vue === 'suivi' ? (
            <SuiviCompetences
              key={`${eleve.id}-${periodeKey}`}
              classe={classe}
              eleveId={eleve.id}
              periode={periodeKey === 'annee' ? null : (periode ?? null)}
              periodes={periodes}
            />
          ) : vue === 'bfc' ? (
            <BilanFinCycle key={eleve.id} classe={classe} eleveId={eleve.id} />
          ) : (
            <EleveFamilyView key={`${eleve.id}-${vue}`} vue={vue} child={{ id: eleve.id, firstName: eleve.firstName ?? '', lastName: eleve.lastName ?? '', displayName: eleve.displayName, idClasse: classe.id, idStructure: structureId }} />
          )}
        </>
      )}
    </div>
  );
}

function SuiviCompetences({
  classe,
  eleveId,
  periode,
  periodes,
}: {
  classe: NonNullable<ReturnType<typeof useStructureData>['classes'][number]>;
  eleveId: string;
  periode: PeriodeClasse | null;
  periodes: PeriodeClasse[];
}) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const queryClient = useQueryClient();
  const { structureId, rights } = useStructure();
  const viewer = useViewer()!;
  const idCycle = classe.id_cycle!;
  const chef = isChefEtabOrHeadTeacher(viewer);
  const [onlyMine, setOnlyMine] = useState(!(chef || viewer.isPersEducNat));
  const [onlyEvaluated, setOnlyEvaluated] = useState(true);
  const [error, setError] = useState(false);
  const [vue, setVue] = useState<'domaines' | 'enseignements'>('domaines');
  const [libre, setLibre] = useState<{ id: number; nom: string } | null>(null);
  const [toDelete, setToDelete] = useState<CompetenceEvaluation | null>(null);
  const data = useStructureData();

  const notesKey = ['competences', structureId, 'suivi', eleveId, idCycle, periode?.id_type ?? 'annee'];
  const domainesQuery = useQuery({
    queryKey: ['competences', 'domaines-eleve', classe.id, eleveId, idCycle],
    queryFn: () => api.getDomainesEleve(classe.id, eleveId, idCycle),
  });
  const notesQuery = useQuery({ queryKey: notesKey, queryFn: () => api.getCompetenceNotesEleve(eleveId, idCycle, periode?.id_type ?? null) });
  const conversionQuery = useQuery({
    queryKey: ['competences', structureId, 'conversion', classe.id],
    queryFn: () => api.getConversionTable(structureId, classe.id),
  });
  const averageQuery = useQuery({ queryKey: ['competences', structureId, 'skill-average'], queryFn: () => api.getSkillAverageOption(structureId) });
  const levelsQuery = useQuery({ queryKey: ['competences', structureId, 'maitrise'], queryFn: () => api.getMaitriseLevels(structureId) });

  const enseignementsQuery = useQuery({
    queryKey: ['competences', 'enseignements', classe.id, idCycle],
    queryFn: () => api.getEnseignements(classe.id, idCycle),
    enabled: vue === 'enseignements',
  });
  const teachers = useMemo(() => myTeachers(viewer.userId, classe, viewer.today), [viewer.userId, classe, viewer.today]);

  if ([domainesQuery, notesQuery, conversionQuery, averageQuery, levelsQuery].some((q) => q.isLoading)) {
    return <LoadingScreen position={false} />;
  }
  if (domainesQuery.isError || notesQuery.isError) return <Alert type="danger">{t('competences.react.loading.error')}</Alert>;

  const levels = levelsForCycle(levelsQuery.data ?? [], idCycle);
  const table = conversionQuery.data ?? [];
  const evaluations = notesQuery.data ?? [];
  const isYear = periode === null;
  // Le niveau final d'une période close ne se modifie plus (`isEndSaisieNivFinal`).
  const finalLocked = periode?.date_fin_saisie ? viewer.today > periode.date_fin_saisie.slice(0, 10) : false;
  const canSetFinal = rights.saveCompetenceNiveauFinal && onlyMine;

  const setFinal = async (competenceId: number, evals: CompetenceEvaluation[], current: number | undefined) => {
    try {
      setError(false);
      await api.saveNiveauFinal({
        id_periode: periode?.id_type ?? null,
        id_eleve: eleveId,
        niveau_final: nextFinal(current, levels.length),
        id_competence: competenceId,
        ids_matieres: finalMatieres(evals, teachers),
      });
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: notesKey });
    }
  };

  const deleteLibre = async () => {
    if (!toDelete) return;
    try {
      setError(false);
      await api.deleteDevoir(toDelete.id_devoir);
    } catch {
      setError(true);
    } finally {
      setToDelete(null);
      await queryClient.invalidateQueries({ queryKey: notesKey });
    }
  };

  const blockProps = {
    evaluations,
    teachers,
    table,
    levels,
    options: { average: !!averageQuery.data, isYear },
    onlyMine,
    onlyEvaluated,
    finalEditable: canSetFinal && !finalLocked,
    onSetFinal: setFinal,
    // La direction n'y avait pas accès dans l'AngularJS (« en construction »).
    onEvaluationLibre: !isChefEtabOrHeadTeacher(viewer) ? setLibre : undefined,
    onDeleteLibre: setToDelete,
  };

  return (
    <section className="card p-16 d-flex flex-column gap-12">
      <div className="d-flex flex-wrap gap-16">
        <div className="form-check">
          <input id="suivi-only-mine" type="checkbox" className="form-check-input" checked={onlyMine} onChange={(e) => setOnlyMine(e.target.checked)} />
          <label htmlFor="suivi-only-mine" className="form-check-label">
            {t('competences.react.suivi.only.mine')}
          </label>
        </div>
        <div className="form-check">
          <input
            id="suivi-only-evaluated"
            type="checkbox"
            className="form-check-input"
            checked={onlyEvaluated}
            onChange={(e) => setOnlyEvaluated(e.target.checked)}
          />
          <label htmlFor="suivi-only-evaluated" className="form-check-label">
            {t('evaluation.suivieleve.filtre.competence')}
          </label>
        </div>
      </div>
      {table.length === 0 && <Alert type="warning">{t('competences.react.suivi.no.conversion')}</Alert>}
      {canSetFinal && finalLocked && <Alert type="warning">{t('evaluations.suivi.eleve.niveau.final.end.saisie.warning')}</Alert>}
      {error && <Alert type="danger">{t('competences.react.saisie.save.error')}</Alert>}

      <Legend levels={levels} />

      {table.length > 0 && <AcquisitionsGraph domaines={domainesQuery.data ?? []} evaluations={evaluations} table={table} options={blockProps.options} />}

      {libre && (
        <EvaluationLibre
          classe={classe}
          eleveId={eleveId}
          competence={libre}
          periodes={periodes}
          levels={levels}
          onClose={() => setLibre(null)}
          onSaved={() => void queryClient.invalidateQueries({ queryKey: notesKey })}
        />
      )}
      {toDelete && (
        <Modal id="delete-libre" isOpen size="md" onModalClose={() => setToDelete(null)}>
          <Modal.Header onModalClose={() => setToDelete(null)}>{t('evaluations.tab.delete')}</Modal.Header>
          <Modal.Body>
            <p>{t('evaluations.tab.delete.gonna')}</p>
            <p className="mb-0">
              <strong>{toDelete.evaluation_libelle}</strong>
              {toDelete.formative ? ' (F)' : ''} — {toDelete.owner_name} — {formatDate(toDelete.evaluation_date)}
            </p>
          </Modal.Body>
          <Modal.Footer>
            <Button color="tertiary" variant="ghost" onClick={() => setToDelete(null)}>
              {t('competences.cancel')}
            </Button>
            <Button color="danger" variant="filled" onClick={deleteLibre} data-delete-libre-confirm>
              {t('evaluations.evaluation.libre.delete')}
            </Button>
          </Modal.Footer>
        </Modal>
      )}
      <VueToggle value={vue} onChange={setVue} />
      {vue === 'enseignements' && enseignementsQuery.isLoading && <LoadingScreen position={false} />}
      {vue === 'enseignements' && (
        <EnseignementBlocs
          blocs={enseignementBlocs(enseignementsQuery.data ?? [], evaluations, new Map(data.matieres.map((m) => [m.id, m.name])))}
          {...blockProps}
        />
      )}
      {vue === 'domaines' && (domainesQuery.data ?? []).map((domaine) => <DomaineBlock key={domaine.id} domaine={domaine} {...blockProps} />)}
    </section>
  );
}

/**
 * Onglets « suivi des notes » et « bulletins » du suivi d'un élève : les vues de l'espace famille,
 * comme l'AngularJS qui y incluait le relevé des parents (`follow_notes.html`, `bulletins.html`).
 */
function EleveFamilyView({ vue, child }: { vue: 'notes' | 'bulletins'; child: FamilyChild }) {
  const data = useChildData(child);
  if (data.isLoading) return <LoadingScreen position={false} />;
  return vue === 'notes' ? <ReleveView child={child} data={data} /> : <BulletinView child={child} data={data} teacher />;
}

export default SuiviEleve;
