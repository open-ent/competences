import { Alert, LoadingScreen } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { FormEvent, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { sortClasses } from '../rules';
import { useStructure } from '../structure';
import { CampaignInput, emptyCampaign, isValidCampaign, schoolYearLabel, WishCampaign } from '../voeux';

const K = 'competences.react.voeux.';

/** Vœux d'orientation, côté direction : orientations proposées et campagnes de saisie. */
export function Voeux() {
  const { t } = useTranslation(['competences']);
  const { structureId } = useStructure();
  if (!structureId) return <LoadingScreen position={false} />;
  return (
    <div className="d-flex flex-column gap-24">
      <div>
        <h1>{t(`${K}title`)}</h1>
        <p>{t(`${K}intro`)}</p>
      </div>
      {/* La clé vide les saisies en cours quand on change d'établissement. */}
      <Options key={`o-${structureId}`} structureId={structureId} />
      <Campaigns key={`c-${structureId}`} structureId={structureId} />
    </div>
  );
}

function Options({ structureId }: { structureId: string }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const key = ['competences', structureId, 'wish-options'];
  const query = useQuery({ queryKey: key, queryFn: () => api.getWishOptions(structureId) });
  const [libelle, setLibelle] = useState('');
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);

  const run = async (action: () => Promise<unknown>, done?: () => void) => {
    setSaving(true);
    setFailed(false);
    try {
      await action();
      done?.();
    } catch {
      setFailed(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
      setSaving(false);
    }
  };
  const add = (e: FormEvent) => {
    e.preventDefault();
    void run(() => api.addWishOption(structureId, libelle), () => setLibelle(''));
  };

  return (
    <section data-wish-options>
      <h2 className="h4">{t(`${K}options.title`)}</h2>
      <p className="form-text">{t(`${K}options.hint`)}</p>
      {query.isError && <Alert type="danger">{t(`${K}read.error`)}</Alert>}
      {failed && <Alert type="danger">{t(`${K}options.duplicate`)}</Alert>}
      <ul className="list-unstyled d-flex flex-column gap-4">
        {(query.data ?? []).map((option) => (
          <li key={option.id} className="form-check">
            <input
              id={`wish-option-${option.id}`}
              type="checkbox"
              className="form-check-input"
              checked={option.actif}
              disabled={saving}
              onChange={(e) => void run(() => api.setWishOption(structureId, option.id, e.target.checked))}
            />
            <label htmlFor={`wish-option-${option.id}`} className="form-check-label">{option.libelle}</label>
          </li>
        ))}
      </ul>
      <form className="d-flex flex-wrap gap-8 align-items-end" onSubmit={add}>
        <div>
          <label htmlFor="wish-option-new" className="form-label fw-bold">{t(`${K}options.new`)}</label>
          <input id="wish-option-new" className="form-control" maxLength={120} value={libelle} onChange={(e) => setLibelle(e.target.value)} />
        </div>
        <button type="submit" className="btn btn-primary" disabled={saving || !libelle.trim()}>{t(`${K}options.add`)}</button>
      </form>
    </section>
  );
}

function Campaigns({ structureId }: { structureId: string }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const key = ['competences', structureId, 'wish-campaigns'];
  const query = useQuery({ queryKey: key, queryFn: () => api.getWishCampaigns(structureId) });
  const classesQuery = useQuery({ queryKey: ['competences', structureId, 'wish-classes'], queryFn: () => api.getClasses(structureId) });
  // Classes seulement (type 0), pas les groupes.
  const classes = sortClasses((classesQuery.data ?? []).filter((c) => c.type_groupe === 0).map((c) => ({ ...c, services: null })));
  const [form, setForm] = useState<CampaignInput>(emptyCampaign);
  const [editing, setEditing] = useState<number | undefined>(undefined);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState('');

  const reset = () => {
    setForm(emptyCampaign);
    setEditing(undefined);
  };
  const run = async (action: () => Promise<unknown>) => {
    setSaving(true);
    setFailed(false);
    try {
      await action();
      reset();
    } catch {
      setFailed(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
      setSaving(false);
    }
  };
  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (isValidCampaign(form)) void run(() => api.saveWishCampaign(structureId, { ...form, libelle: form.libelle.trim() }, editing));
  };
  const edit = ({ id, libelle, id_classes, date_ouverture, date_fermeture, nb_voeux }: WishCampaign) => {
    setEditing(id);
    setForm({ libelle, id_classes, date_ouverture, date_fermeture, nb_voeux });
  };
  const remove = (campaign: WishCampaign) => {
    if (window.confirm(t(`${K}delete.confirm`, { name: campaign.libelle }))) void run(() => api.deleteWishCampaign(structureId, campaign.id));
  };
  const notify = async (campaign: WishCampaign) => {
    setFailed(false);
    setNotice('');
    try {
      const sent = await api.notifyWishCampaign(structureId, campaign.id);
      setNotice(t(`${K}notified`, { count: sent?.destinataires ?? 0 }));
    } catch {
      setNotice(t(`${K}notify.closed`));
    }
  };
  const toggle = (id: string, checked: boolean) =>
    setForm((f) => ({ ...f, id_classes: checked ? [...f.id_classes, id] : f.id_classes.filter((c) => c !== id) }));
  const className = (id: string) => classes.find((c) => c.id === id)?.name ?? id;
  const date = (iso: string) => iso.split('-').reverse().join('/');

  return (
    <section data-wish-campaigns>
      <h2 className="h4">{t(`${K}campaigns.title`)}</h2>
      <p className="form-text">{t(`${K}campaigns.hint`)}</p>
      {(query.isError || classesQuery.isError) && <Alert type="danger">{t(`${K}read.error`)}</Alert>}
      {failed && <Alert type="danger">{t(`${K}save.error`)}</Alert>}
      {notice && <Alert type="info">{notice}</Alert>}
      <p className="form-text">{t(`${K}notify.hint`)}</p>
      {query.data?.length === 0 && <p>{t(`${K}campaigns.empty`)}</p>}
      <ul className="list-unstyled d-flex flex-column gap-8">
        {(query.data ?? []).map((campaign) => (
          <li key={campaign.id} className="card p-12" data-wish-campaign>
            <strong>{campaign.libelle}</strong>
            <span>
              {t(`${K}year`, { year: schoolYearLabel(campaign.id_annee) })} · {date(campaign.date_ouverture)} – {date(campaign.date_fermeture)} ·{' '}
              {t(`${K}count`)} : {campaign.nb_voeux}
            </span>
            <span>{campaign.id_classes.map(className).sort().join(', ')}</span>
            <div className="d-flex gap-8 mt-8">
              <button type="button" className="btn btn-primary btn-sm" disabled={saving} onClick={() => void notify(campaign)}>{t(`${K}notify`)}</button>
              <button type="button" className="btn btn-outline-primary btn-sm" disabled={saving} onClick={() => edit(campaign)}>{t(`${K}edit`)}</button>
              <button type="button" className="btn btn-outline-danger btn-sm" disabled={saving} onClick={() => remove(campaign)}>{t(`${K}delete`)}</button>
            </div>
          </li>
        ))}
      </ul>
      <form className="d-flex flex-column gap-16" onSubmit={submit}>
        <div>
          <label htmlFor="wish-label" className="form-label fw-bold">{t(`${K}label`)}</label>
          <input id="wish-label" className="form-control" maxLength={120} value={form.libelle} onChange={(e) => setForm({ ...form, libelle: e.target.value })} />
          <div className="form-text">{t(`${K}label.hint`)}</div>
        </div>
        <fieldset>
          <legend className="form-label fw-bold fs-6">{t(`${K}classes`)}</legend>
          <div className="d-flex flex-wrap gap-12">
            {classes.map((c) => (
              <label key={c.id} className="form-check">
                <input type="checkbox" className="form-check-input" checked={form.id_classes.includes(c.id)} onChange={(e) => toggle(c.id, e.target.checked)} />
                <span className="form-check-label">{c.name}</span>
              </label>
            ))}
          </div>
          <div className="form-text">{t(`${K}classes.hint`)}</div>
        </fieldset>
        <div>
          <div className="d-flex flex-wrap gap-16">
            {(['date_ouverture', 'date_fermeture'] as const).map((field) => (
              <div key={field}>
                <label htmlFor={`wish-${field}`} className="form-label fw-bold">{t(`${K}${field === 'date_ouverture' ? 'open' : 'close'}`)}</label>
                <input id={`wish-${field}`} type="date" className="form-control" value={form[field]} onChange={(e) => setForm({ ...form, [field]: e.target.value })} />
              </div>
            ))}
          </div>
          <div className="form-text">{t(`${K}dates.hint`)}</div>
        </div>
        <div>
          <label htmlFor="wish-count" className="form-label fw-bold">{t(`${K}count`)}</label>
          <input id="wish-count" type="number" min={1} max={10} className="form-control w-auto" value={form.nb_voeux || ''} onChange={(e) => setForm({ ...form, nb_voeux: Number(e.target.value) })} />
          <div className="form-text">{t(`${K}count.hint`)}</div>
        </div>
        {!isValidCampaign(form) && <div className="form-text">{t(`${K}incomplete`)}</div>}
        <div className="d-flex gap-8">
          <button type="submit" className="btn btn-primary" disabled={saving || !isValidCampaign(form)}>{t(`${K}${editing === undefined ? 'create' : 'update'}`)}</button>
          {editing !== undefined && <button type="button" className="btn btn-outline-primary" onClick={reset}>{t(`${K}cancel`)}</button>}
        </div>
      </form>
    </section>
  );
}
