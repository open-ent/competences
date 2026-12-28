import { Alert, Button, LoadingScreen } from '@open-ent/react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { corrigeFamilyFileUrl, corrigeFileUrl, corrigeState, formatSize, isTooLarge } from '../corrige';

/**
 * Corrigé d'une évaluation, dans le formulaire de modification : l'enseignant dépose un fichier, le publie (la classe et les
 * responsables l'ouvrent alors depuis la fiche de l'évaluation), le dépublie ou le supprime.
 */
export function CorrigeSection({ idDevoir }: { idDevoir: number }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const inputId = useId();
  const [error, setError] = useState<string | null>(null);
  const key = ['competences', 'devoir', idDevoir, 'corrige'];
  const query = useQuery({ queryKey: key, queryFn: () => api.getCorrige(idDevoir) });
  const refresh = () => queryClient.invalidateQueries({ queryKey: key });
  const fail = () => setError(t('competences.react.corrige.error'));

  const upload = useMutation({ mutationFn: (file: File) => api.uploadCorrige(idDevoir, file), onSuccess: () => { setError(null); void refresh(); }, onError: fail });
  const publish = useMutation({ mutationFn: (published: boolean) => api.setCorrigePublished(idDevoir, published), onSuccess: () => { setError(null); void refresh(); }, onError: fail });
  const remove = useMutation({ mutationFn: () => api.deleteCorrige(idDevoir), onSuccess: () => { setError(null); void refresh(); }, onError: fail });

  const corrige = query.data;
  const state = corrigeState(corrige);
  const busy = upload.isPending || publish.isPending || remove.isPending;

  return (
    <section className="card p-16 d-flex flex-column gap-8" data-corrige>
      <h2 className="h6 mb-0">{t('competences.react.corrige.title')}</h2>
      <p className="small text-muted mb-0">{t('competences.react.corrige.hint')}</p>
      {query.isLoading ? (
        <LoadingScreen position={false} />
      ) : query.isError ? (
        <Alert type="danger">{t('competences.react.loading.error')}</Alert>
      ) : (
        <>
          {state !== 'none' && corrige && (
            <div className="d-flex flex-column gap-4">
              <a href={corrigeFileUrl(idDevoir)} target="_blank" rel="noreferrer" data-corrige-link>
                {corrige.name} ({formatSize(corrige.size ?? 0)})
              </a>
              <span className="small" data-corrige-state={state}>
                {t(state === 'published' ? 'competences.react.corrige.state.published' : 'competences.react.corrige.state.draft')}
              </span>
            </div>
          )}
          <div className="d-flex flex-column gap-4">
            <label htmlFor={inputId} className="form-label fw-bold mb-0" style={{ fontSize: 15 }}>
              {t(state === 'none' ? 'competences.react.corrige.choose' : 'competences.react.corrige.replace')}
            </label>
            <input
              id={inputId}
              type="file"
              className="form-control"
              disabled={busy}
              onChange={(e) => {
                const file = e.target.files?.[0];
                e.target.value = '';
                if (!file) return;
                if (isTooLarge(file)) {
                  setError(t('competences.react.corrige.too.large', { name: file.name }));
                  return;
                }
                upload.mutate(file);
              }}
            />
          </div>
          {state !== 'none' && (
            <div className="d-flex flex-wrap gap-8">
              <Button type="button" size="sm" color="primary" disabled={busy} onClick={() => publish.mutate(state !== 'published')} data-corrige-toggle>
                {t(state === 'published' ? 'competences.react.corrige.unpublish' : 'competences.react.corrige.publish')}
              </Button>
              <Button type="button" size="sm" color="danger" variant="outline" disabled={busy} onClick={() => remove.mutate()} data-corrige-remove>
                {t('competences.react.corrige.remove')}
              </Button>
            </div>
          )}
        </>
      )}
      {error && <Alert type="danger">{error}</Alert>}
    </section>
  );
}

/** Corrigé publié, vu de l'élève ou du responsable dans la fiche de l'évaluation ; rien n'est affiché sans corrigé publié. */
export function FamilyCorrige({ idDevoir, idEleve }: { idDevoir: number; idEleve: string }) {
  const { t } = useTranslation(['competences']);
  const query = useQuery({
    queryKey: ['competences', 'famille', idEleve, 'corrige', idDevoir],
    queryFn: () => api.getCorrigeEleve(idDevoir, idEleve),
  });
  if (!query.data) return null;
  return (
    <section className="card p-16" data-corrige-famille>
      <h2 className="h5">{t('competences.react.corrige.family.title')}</h2>
      <a href={corrigeFamilyFileUrl(idDevoir, idEleve)} target="_blank" rel="noreferrer">
        {query.data.name} ({formatSize(query.data.size)})
      </a>
    </section>
  );
}
