import { Alert, Button, LoadingScreen, Modal } from '@open-ent/react';
import { useQueries, useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useId, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { drawDomaineChart } from '../features/bulletinGraph';
import { graphRows } from '../graphiques';
import { AverageRoundingOption } from '../features/AverageRoundingOption';
import { FamilyArchivedBulletinsOption } from '../features/FamilyArchivedBulletinsOption';
import { ReportModels } from '../features/ReportModels';
import { applyModel, BULLETIN_OPTIONS, bulletinBody, bulletinPeriodes, mailChunks, orientationDefaultKey, PrintOptions, summarizeMailReports } from '../bulletins';
import type { BulletinMailReport, BulletinMailSummary } from '../bulletins';
import { usePeriodeLabel } from '../features/Filters';
import { isChefEtabOrHeadTeacher, sortClasses } from '../rules';
import { levelsForCycle, sortEleves } from '../saisie';
import { useStructure, useStructureData, useViewer } from '../structure';
import type { EleveDevoir } from '../types';

type Student = EleveDevoir & { idClasse: string; classeName: string };

/**
 * Génération des bulletins (`print_bulletin.html`) : classes et élèves, période, options des
 * deux pages, puis un PDF par classe, produit par le serveur. Les options choisies sont
 * mémorisées dans la même préférence que l'AngularJS (`competences.printBulletin`).
 *
 * Le bilan par domaine se dessine ici, un graphique par élève, puis se dépose sur le serveur qui
 * l'insère dans le PDF. Modèles d'options nommés ; logo de l'établissement, nom et signature du
 * chef d'établissement déposés et enregistrés pour l'établissement.
 */
export function Bulletins() {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const { structureId, structures, rights, rightsLoaded, isLoading: structuresLoading } = useStructure();
  const data = useStructureData();
  const viewer = useViewer();
  const periodeLabel = usePeriodeLabel();
  const periodeId = useId();
  const [selectedClasses, setSelectedClasses] = useState<Set<string>>(new Set());
  const [unselected, setUnselected] = useState<Set<string>>(new Set());
  const [periodeType, setPeriodeType] = useState<number | null>(null);
  const [print, setPrint] = useState<PrintOptions>({});
  const [mention, setMention] = useState('');
  const [orientation, setOrientation] = useState('');
  const [busy, setBusy] = useState(false);
  // Élèves en conflit de coefficients (détail affiché dans une fenêtre, comme la lightbox de l'AngularJS)
  const [conflictDetails, setConflictDetails] = useState<api.BulletinConflict[]>([]);
  const [showConflicts, setShowConflicts] = useState(false);
  const [message, setMessage] = useState<{ type: 'success' | 'danger' | 'warning'; text: string } | null>(null);
  const [confirmDuplicate, setConfirmDuplicate] = useState(false);
  // Envoi par e-mail aux responsables : confirmation, envoi en cours, compte rendu.
  const [confirmMail, setConfirmMail] = useState(false);
  const [mailBusy, setMailBusy] = useState(false);
  const [mailResult, setMailResult] = useState<BulletinMailSummary | null>(null);

  // Bulletins : classes (pas les groupes) de la direction, du professeur principal ou du personnel d'éducation.
  const classes = useMemo(
    () =>
      viewer
        ? sortClasses(data.classes.filter((c) => c.type_groupe === 0 && (isChefEtabOrHeadTeacher(viewer, c) || viewer.isPersEducNat)))
        : [],
    [data.classes, viewer],
  );
  const chosen = classes.filter((c) => selectedClasses.has(c.id));
  const classeQueries = useQueries({
    queries: chosen.flatMap((c) => [
      { queryKey: ['competences', 'eleves-classe', c.id], queryFn: () => api.getElevesDevoir(c) },
      { queryKey: ['competences', 'periodes-classe', c.id], queryFn: () => api.getPeriodesClasse(c.id) },
    ]),
  });
  const loadingClasses = classeQueries.some((q) => q.isLoading);
  const students: Student[] = useMemo(
    () =>
      sortEleves(
        chosen.flatMap((c, i) =>
          ((classeQueries[i * 2]?.data as EleveDevoir[] | undefined) ?? []).map((e) => ({ ...e, idClasse: c.id, classeName: c.name })),
        ),
      ),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [chosen.map((c) => c.id).join(','), classeQueries.map((q) => q.dataUpdatedAt).join(',')],
  );
  const periodes = useMemo(
    () => bulletinPeriodes(new Map(chosen.map((c, i) => [c.id, (classeQueries[i * 2 + 1]?.data as never) ?? []]))),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [chosen.map((c) => c.id).join(','), classeQueries.map((q) => q.dataUpdatedAt).join(',')],
  );
  const periode = periodes.find((p) => p.id_type === periodeType);

  const modelsQuery = useQuery({ queryKey: ['competences', structureId, 'matiere-models'], queryFn: () => api.getMatiereModels(structureId), enabled: !!structureId });
  const infosQuery = useQuery({ queryKey: ['competences', structureId, 'bulletin-infos'], queryFn: () => api.getBulletinStructureInfos(structureId), enabled: !!structureId });
  const preferenceQuery = useQuery({ queryKey: ['competences', 'preference-competences'], queryFn: api.getCompetencesPreference, staleTime: Infinity });
  const [modelId, setModelId] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);
  const queryClient = useQueryClient();

  // Options mémorisées, puis nom du chef d'établissement enregistré pour l'établissement.
  useEffect(() => {
    if (!preferenceQuery.data) return;
    const saved = (preferenceQuery.data.printBulletin as PrintOptions | undefined) ?? {};
    setPrint((p) => ({ ...saved, ...p, nameCE: saved.nameCE ?? infosQuery.data?.nameAndBrad?.name ?? p.nameCE }));
    const chosen = preferenceQuery.data.idModelBulletinSelected as { _id?: string } | undefined;
    if (chosen?._id) setModelId(chosen._id);
  }, [preferenceQuery.data, infosQuery.data]);
  useEffect(() => {
    setMention(t('conseil.avis.mention'));
  }, [t]);
  useEffect(() => {
    if (periodeType !== null) setOrientation(t(orientationDefaultKey(periodeType)));
  }, [periodeType, t]);

  if (structuresLoading || !rightsLoaded) return <LoadingScreen position={false} />;
  if (structures.length === 0) return <Alert type="info">{t('competences.react.no.structure')}</Alert>;
  if (data.isLoading || !viewer) return <LoadingScreen position={false} />;

  const selectedStudents = students.filter((s) => !unselected.has(`${s.idClasse}|${s.id}`) && periode?.classes.includes(s.idClasse));
  const flag = (k: string) => print[k] === true;
  const set = (patch: PrintOptions) => setPrint((p) => ({ ...p, ...patch }));
  const toggleClasse = (id: string) =>
    setSelectedClasses((s) => {
      const next = new Set(s);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  const nameOf = (s: Student) => `${s.displayName ?? `${s.lastName ?? ''} ${s.firstName ?? ''}`.trim()} (${s.classeName})`;

  const send = async () => {
    setConfirmDuplicate(false);
    setBusy(true);
    setMessage(null);
    const conflicts: api.BulletinConflict[] = [];
    const done: string[] = [];
    try {
      const other = data.enseignants.find((e) => e.id === print.otherTeacherId);
      for (const classe of chosen) {
        const ids = selectedStudents.filter((s) => s.idClasse === classe.id).map((s) => s.id);
        if (ids.length === 0 || !periode) continue;
        // Bilan par domaine : une image par élève, dessinée ici puis déposée sur le serveur.
        let graphImages: Record<string, string> | undefined;
        if (print.showBilanPerDomaines === true && print.simple !== true) {
          const levels = levelsForCycle((await api.getMaitriseLevels(structureId)) ?? [], classe.id_cycle);
          graphImages = {};
          for (const eleveId of ids) {
            const rows = graphRows(await api.getGraphData('domaine', structureId, classe, eleveId, periode.id_type));
            const image = drawDomaineChart(rows, levels, {
              withLevelsStudent: print.withLevelsStudent === true,
              withLevelsClass: print.withLevelsClass === true,
              labels: { student: t('level.student'), classe: t('level.class'), axis: t('level.items') },
            });
            graphImages[eleveId] = await api.uploadGraphImage(image);
          }
        }
        const result = await api.generateBulletins(
          bulletinBody(print, {
            structureId,
            classeId: classe.id,
            classeName: classe.name,
            periode,
            studentIds: ids,
            mentionOpinion: mention,
            orientationOpinion: orientation,
            otherTeacherName: other ? ` : ${other.displayName}` : '',
            images: { imgStructure: infosQuery.data?.imgStructure?.path, imgSignature: infosQuery.data?.nameAndBrad?.path },
            graphImages,
          }),
        );
        if ('conflict' in result) {
          conflicts.push(...result.conflict);
          continue;
        }
        const link = document.createElement('a');
        link.href = URL.createObjectURL(result.blob);
        link.download = result.filename;
        document.body.appendChild(link);
        link.click();
        setTimeout(() => {
          document.body.removeChild(link);
          URL.revokeObjectURL(link.href);
        }, 100);
        done.push(classe.name);
      }
      setConflictDetails(conflicts);
      if (conflicts.length > 0) setMessage({ type: 'warning', text: `${t('competences.react.bulletins.conflict')} ${conflicts.map((c) => c.nom).join(', ')}` });
      else setMessage({ type: 'success', text: `${done.join(', ')} : ${t('evaluations.export.bulletin.success')}` });
    } catch {
      setMessage({ type: 'danger', text: t('competences.react.bulletins.error') });
    } finally {
      setBusy(false);
    }
  };

  /**
   * Envoie par e-mail, classe par classe, le dernier bulletin généré de chaque élève choisi. Un échec
   * en cours de route n'efface pas ce qui est déjà parti : le compte rendu porte sur les envois faits.
   */
  const sendByMail = async () => {
    if (!periode) return;
    setConfirmMail(false);
    setMailBusy(true);
    setMailResult(null);
    setMessage(null);
    const reports: BulletinMailReport[] = [];
    const names = new Map(selectedStudents.map((s) => [s.id, nameOf(s)]));
    try {
      const periodLabel = periodeLabel({ id: periode.id_type, type: periode.type, ordre: periode.ordre });
      for (const classe of chosen) {
        const ids = selectedStudents.filter((s) => s.idClasse === classe.id).map((s) => s.id);
        for (const chunk of mailChunks(ids)) {
          reports.push(await api.sendBulletinsByMail({ idStructure: structureId, idClasse: classe.id, idPeriode: periode.id_type, periodLabel, idStudents: chunk }));
        }
      }
    } catch {
      setMessage({ type: 'danger', text: t('competences.react.bulletins.mail.error') });
    } finally {
      setMailResult(summarizeMailReports(reports, (id) => names.get(id) ?? id));
      setMailBusy(false);
    }
  };

  const generate = async () => {
    if (!periode || selectedStudents.length === 0) {
      setMessage({ type: 'warning', text: t('evaluations.choose.student.for.periode') });
      return;
    }
    // Mémorisation des options, comme l'AngularJS, dans la préférence partagée.
    const preference = preferenceQuery.data ?? {};
    void api.setCompetencesPreference({ ...preference, printBulletin: print, ...(modelId ? { idModelBulletinSelected: { _id: modelId } } : {}) });
    try {
      setBusy(true);
      const exists = await api.bulletinsExist(
        selectedStudents.map((s) => ({ id: s.id, idClasse: s.idClasse })),
        periode.id_type,
        structureId,
      );
      setBusy(false);
      if (exists) {
        setConfirmDuplicate(true);
        return;
      }
    } catch {
      setBusy(false);
      setMessage({ type: 'danger', text: t('evaluations.export.bulletin.error.check.bulletins') });
      return;
    }
    await send();
  };

  const checkbox = ([key, label]: readonly [string, string]) => (
    <div key={key} className="col-12 col-md-4 form-check">
      <input id={`bulletin-${key}`} type="checkbox" className="form-check-input" checked={flag(key)} onChange={(e) => set({ [key]: e.target.checked })} />
      <label htmlFor={`bulletin-${key}`} className="form-check-label">
        {t(label)}
      </label>
    </div>
  );

  return (
    <div className="d-flex flex-column gap-16">
      <h1 className="h3 mb-0">{t('evaluations.generate.bulletin')}</h1>
      {message && (
        <Alert type={message.type} isDismissible onClose={() => setMessage(null)}>
          {message.text}
          {message.type === 'warning' && conflictDetails.length > 0 && (
            <Button color="tertiary" variant="outline" className="ms-12" onClick={() => setShowConflicts(true)} data-conflict-details>
              {t('show.details')}
            </Button>
          )}
        </Alert>
      )}

      <section className="card p-16 d-flex flex-column gap-12">
        <h2 className="h6 mb-0">{t('viescolaire.utils.criterion')}</h2>
        <fieldset>
          <legend className="h6">{t('viescolaire.utils.class')}</legend>
          <div className="d-flex flex-wrap gap-8">
            {classes.map((c) => (
              <Button
                key={c.id}
                type="button"
                size="sm"
                color="primary"
                variant={selectedClasses.has(c.id) ? 'filled' : 'outline'}
                aria-pressed={selectedClasses.has(c.id)}
                onClick={() => toggleClasse(c.id)}
              >
                {c.name}
              </Button>
            ))}
            {classes.length === 0 && <span className="text-muted">{t('competences.react.bulletins.no.classe')}</span>}
          </div>
        </fieldset>
        <div className="col-12 col-md-4">
          <label htmlFor={periodeId} className="form-label">
            {t('viescolaire.utils.periode')}
          </label>
          <select
            id={periodeId}
            className="form-select"
            value={periodeType ?? ''}
            disabled={periodes.length === 0}
            onChange={(e) => setPeriodeType(e.target.value === '' ? null : Number(e.target.value))}
          >
            <option value="">—</option>
            {periodes.map((p) => (
              <option key={p.id_type} value={p.id_type}>
                {periodeLabel({ id: p.id_type, type: p.type, ordre: p.ordre, libelle: p.libelle })}
              </option>
            ))}
          </select>
        </div>
        {loadingClasses && <LoadingScreen position={false} />}
        {periode && (
          <fieldset>
            <legend className="h6">
              {t('viescolaire.utils.student')} ({selectedStudents.length})
            </legend>
            <div className="d-flex flex-wrap gap-8">
              {students
                .filter((s) => periode.classes.includes(s.idClasse))
                .map((s) => {
                  const key = `${s.idClasse}|${s.id}`;
                  const on = !unselected.has(key);
                  return (
                    <div key={key} className="form-check">
                      <input
                        id={`bulletin-eleve-${key}`}
                        type="checkbox"
                        className="form-check-input"
                        checked={on}
                        onChange={() =>
                          setUnselected((u) => {
                            const next = new Set(u);
                            if (on) next.add(key);
                            else next.delete(key);
                            return next;
                          })
                        }
                      />
                      <label htmlFor={`bulletin-eleve-${key}`} className="form-check-label small">
                        {nameOf(s)}
                      </label>
                    </div>
                  );
                })}
            </div>
          </fieldset>
        )}
      </section>

      <section className="card p-16 d-flex flex-column gap-12">
        <h2 className="h6 mb-0">{t('viescolaire.utils.options')}</h2>
        {/* Le serveur refuse tout profil autre que Personnel (AdministratorPersonnelRight) : un enseignant porteur du droit voit le réglage en lecture seule. */}
        <AverageRoundingOption canEdit={!!viewer?.isAdmin && !!viewer?.isPersEducNat} />
        <FamilyArchivedBulletinsOption canEdit={!!viewer?.isAdmin && !!viewer?.isPersEducNat} />
        <ReportModels
          selectedId={modelId}
          print={print}
          texts={{ mentionClass: mention, orientationOpinion: orientation }}
          onSelect={(model) => {
            setModelId(model?._id ?? null);
            if (model && model.preferencesCheckbox.length + Object.keys(model.preferencesText ?? {}).length > 0) {
              const applied = applyModel(print, model);
              setPrint(applied);
              if (typeof applied.mentionClass === 'string' && applied.mentionClass) setMention(applied.mentionClass);
              if (typeof applied.orientationOpinion === 'string' && applied.orientationOpinion) setOrientation(applied.orientationOpinion);
            }
            const preference = preferenceQuery.data ?? {};
            void api.setCompetencesPreference({ ...preference, printBulletin: print, idModelBulletinSelected: model ? { _id: model._id } : null });
          }}
        />
        <fieldset>
          <legend className="h6">{t('evaluations.page.one')}</legend>
          <div className="row g-8">{BULLETIN_OPTIONS.page1.map(checkbox)}</div>
          <div className="row g-8 mt-4">
            {checkbox(['showBilanPerDomaines', 'show.bilan.per.domaines'] as const)}
            {flag('showBilanPerDomaines') && (
              <>
                {checkbox(['withLevelsStudent', 'show.with.level.student'] as const)}
                {checkbox(['withLevelsClass', 'show.with.level.class'] as const)}
              </>
            )}
          </div>
        </fieldset>
        <div className="row g-8">
          <div className="col-12 col-md-4 form-check">
            <input id="bulletin-other" type="checkbox" className="form-check-input" checked={flag('addOtherTeacher')} onChange={(e) => set({ addOtherTeacher: e.target.checked })} />
            <label htmlFor="bulletin-other" className="form-check-label">
              {t('evaluations.export.bulletin.add.function')}
            </label>
          </div>
          {flag('addOtherTeacher') && (
            <>
              <div className="col-12 col-md-4">
                <input
                  type="text"
                  className="form-control"
                  aria-label={t('evaluations.export.bulletin.add.function')}
                  value={print.functionOtherTeacher ?? ''}
                  onChange={(e) => set({ functionOtherTeacher: e.target.value })}
                />
              </div>
              <div className="col-12 col-md-4">
                <select
                  className="form-select"
                  aria-label={t('viescolaire.utils.teacher')}
                  value={print.otherTeacherId ?? ''}
                  onChange={(e) => set({ otherTeacherId: e.target.value })}
                >
                  <option value="">—</option>
                  {data.enseignants.map((e) => (
                    <option key={e.id} value={e.id}>
                      {e.displayName}
                    </option>
                  ))}
                </select>
              </div>
            </>
          )}
        </div>
        <fieldset>
          <legend className="h6">{t('evaluations.page.two')}</legend>
          <div className="row g-8">{BULLETIN_OPTIONS.page2.map(checkbox)}</div>
        </fieldset>
        <fieldset>
          <legend className="h6">{t('viescolaire.utils.parameter')}</legend>
          <div className="row g-8">{BULLETIN_OPTIONS.parametres.map(checkbox)}</div>
          <div className="row g-8 mt-4">
            <div className="col-12 col-md-6">
              <label htmlFor="bulletin-name-ce" className="form-label">
                {t('evaluations.export.bulletin.nameCE')}
              </label>
              <input
                id="bulletin-name-ce"
                type="text"
                className="form-control"
                value={print.nameCE ?? ''}
                onChange={(e) => set({ nameCE: e.target.value })}
                onBlur={() => void api.saveBulletinCE(structureId, print.nameCE ?? '', infosQuery.data?.nameAndBrad?.path)}
              />
            </div>
            {(
              [
                ['logo', 'evaluations.add.file.structure', infosQuery.data?.imgStructure?.path],
                ['signature', 'evaluations.add.file.signature', infosQuery.data?.nameAndBrad?.path],
              ] as const
            ).map(([kind, label, path]) => (
              <div key={kind} className="col-12 col-md-6">
                <label htmlFor={`bulletin-${kind}`} className="form-label">
                  {t(label)}
                </label>
                <div className="d-flex align-items-center gap-8">
                  {path && !path.includes('image-default') && <img src={path} alt="" style={{ maxHeight: 40, maxWidth: 80 }} />}
                  <input
                    id={`bulletin-${kind}`}
                    type="file"
                    accept="image/*"
                    className="form-control"
                    disabled={uploading}
                    onChange={async (e) => {
                      const file = e.target.files?.[0];
                      if (!file) return;
                      setUploading(true);
                      try {
                        const uploaded = await api.uploadWorkspaceImage(file);
                        if (kind === 'logo') await api.saveBulletinLogo(structureId, uploaded);
                        else await api.saveBulletinCE(structureId, print.nameCE ?? '', uploaded);
                        await queryClient.invalidateQueries({ queryKey: ['competences', structureId, 'bulletin-infos'] });
                      } catch {
                        setMessage({ type: 'danger', text: t('competences.react.saisie.save.error') });
                      } finally {
                        setUploading(false);
                      }
                    }}
                  />
                </div>
                {kind === 'signature' && <div className="small text-muted">{t('evaluations.export.bulletin.legendSignature')}</div>}
              </div>
            ))}
            <div className="col-12 col-md-6">
              <div className="form-check mt-24">
                <input id="bulletin-use-model" type="checkbox" className="form-check-input" checked={flag('useModel')} onChange={(e) => set({ useModel: e.target.checked })} />
                <label htmlFor="bulletin-use-model" className="form-check-label">
                  {t('evaluations.use.model.libelle')}
                </label>
              </div>
              {flag('useModel') && (
                <select
                  className="form-select mt-4"
                  aria-label={t('evaluations.choose.model')}
                  value={print.idModel ?? ''}
                  onChange={(e) => set({ idModel: e.target.value === '' ? undefined : Number(e.target.value) })}
                >
                  <option value="">—</option>
                  {(modelsQuery.data ?? [])
                    .filter((m) => m.id !== undefined)
                    .map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.title}
                      </option>
                    ))}
                </select>
              )}
            </div>
          </div>
        </fieldset>
        <fieldset>
          <legend className="h6">{t('viescolaire.utils.edit_wording')}</legend>
          <div className="row g-8">
            <div className="col-12 col-md-6">
              <label htmlFor="bulletin-mention" className="form-label">
                {t('competences.react.bulletins.mention')}
              </label>
              <input id="bulletin-mention" type="text" className="form-control" value={mention} onChange={(e) => setMention(e.target.value)} />
            </div>
            <div className="col-12 col-md-6">
              <label htmlFor="bulletin-orientation" className="form-label">
                {t('competences.react.bulletins.orientation')}
              </label>
              <input id="bulletin-orientation" type="text" className="form-control" value={orientation} onChange={(e) => setOrientation(e.target.value)} />
            </div>
          </div>
        </fieldset>
        <div className="d-flex justify-content-end">
          <Button color="primary" variant="filled" isLoading={busy} disabled={!periode || selectedStudents.length === 0} onClick={generate}>
            {t('evaluation.lsu.export.button')}
          </Button>
        </div>
      </section>

      {rights.sendBulletinsMail && (
        <section className="card p-16 d-flex flex-column gap-12" data-bulletin-mail>
          <h2 className="h6 mb-0">{t('competences.react.bulletins.mail.title')}</h2>
          <p className="mb-0 text-muted">{t('competences.react.bulletins.mail.hint')}</p>
          {mailResult && (
            <div className="d-flex flex-column gap-8" data-bulletin-mail-result>
              {mailResult.disabled && <Alert type="warning">{t('competences.react.bulletins.mail.disabled')}</Alert>}
              {mailResult.messages > 0 && (
                <Alert type="success">{t('competences.react.bulletins.mail.sent', { messages: mailResult.messages, students: mailResult.students })}</Alert>
              )}
              {mailResult.withoutContact.length > 0 && (
                <Alert type="warning">{t('competences.react.bulletins.mail.without.contact', { names: mailResult.withoutContact.join(', ') })}</Alert>
              )}
              {mailResult.withoutBulletin.length > 0 && (
                <Alert type="warning">{t('competences.react.bulletins.mail.without.bulletin', { names: mailResult.withoutBulletin.join(', ') })}</Alert>
              )}
              {mailResult.notAddressed.length > 0 && (
                <Alert type="warning">
                  {t('competences.react.bulletins.mail.not.addressed', { list: mailResult.notAddressed.map((f) => `${f.name} (${f.recipient})`).join(', ') })}
                </Alert>
              )}
              {mailResult.failed.length > 0 && (
                <Alert type="danger">
                  {t('competences.react.bulletins.mail.failed', { list: mailResult.failed.map((f) => `${f.name} (${f.recipient})`).join(', ') })}
                </Alert>
              )}
            </div>
          )}
          <div className="d-flex justify-content-end">
            <Button color="primary" variant="outline" isLoading={mailBusy} disabled={!periode || selectedStudents.length === 0} onClick={() => setConfirmMail(true)}>
              {t('competences.react.bulletins.mail.button')}
            </Button>
          </div>
        </section>
      )}

      {confirmMail && (
        <Modal id="bulletin-mail-confirm" isOpen onModalClose={() => setConfirmMail(false)} size="sm">
          <Modal.Header onModalClose={() => setConfirmMail(false)}>{t('competences.react.bulletins.mail.confirm.title')}</Modal.Header>
          <Modal.Body>
            <p className="mb-0">{t('competences.react.bulletins.mail.confirm.text', { total: selectedStudents.length })}</p>
          </Modal.Body>
          <Modal.Footer>
            <Button color="tertiary" variant="ghost" onClick={() => setConfirmMail(false)}>
              {t('competences.react.cancel')}
            </Button>
            <Button color="primary" variant="filled" onClick={sendByMail}>
              {t('competences.react.bulletins.mail.confirm.ok')}
            </Button>
          </Modal.Footer>
        </Modal>
      )}

      {showConflicts && (
        <Modal id="bulletin-conflicts" isOpen onModalClose={() => setShowConflicts(false)} size="md">
          <Modal.Header onModalClose={() => setShowConflicts(false)}>{t('evaluations.coefficient.conflict.list')}</Modal.Header>
          <Modal.Body>
            <p>{t('evaluations.coefficient.conflict.info')}</p>
            {conflictDetails.map((c) => (
              <section key={c.idEleve} className="mb-16" data-conflict-student>
                <h3 className="h6 mb-0">{c.nom}</h3>
                <p className="text-muted">{c.classe}</p>
                <table className="table">
                  <thead>
                    <tr>
                      <th>{t('viescolaire.utils.subject')}</th>
                      <th className="text-center">{t('evaluations.test.coefficient')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {c.subjects.map((sub, i) => (
                      <tr key={`${sub.libelle}-${i}`}>
                        <td>
                          <strong>{sub.libelle}</strong>
                          {sub.teachers.map((name) => (
                            <div key={name}>{name}</div>
                          ))}
                        </td>
                        <td className="text-center">{sub.coefficient}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            ))}
          </Modal.Body>
          <Modal.Footer>
            <Button color="primary" variant="filled" onClick={() => setShowConflicts(false)}>
              {t('competences.react.close')}
            </Button>
          </Modal.Footer>
        </Modal>
      )}

      {confirmDuplicate && (
        <Modal id="bulletin-duplicate" isOpen onModalClose={() => setConfirmDuplicate(false)} size="sm">
          <Modal.Header onModalClose={() => setConfirmDuplicate(false)}>{t('bulletinAlert.title')}</Modal.Header>
          <Modal.Body>
            <p className="mb-0">{t('bulletinAlert.text')}</p>
          </Modal.Body>
          <Modal.Footer>
            <Button color="tertiary" variant="ghost" onClick={() => setConfirmDuplicate(false)}>
              {t('competences.react.cancel')}
            </Button>
            <Button color="primary" variant="filled" onClick={send}>
              {t('evaluations.devoir.confirmation')}
            </Button>
          </Modal.Footer>
        </Modal>
      )}
    </div>
  );
}

export default Bulletins;
