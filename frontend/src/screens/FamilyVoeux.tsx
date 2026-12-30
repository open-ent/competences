import { Alert, LoadingScreen } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { useFamily } from '../familyContext';
import { FamilyCampaign, frenchDate, moveWish, WishInput } from '../voeux';

const K = 'competences.react.voeux.';

/** Vœux d'orientation de l'enfant choisi : le responsable saisit et classe, l'élève consulte. */
export function FamilyVoeux() {
  const { t } = useTranslation(['competences']);
  const { child, isParent, isLoading } = useFamily();
  const query = useQuery({
    queryKey: ['competences', 'family-wishes', child?.id],
    queryFn: () => api.getFamilyWishes(child!.id),
    enabled: !!child,
  });
  if (isLoading || query.isLoading) return <LoadingScreen position={false} />;
  return (
    <div className="d-flex flex-column gap-16">
      <h1>{t(`${K}title`)}{child ? ` — ${child.firstName}` : ''}</h1>
      <p>{t(isParent ? `${K}family.intro` : `${K}family.student`)}</p>
      {query.isError && <Alert type="danger">{t(`${K}read.error`)}</Alert>}
      {query.data?.length === 0 && <p>{t(`${K}family.none`)}</p>}
      {child && (query.data ?? []).map((campaign) => (
        <Campaign key={`${child.id}-${campaign.id}`} campaign={campaign} eleveId={child.id} canEdit={isParent && campaign.ouverte} />
      ))}
    </div>
  );
}

const toInput = (campaign: FamilyCampaign): WishInput[] =>
  campaign.voeux.map((v) => ({ id_option: v.id_option, commentaire: v.commentaire ?? '' }));

function Campaign({ campaign, eleveId, canEdit }: { campaign: FamilyCampaign; eleveId: string; canEdit: boolean }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const [list, setList] = useState<WishInput[]>(() => toInput(campaign));
  const [state, setState] = useState<'idle' | 'saving' | 'saved' | 'error'>('idle');
  const label = (id: number) => campaign.orientations.find((o) => o.id === id)?.libelle ?? '';
  const available = campaign.orientations.filter((o) => o.actif && !list.some((w) => w.id_option === o.id));
  const change = (next: WishInput[]) => {
    setList(next);
    setState('idle');
  };
  const save = async () => {
    setState('saving');
    try {
      await api.saveFamilyWishes(eleveId, campaign.id, list);
      setState('saved');
    } catch {
      setState('error');
    }
    await queryClient.invalidateQueries({ queryKey: ['competences', 'family-wishes', eleveId] });
  };

  return (
    <section className="card p-12" data-family-campaign={campaign.id}>
      <h2 className="h4">{campaign.libelle}</h2>
      <p className="form-text">
        {t(`${K}family.period`, { start: frenchDate(campaign.date_ouverture), end: frenchDate(campaign.date_fermeture), count: campaign.nb_voeux })}
        {!campaign.ouverte && ` · ${t(`${K}family.closed`)}`}
      </p>
      {campaign.derniere_saisie && (
        <p className="form-text">{t(`${K}by`, { date: frenchDate(campaign.derniere_saisie.modifie), name: campaign.derniere_saisie.nom_auteur })}</p>
      )}
      {list.length === 0 && <p>{t(`${K}no.wish`)}</p>}
      <ol className="d-flex flex-column gap-8">
        {list.map((wish, index) => {
          const saved = campaign.voeux.find((v) => v.id_option === wish.id_option);
          return (
            <li key={wish.id_option} data-wish={wish.id_option}>
              <strong>{label(wish.id_option)}</strong>
              {canEdit ? (
                <div className="d-flex flex-wrap gap-8 mt-4">
                  <input className="form-control w-auto flex-grow-1" maxLength={500} placeholder={t(`${K}family.comment`)} aria-label={`${t(`${K}family.comment`)} — ${label(wish.id_option)}`} value={wish.commentaire} onChange={(e) => change(list.map((w, i) => (i === index ? { ...w, commentaire: e.target.value } : w)))} />
                  <button type="button" className="btn btn-outline-primary btn-sm" disabled={index === 0} onClick={() => change(moveWish(list, index, -1))}>{t(`${K}up`)}</button>
                  <button type="button" className="btn btn-outline-primary btn-sm" disabled={index === list.length - 1} onClick={() => change(moveWish(list, index, 1))}>{t(`${K}down`)}</button>
                  <button type="button" className="btn btn-outline-danger btn-sm" onClick={() => change(list.filter((_, i) => i !== index))}>{t(`${K}remove`)}</button>
                </div>
              ) : (
                wish.commentaire && <div className="form-text">{wish.commentaire}</div>
              )}
              {saved?.reponse && (
                <div data-wish-answer>
                  {t(`${K}reply`)} : {t(`${K}reply.${saved.reponse}`)}
                  {saved.reponse_commentaire ? ` — ${saved.reponse_commentaire}` : ''}
                </div>
              )}
            </li>
          );
        })}
      </ol>
      {canEdit && (
        <>
          {list.length < campaign.nb_voeux && available.length > 0 && (
            <select className="form-select w-auto mb-12" aria-label={t(`${K}family.add`)} value="" onChange={(e) => e.target.value && change([...list, { id_option: Number(e.target.value), commentaire: '' }])}>
              <option value="">{t(`${K}family.add`)}…</option>
              {available.map((o) => (
                <option key={o.id} value={o.id}>{o.libelle}</option>
              ))}
            </select>
          )}
          {state === 'saved' && <Alert type="success">{t(`${K}family.saved`)}</Alert>}
          {state === 'error' && <Alert type="danger">{t(`${K}family.error`)}</Alert>}
          <button type="button" className="btn btn-primary align-self-start" disabled={state === 'saving'} onClick={() => void save()}>{t(`${K}family.save`)}</button>
        </>
      )}
    </section>
  );
}
