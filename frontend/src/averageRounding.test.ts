import { describe, expect, it } from 'vitest';

import { averageRoundingLabelKey, roundAverage, toAverageRounding } from './averageRounding';

describe('arrondi des moyennes', () => {
  it('arrondit 12,37 selon le mode', () => {
    expect(roundAverage(12.37, 'TENTH')).toBe(12.4);
    expect(roundAverage(12.37, 'HALF')).toBe(12.5);
    expect(roundAverage(12.37, 'UNIT')).toBe(12);
  });
  it('arrondit au demi-point supérieur à partir de .75', () => {
    expect(roundAverage(12.75, 'HALF')).toBe(13);
    expect(roundAverage(12.24, 'HALF')).toBe(12);
  });
  it('lit un mode inconnu comme le dixième', () => {
    expect(toAverageRounding('half')).toBe('HALF');
    expect(toAverageRounding(undefined)).toBe('TENTH');
    expect(toAverageRounding('QUART')).toBe('TENTH');
  });
  it('donne la clé de libellé', () => {
    expect(averageRoundingLabelKey('UNIT')).toBe('competences.react.average.rounding.unit');
  });
});
