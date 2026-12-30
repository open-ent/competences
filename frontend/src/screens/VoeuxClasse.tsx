import { Alert, LoadingScreen } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { ClasseSelect } from '../features/Filters';
import { useStructure } from '../structure';
import { frenchDate, REPLIES, Reply, Wish } from '../voeux';

const K = 'competences.react.voeux.';

/** Vœux des élèves d'une classe : réponses de l'établissement et publication aux familles. */
export function VoeuxClasse() {
  const { t } = useTranslation(['competences']);
  const { structureId } = useStructure();
  if (!structureId) return <LoadingScreen position={false} />;
  return (
    <div className="d-flex flex-column gap-16">
      <h1>{t(`${K}class.title`)}</h1>
      <p>{t(`${K}class.hint`)}</p>
      <ClassView key={structureId} structureId={structureId} />
    </div>
  );
}

function ClassView({ structureId }: { structureId: string }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const [classeId, setClasseId] = useState<string | null>(null);
  const [campaignId, setCampaignId] = useState<number | null>(null);
  const [notice, setNotice] = useState('');
  const [failed, setFailed] = useState(false);
  const classes = useQuery({ queryKey: ['competences', structureId, 'wish-classes'], queryFn: () => api.getClasses(structureId) });
  const campaigns = useQuery({
    queryKey: ['competences', structureId, 'class-wish-campaigns', classeId],
    queryFn: () => api.getClassWishCampaigns(structureId, classeId!),
    enabled: !!classeId,
    retry: false,
  });
  const campaign = campaigns.data?.find((c) => c.id === campaignId) ?? campaigns.data?.[0];
  const key = ['competences', structureId, 'class-wishes', classeId, campaign?.id];
  const students = useQuery({ queryKey: key, queryFn: () => api.getClassWishes(structureId, classeId!, campaign!.id), enabled: !!classeId && !!campaign });

  const run = async (action: () => Promise<unknown>) => {
    setFailed(false);
    setNotice('');
    try {
      await action();
    } catch {
      setFailed(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
    }
  };
  const publish = () =>
    run(async () => {
      const done = await api.publishWishReplies(structureId, classeId!, campaign!.id);
      setNotice(t(`${K}published.count`, { count: done?.publies ?? 0 }));
    });
  const rows = students.data ?? [];

  return (
    <>
      <ClasseSelect
        classes={(classes.data ?? []).filter((c) => c.type_groupe === 0).map((c) => ({ ...c, services: null }))}
        label={t('viescolaire.utils.class', { ns: 'viescolaire', defaultValue: 'Classe' })}
        emptyLabel={t(`${K}class.choose`)}
        value={classeId}
        onChange={(id) => {
          setClasseId(id);
          setCampaignId(null);
          setNotice('');
        }}
      />
      {campaigns.isError && <Alert type="info">{t(`${K}class.refused`)}</Alert>}
      {campaigns.data?.length === 0 && <p>{t(`${K}class.none`)}</p>}
      {campaign && (
        <div>
          <label htmlFor="wish-campaign" className="form-label">{t(`${K}campaign`)}</label>
          <select id="wish-campaign" className="form-select" value={campaign.id} onChange={(e) => setCampaignId(Number(e.target.value))}>
            {(campaigns.data ?? []).map((c) => (
              <option key={c.id} value={c.id}>{c.libelle}</option>
            ))}
          </select>
        </div>
      )}
      {(students.isError || failed) && <Alert type="danger">{t(students.isError ? `${K}read.error` : `${K}save.error`)}</Alert>}
      {notice && <Alert type="success">{notice}</Alert>}
      {campaign && students.data && (
        <>
          <p>{t(`${K}class.count`, { count: rows.filter((s) => s.voeux.length > 0).length, total: rows.length })}</p>
          {rows.map((student) => (
            <section key={student.id} className="card p-12" data-wish-student={student.id}>
              <h2 className="h5">{student.name}</h2>
              {student.voeux.length === 0 && <p className="mb-0">{t(`${K}no.wish`)}</p>}
              {student.derniere_saisie && (
                <div className="form-text">
                  {t(`${K}by`, { date: frenchDate(student.derniere_saisie.modifie), name: student.derniere_saisie.nom_auteur })}
                </div>
              )}
              {student.voeux.map((wish) => (
                <ReplyRow
                  key={wish.id_option}
                  wish={wish}
                  onSave={(reponse, commentaire) =>
                    run(() => api.replyToWish(structureId, classeId!, campaign.id, { idEleve: student.id, id_option: wish.id_option, reponse, commentaire }))
                  }
                />
              ))}
            </section>
          ))}
          <button type="button" className="btn btn-primary align-self-start" onClick={() => void publish()}>{t(`${K}publish`)}</button>
        </>
      )}
    </>
  );
}

function ReplyRow({ wish, onSave }: { wish: Wish; onSave: (reply: Reply | null, comment: string) => void }) {
  const { t } = useTranslation(['competences']);
  const [reply, setReply] = useState<Reply | ''>(wish.reponse ?? '');
  const [comment, setComment] = useState(wish.reponse_commentaire ?? '');
  const changed = reply !== (wish.reponse ?? '') || comment !== (wish.reponse_commentaire ?? '');
  return (
    <div className="d-flex flex-wrap gap-8 align-items-end mt-8" data-wish-reply={wish.id_option}>
      <div className="flex-grow-1">
        <strong>{wish.rang}. {wish.libelle}</strong>
        {wish.commentaire && <div className="form-text">{wish.commentaire}</div>}
        {wish.publie && wish.reponse && <span className="badge text-bg-success">{t(`${K}published`)}</span>}
      </div>
      <select className="form-select w-auto" aria-label={`${t(`${K}reply`)} — ${wish.libelle}`} value={reply} onChange={(e) => setReply(e.target.value as Reply | '')}>
        <option value="">{t(`${K}reply.none`)}</option>
        {REPLIES.map((r) => (
          <option key={r} value={r}>{t(`${K}reply.${r}`)}</option>
        ))}
      </select>
      <input className="form-control w-auto" maxLength={500} placeholder={t(`${K}reply.comment`)} aria-label={`${t(`${K}reply.comment`)} — ${wish.libelle}`} value={comment} onChange={(e) => setComment(e.target.value)} />
      <button type="button" className="btn btn-outline-primary" disabled={!changed} onClick={() => onSave(reply || null, comment)}>{t(`${K}reply.save`)}</button>
    </div>
  );
}
