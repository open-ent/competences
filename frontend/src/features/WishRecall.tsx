import { useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { useStructure } from '../structure';

const K = 'competences.react.voeux.';

/** Rappel des vœux de l'élève au conseil de classe. Rien n'est affiché sans vœux, ou si la classe n'est pas accessible. */
export function WishRecall({ classeId, eleveId }: { classeId: string; eleveId: string }) {
  const { t } = useTranslation(['competences']);
  const { structureId } = useStructure();
  const campaigns = useQuery({
    queryKey: ['competences', structureId, 'class-wish-campaigns', classeId],
    queryFn: () => api.getClassWishCampaigns(structureId, classeId),
    retry: false,
  });
  const campaign = campaigns.data?.[0];
  const wishes = useQuery({
    queryKey: ['competences', structureId, 'class-wishes', classeId, campaign?.id],
    queryFn: () => api.getClassWishes(structureId, classeId, campaign!.id),
    enabled: !!campaign,
    retry: false,
  });
  const list = wishes.data?.find((s) => s.id === eleveId)?.voeux ?? [];
  if (list.length === 0) return null;
  return (
    <aside className="card p-12" data-wish-recall>
      <strong>{t(`${K}recall`)} — {campaign?.libelle}</strong>
      <ol className="mb-0">
        {list.map((wish) => (
          <li key={wish.id_option}>
            {wish.libelle}
            {wish.reponse ? ` — ${t(`${K}reply.${wish.reponse}`)}` : ''}
          </li>
        ))}
      </ol>
    </aside>
  );
}
