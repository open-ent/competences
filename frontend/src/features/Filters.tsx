import { useId } from 'react';
import { useTranslation } from 'react-i18next';

import { SearchableSelect } from '../components/SearchableSelect';
import { sortClasses, typeGroupeKey } from '../rules';
import { useStructure } from '../structure';
import type { Classe, TypePeriode } from '../types';

/**
 * Sélecteurs NATIFS habillés par le bootstrap du socle : un `<select>` reste le contrôle le plus
 * sûr au clavier et sur mobile, et n'exige pas l'enveloppe `FormControl` des champs du socle.
 */

/** Libellé d'une entrée de sélecteur vide (« tous »), entre crochets comme dans l'AngularJS. */
interface SelectProps<T> {
  label: string;
  value: T | null;
  onChange: (value: T | null) => void;
  className?: string;
}

/**
 * Choix de l'établissement : en haut de l'écran, sous le titre, avec recherche par saisie (nom ou numéro UAI), comme
 * dans le dashboard et la vie scolaire. Affiché seulement quand il y en a plusieurs. Ex. : « Mendès » ou « 0291104T »
 * réduit les 540 établissements d'un super-administrateur à celui cherché.
 */
export function StructureSelect({ className }: { className?: string }) {
  const { t } = useTranslation(['competences', 'common']);
  const { structures, structureId, setStructureId } = useStructure();
  if (structures.length < 2) return null;
  return (
    <div className={className ?? 'col-12 col-md-6'} style={{ maxWidth: 520 }} data-competences-structure>
      <SearchableSelect
        id="competences-structure"
        label={t('competences.react.structure')}
        value={structureId}
        onChange={setStructureId}
        options={structures.map((s) => ({ value: s.id, label: s.name }))}
        placeholder={t('competences.react.structure.choose', { defaultValue: 'Choisir un établissement' })}
        hint={t('competences.react.structure.hint', {
          defaultValue:
            'Seuls les établissements où le module Compétences est activé sont proposés. Saisissez une partie du nom ou le numéro UAI pour réduire la liste. Exemple : « Mendès » ou « 0291104T ».',
        })}
      />
    </div>
  );
}

/**
 * Libellé d'un type de période : « Trimestre 1 », « Semestre 2 », le nom d'une période spécifique (« Brevet blanc »),
 * ou « Année » pour l'entrée d'identifiant `null` (`getI18nPeriode`).
 */
export function usePeriodeLabel() {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  return (periode: TypePeriode) =>
    periode.id === null
      ? t('viescolaire.utils.annee')
      : // période spécifique (ex. « Brevet blanc ») : son nom remplace « famille + rang »
        periode.libelle?.trim() || `${t(`viescolaire.periode.${periode.type}`)} ${periode.ordre ?? ''}`.trim();
}

/** Période : l'entrée « Année » vaut absence de filtre. */
export function PeriodeSelect({ periodes, label, value, onChange, className }: SelectProps<number> & { periodes: TypePeriode[] }) {
  const labelOf = usePeriodeLabel();
  const id = useId();
  return (
    <div className={className}>
      <label htmlFor={id} className="form-label">
        {label}
      </label>
      <select
        id={id}
        className="form-select"
        value={value === null ? '' : String(value)}
        onChange={(e) => onChange(e.target.value === '' ? null : Number(e.target.value))}
      >
        {periodes.map((p) => (
          <option key={p.id ?? 'annee'} value={p.id === null ? '' : String(p.id)}>
            {labelOf(p)}
          </option>
        ))}
      </select>
    </div>
  );
}

/** Classe ou groupe, regroupés par genre (classe, groupe d'enseignement, groupe manuel). */
export function ClasseSelect({
  classes,
  label,
  emptyLabel,
  value,
  onChange,
  className,
}: SelectProps<string> & { classes: Classe[]; emptyLabel: string }) {
  const { t } = useTranslation(['competences', 'common']);
  const id = useId();
  const groups = (['classe', 'groupe', 'manuel'] as const)
    .map((kind) => ({ kind, items: sortClasses(classes).filter((c) => typeGroupeKey(c.type_groupe) === kind) }))
    .filter((g) => g.items.length > 0);
  const groupLabel = {
    classe: t('viescolaire.utils.class'),
    groupe: t('viescolaire.utils.groupeEnseignement'),
    manuel: t('competences.react.group.manual'),
  };
  return (
    <div className={className}>
      <label htmlFor={id} className="form-label">
        {label}
      </label>
      <select id={id} className="form-select" value={value ?? ''} onChange={(e) => onChange(e.target.value || null)}>
        <option value="">{emptyLabel}</option>
        {groups.map((g) => (
          <optgroup key={g.kind} label={groupLabel[g.kind]}>
            {g.items.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </optgroup>
        ))}
      </select>
    </div>
  );
}

/** Sélecteur générique sur une liste `{ value, label }`, avec une entrée « tous ». */
export function SimpleSelect<T extends string | number>({
  label,
  emptyLabel,
  options,
  value,
  onChange,
  className,
}: SelectProps<T> & { emptyLabel: string; options: Array<{ value: T; label: string }> }) {
  const id = useId();
  return (
    <div className={className}>
      <label htmlFor={id} className="form-label">
        {label}
      </label>
      <select
        id={id}
        className="form-select"
        value={value === null ? '' : String(value)}
        onChange={(e) => {
          const raw = e.target.value;
          if (raw === '') return onChange(null);
          const match = options.find((o) => String(o.value) === raw);
          onChange(match ? match.value : null);
        }}
      >
        <option value="">{emptyLabel}</option>
        {options.map((o) => (
          <option key={String(o.value)} value={String(o.value)}>
            {o.label}
          </option>
        ))}
      </select>
    </div>
  );
}
