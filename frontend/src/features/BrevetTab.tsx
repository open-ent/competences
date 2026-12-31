import { Alert, LoadingScreen } from '@open-ent/react';
import { useQueries, useQuery } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';

import * as api from '../api';
import { periodesReglementaires, tableauBrevet } from '../brevet';
import { useStructure, useStructureData } from '../structure';
import type { Classe } from '../types';

const note = (v: number | null, decimales: number) => (v === null ? '—' : v.toLocaleString('fr-FR', { maximumFractionDigits: decimales }));

/**
 * Onglet « Brevet » du suivi d'une classe : la note de contrôle continu de chaque élève et les moyennes annuelles
 * dont elle vient. L'onglet ne dépend pas de la période choisie : il porte toujours sur l'année entière.
 */
export function BrevetTab({ classe }: { classe: Classe }) {
  const { t } = useTranslation(['competences', 'viescolaire', 'common']);
  const { structureId } = useStructure();
  const matieres = useStructureData().matieres.filter((m): m is typeof m & { id: string } => !!m.id);
  const periodesQuery = useQuery({ queryKey: ['competences', 'periodes-classe', classe.id], queryFn: () => api.getPeriodesClasse(classe.id) });
  const periodes = periodesReglementaires(periodesQuery.data ?? []);
  const moyennes = useQueries({
    queries: periodes.map((p) => ({
      queryKey: ['competences', structureId, 'tableau-moyennes', classe.id, p.id_type],
      queryFn: () => api.getTableauMoyennes(structureId, classe, matieres.map((m) => m.id), p.id_type),
    })),
  });

  if (periodesQuery.isLoading || moyennes.some((q) => q.isLoading)) return <LoadingScreen position={false} />;
  if (moyennes.some((q) => q.isError)) return <Alert type="danger">{t('competences.react.loading.error')}</Alert>;

  const table = tableauBrevet(moyennes.map((q) => q.data ?? { eleves: [] }), matieres);
  if (table.matieres.length === 0) return <Alert type="info">{t('competences.react.brevet.empty')}</Alert>;

  return (
    <section data-brevet>
      <Alert type="info">
        <p className="mb-4">{t('competences.react.brevet.intro')}</p>
        <p className="mb-0">{t('competences.react.brevet.example')}</p>
      </Alert>
      <div className="table-responsive mt-16">
        <table className="table table-sm table-striped align-middle text-center">
          <thead>
            <tr>
              <th scope="col" className="text-start">
                {t('student')}
              </th>
              <th scope="col">{t('competences.react.brevet.grade')}</th>
              {table.matieres.map((m) => (
                <th key={m.id} scope="col">
                  <div>{m.name}</div>
                  {m.facultatif && <div className="small fw-normal fst-italic">{t('service.facultatif')}</div>}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {table.lignes.map((l) => (
              <tr key={l.id}>
                <th scope="row" className="text-start fw-normal">
                  {l.name}
                  {l.manquantes.length > 0 && (
                    <div className="small text-danger" data-brevet-missing>
                      {t('competences.react.brevet.missing', { subjects: l.manquantes.join(', ') })}
                    </div>
                  )}
                </th>
                <td className="fw-bold" data-brevet-grade>
                  {note(l.note, 2)}
                </td>
                {l.moyennes.map((v, i) => (
                  <td key={table.matieres[i].id}>{note(v, 2)}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
