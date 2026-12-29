import { Alert } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { useStructure } from '../structure';

/**
 * Réglage d'établissement : ouvrir aux familles les bulletins des années précédentes. Fermé au départ, car l'archive ne
 * dit pas si un bulletin avait été publié. Modifiable par la direction seulement.
 */
export function FamilyArchivedBulletinsOption({ canEdit }: { canEdit: boolean }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const id = useId();
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(false);
  const key = ['competences', structureId, 'family-archived-bulletins'];
  const query = useQuery({ queryKey: key, queryFn: () => api.getFamilyArchivedBulletinsOption(structureId) });

  const change = async (enabled: boolean) => {
    setSaving(true);
    setError(false);
    try {
      await api.saveFamilyArchivedBulletinsOption(structureId, enabled);
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
      setSaving(false);
    }
  };

  return (
    <div className="d-flex flex-column gap-4" data-family-archived-bulletins>
      {(error || query.isError) && <Alert type="danger">{t(error ? 'competences.react.saisie.save.error' : 'competences.react.archived.bulletins.option.read.error')}</Alert>}
      <div className="form-check">
        <input
          id={id}
          type="checkbox"
          className="form-check-input"
          checked={query.data === true}
          disabled={!canEdit || saving || query.data === undefined}
          onChange={(e) => void change(e.target.checked)}
        />
        <label htmlFor={id} className="form-check-label fw-bold">
          {t('competences.react.archived.bulletins.option.title')}
        </label>
      </div>
      <div className="form-text">{t('competences.react.archived.bulletins.option.hint')}</div>
      {!canEdit && <div className="form-text">{t('competences.react.average.rounding.readonly')}</div>}
    </div>
  );
}
