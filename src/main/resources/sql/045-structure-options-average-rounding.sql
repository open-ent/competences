-- Arrondi d'affichage des moyennes, par établissement : TENTH (au dixième, comportement historique),
-- HALF (au demi-point), UNIT (à l'unité). La valeur calculée n'est jamais modifiée en base.
ALTER TABLE notes.structure_options ADD COLUMN IF NOT EXISTS average_rounding VARCHAR(8) NOT NULL DEFAULT 'TENTH';
