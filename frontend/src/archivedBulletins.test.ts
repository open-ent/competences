import { describe, expect, it } from 'vitest';
import { ArchivedBulletin, bulletinLabel, byYear, schoolYearLabel } from './archivedBulletins';

const b = (id: string, id_annee: string, extra: Partial<ArchivedBulletin> = {}): ArchivedBulletin => ({
  id, id_annee, id_etablissement: 's1', id_periode: 3, type: 3, ordre: 1, class_name: '4EME1', ...extra,
});
const label = (p: { type: number; ordre: number }) => `Trimestre ${p.ordre}`;

describe('bulletins des années précédentes', () => {
  it('écrit une année scolaire', () => {
    expect(schoolYearLabel('2025')).toBe('2025 - 2026');
    expect(schoolYearLabel('inconnue')).toBe('inconnue');
  });
  it('regroupe par année, la plus récente en premier', () => {
    const groups = byYear([b('a', '2024'), b('b', '2025'), b('c', '2024', { ordre: 2 })]);
    expect(groups.map((g) => g.year)).toEqual(['2025', '2024']);
    expect(groups[1].bulletins.map((x) => x.id)).toEqual(['a', 'c']);
    expect(byYear([])).toEqual([]);
  });
  it('ne cite la classe que si l\'année en compte plusieurs', () => {
    const one = [b('a', '2025'), b('c', '2025', { ordre: 2 })];
    expect(bulletinLabel(one[1], one, label, 'Bulletin')).toBe('Trimestre 2');
    const two = [b('a', '2025'), b('c', '2025', { class_name: '4EME2' })];
    expect(bulletinLabel(two[1], two, label, 'Bulletin')).toBe('Trimestre 1 (4EME2)');
  });
  it('garde un libellé quand la période n\'existe plus', () => {
    const old = b('a', '2019', { type: null, ordre: null });
    expect(bulletinLabel(old, [old], label, 'Bulletin')).toBe('Bulletin');
  });
});
