import { afterEach, describe, expect, it, vi } from 'vitest';

import { bulletinUrl, hasBulletin, hasRecapEval } from './api';

const repondre = (status: number) => vi.stubGlobal('fetch', vi.fn(async () => new Response(status === 204 ? null : 'x', { status })));

describe('PDF affichés dans la page', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('donne au cadre une adresse du module, pas une adresse « blob: »', () => {
    expect(bulletinUrl({ idEleve: 'e1', idPeriode: 3, idStructure: 's1', idClasse: 'c 1' })).toBe(
      '/competences/family/bulletin?idEleve=e1&idPeriode=3&idStructure=s1&idClasse=c+1&inline=true',
    );
  });

  it('distingue bulletin présent, absent ou refusé, et panne', async () => {
    repondre(200);
    expect(await hasBulletin('/u')).toBe(true);
    for (const status of [204, 400, 401, 403]) {
      repondre(status);
      expect(await hasBulletin('/u')).toBe(false);
    }
    repondre(502);
    await expect(hasBulletin('/u')).rejects.toThrow('502');
  });

  it('lit l\'export des positionnements en données avant d\'afficher le PDF', async () => {
    repondre(200);
    expect(await hasRecapEval('/r?text=false')).toBe(true);
    expect(fetch).toHaveBeenCalledWith('/r?text=false&json=true', { credentials: 'include' });
    repondre(400);
    expect(await hasRecapEval('/r?text=false')).toBe(false);
  });
});
