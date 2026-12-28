import { Alert } from '@open-ent/react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { AVERAGE_ROUNDINGS, averageRoundingLabelKey, toAverageRounding } from '../averageRounding';
import { useStructure } from '../structure';

/**
 * Réglage d'établissement « Arrondi des moyennes » : au dixième (comportement habituel), au demi-point
 * ou à l'unité. Il ne change que l'affichage (relevé de notes de l'élève) ; la moyenne calculée reste
 * intacte. Modifiable par la direction seulement, lisible de tous.
 */
export function AverageRoundingOption({ canEdit }: { canEdit: boolean }) {
  const { t } = useTranslation(['competences']);
  const queryClient = useQueryClient();
  const { structureId } = useStructure();
  const selectId = useId();
  const [error, setError] = useState(false);
  const key = ['competences', structureId, 'average-rounding'];
  const query = useQuery({ queryKey: key, queryFn: () => api.getAverageRounding(structureId) });
  const mode = toAverageRounding(query.data);

  const change = async (value: string) => {
    try {
      setError(false);
      await api.saveAverageRounding(structureId, value);
    } catch {
      setError(true);
    } finally {
      await queryClient.invalidateQueries({ queryKey: key });
    }
  };

  return (
    <div className="d-flex flex-column gap-4" data-average-rounding>
      {error && <Alert type="danger">{t('competences.react.saisie.save.error')}</Alert>}
      <label htmlFor={selectId} className="form-label fw-bold mb-0">
        {t('competences.react.average.rounding.title')}
      </label>
      <select
        id={selectId}
        className="form-select"
        value={mode}
        disabled={!canEdit || query.isLoading}
        onChange={(e) => void change(e.target.value)}
      >
        {AVERAGE_ROUNDINGS.map((m) => (
          <option key={m} value={m}>
            {t(averageRoundingLabelKey(m))}
          </option>
        ))}
      </select>
      <div className="form-text">{t('competences.react.average.rounding.hint')}</div>
      {!canEdit && <div className="form-text">{t('competences.react.average.rounding.readonly')}</div>}
    </div>
  );
}
