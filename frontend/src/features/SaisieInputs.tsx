import { useEffect, useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { aAnnoncer, enAlerte, restants } from '../saisie';
import type { Annotation } from '../types';

/**
 * Case « Note » : une note, ou le libellé court d'une annotation (ABS, DISP, NN, NR), proposés par
 * une liste d'aide. Enregistrée en quittant la case ou sur Entrée ; refusée, elle revient à la
 * valeur précédente et dit pourquoi.
 */
export function NoteInput({
  label,
  value,
  annotations,
  disabled,
  onCommit,
}: {
  label: string;
  value: string;
  annotations: Annotation[];
  disabled: boolean;
  onCommit: (raw: string) => Promise<string | null>;
}) {
  const [draft, setDraft] = useState(value);
  const [problem, setProblem] = useState<string | null>(null);
  const listId = useId();
  const problemId = useId();
  useEffect(() => setDraft(value), [value]);

  const commit = async () => {
    const message = await onCommit(draft);
    setProblem(message);
    if (message) setDraft(value);
  };

  return (
    <div>
      <input
        type="text"
        inputMode="decimal"
        className={`form-control form-control-sm ${problem ? 'is-invalid' : ''}`}
        style={{ width: 84 }}
        aria-label={label}
        aria-invalid={!!problem}
        aria-describedby={problem ? problemId : undefined}
        list={listId}
        data-nav-cell
        value={draft}
        disabled={disabled}
        onChange={(e) => setDraft(e.target.value)}
        onFocus={(e) => e.target.select()}
        onBlur={commit}
        onKeyDown={(e) => {
          if (e.key === 'Enter') (e.target as HTMLInputElement).blur();
        }}
      />
      <datalist id={listId}>
        {annotations.map((a) => (
          <option key={a.id} value={a.libelle_court}>
            {a.libelle}
          </option>
        ))}
      </datalist>
      {problem && (
        <div id={problemId} className="invalid-feedback d-block" style={{ maxWidth: 220 }}>
          {problem}
        </div>
      )}
    </div>
  );
}

/** Appréciation : enregistrée en quittant la case ; zone de texte et longueur maximale au besoin. */
export function AppreciationInput({
  label,
  value,
  disabled,
  multiline,
  maxLength,
  onCommit,
}: {
  label: string;
  value: string;
  disabled: boolean;
  multiline?: boolean;
  maxLength?: number;
  onCommit: (value: string) => Promise<void>;
}) {
  const [draft, setDraft] = useState(value);
  useEffect(() => setDraft(value), [value]);
  const compteurId = useId();
  const avecLimite = maxLength !== undefined && maxLength > 0;
  const common = {
    className: 'form-control form-control-sm',
    'aria-label': label,
    'aria-describedby': avecLimite ? compteurId : undefined,
    'data-nav-cell': true,
    value: draft,
    disabled,
    maxLength,
    onBlur: () => onCommit(draft),
  };
  const champ = multiline ? (
    <textarea {...common} rows={2} onChange={(e) => setDraft(e.target.value)} />
  ) : (
    <input
      {...common}
      type="text"
      onChange={(e) => setDraft(e.target.value)}
      onKeyDown={(e) => {
        if (e.key === 'Enter') (e.target as HTMLInputElement).blur();
      }}
    />
  );
  if (!avecLimite) return champ;
  return (
    <>
      {champ}
      <CompteurRestants id={compteurId} valeur={draft} max={maxLength} />
    </>
  );
}

/**
 * « N caractères restants » sous une zone de saisie limitée. Le décompte visible suit chaque
 * frappe ; la région vocale ne parle qu'au seuil (ex. 30 sur 300) et à 0, pour ne pas lire chaque touche.
 */
export function CompteurRestants({ id, valeur, max }: { id: string; valeur: string; max: number }) {
  const { t } = useTranslation(['competences']);
  const reste = restants(valeur, max);
  const message = t('competences.react.appreciation.restants', { count: reste });
  return (
    <>
      <div id={id} className={`small text-end ${enAlerte(reste, max) ? 'text-danger fw-bold' : 'text-muted'}`} data-testid="compteur-appreciation">
        {message}
      </div>
      <span className="visually-hidden" aria-live="polite" role="status">
        {aAnnoncer(reste, max) ? message : ''}
      </span>
    </>
  );
}
