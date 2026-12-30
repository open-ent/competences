-- Vœux d'orientation (fiches 325 et 821), étape 1 : orientations proposées et campagnes de saisie.
-- Ces tables ne sont vidées par aucune étape de la bascule d'année : les vœux restent rattachés à leur année scolaire.
CREATE TABLE IF NOT EXISTS notes.voeux_orientation_option (
    id           BIGSERIAL PRIMARY KEY,
    id_structure VARCHAR(36)  NOT NULL,
    libelle      VARCHAR(120) NOT NULL,
    actif        BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (id_structure, libelle)
);

CREATE TABLE IF NOT EXISTS notes.voeux_campagne (
    id             BIGSERIAL PRIMARY KEY,
    id_structure   VARCHAR(36)  NOT NULL,
    id_annee       VARCHAR(4)   NOT NULL, -- année de début, ex. « 2026 » pour 2026-2027
    libelle        VARCHAR(120) NOT NULL,
    date_ouverture DATE         NOT NULL,
    date_fermeture DATE         NOT NULL,
    nb_voeux       SMALLINT     NOT NULL CHECK (nb_voeux BETWEEN 1 AND 10),
    created        TIMESTAMP    NOT NULL DEFAULT now(),
    CHECK (date_fermeture >= date_ouverture)
);
CREATE INDEX IF NOT EXISTS voeux_campagne_structure_idx ON notes.voeux_campagne (id_structure, id_annee);

CREATE TABLE IF NOT EXISTS notes.voeux_campagne_classe (
    id_campagne BIGINT      NOT NULL REFERENCES notes.voeux_campagne (id) ON DELETE CASCADE,
    id_classe   VARCHAR(36) NOT NULL,
    PRIMARY KEY (id_campagne, id_classe)
);
