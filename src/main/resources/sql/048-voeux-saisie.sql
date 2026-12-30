-- Vœux d'orientation, étapes 2 et 3 : vœux des élèves, historique des saisies, publication des réponses.
CREATE TABLE IF NOT EXISTS notes.voeux (
    id_campagne         BIGINT      NOT NULL REFERENCES notes.voeux_campagne (id), -- sans cascade : une campagne avec des vœux ne se supprime pas
    id_eleve            VARCHAR(36) NOT NULL,
    id_option           BIGINT      NOT NULL REFERENCES notes.voeux_orientation_option (id),
    rang                SMALLINT    NOT NULL,
    commentaire         VARCHAR(500),
    reponse             VARCHAR(12) CHECK (reponse IN ('FAVORABLE', 'RESERVE', 'DEFAVORABLE')),
    reponse_commentaire VARCHAR(500),
    PRIMARY KEY (id_campagne, id_eleve, id_option)
);

CREATE TABLE IF NOT EXISTS notes.voeux_historique (
    id          BIGSERIAL PRIMARY KEY,
    id_campagne BIGINT       NOT NULL REFERENCES notes.voeux_campagne (id),
    id_eleve    VARCHAR(36)  NOT NULL,
    id_auteur   VARCHAR(36)  NOT NULL,
    nom_auteur  VARCHAR(200) NOT NULL,
    modifie     TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS voeux_historique_idx ON notes.voeux_historique (id_campagne, id_eleve);

CREATE TABLE IF NOT EXISTS notes.voeux_publication (
    id_campagne BIGINT      NOT NULL REFERENCES notes.voeux_campagne (id),
    id_eleve    VARCHAR(36) NOT NULL,
    publie      TIMESTAMP   NOT NULL DEFAULT now(),
    PRIMARY KEY (id_campagne, id_eleve)
);
