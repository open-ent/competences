-- Consultation par les familles des bulletins des années précédentes, par établissement. Désactivée au départ :
-- l'archive ne dit pas si un bulletin avait été publié, c'est donc à l'établissement d'ouvrir l'accès.
ALTER TABLE notes.structure_options ADD COLUMN IF NOT EXISTS family_archived_bulletins BOOLEAN NOT NULL DEFAULT FALSE;
