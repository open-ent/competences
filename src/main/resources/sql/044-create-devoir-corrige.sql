-- Corrigé d'un devoir : un fichier au plus par devoir, stocké dans le stockage du module (jamais dans l'espace documentaire).
-- « publie » décide si les élèves de la classe et leurs responsables peuvent l'ouvrir. Pas de clé étrangère : à la suppression
-- d'un devoir, le module retire d'abord le fichier du stockage puis la ligne devenue orpheline (nettoyage après chaque suppression).
CREATE TABLE IF NOT EXISTS notes.devoir_corrige
(
  id_devoir        bigint                NOT NULL,
  id_fichier       character varying(64) NOT NULL,
  nom              character varying(255) NOT NULL,
  type_contenu     character varying(255),
  taille           bigint                NOT NULL,
  publie           boolean               NOT NULL DEFAULT false,
  date_publication timestamp without time zone,
  depose_par       character varying(36) NOT NULL,
  date_depot       timestamp without time zone NOT NULL DEFAULT now(),
  CONSTRAINT devoir_corrige_pk PRIMARY KEY (id_devoir)
);
GRANT SELECT, INSERT, UPDATE, DELETE, TRUNCATE ON notes.devoir_corrige TO "apps";
