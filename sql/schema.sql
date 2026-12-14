-- Place de marché multi-vendeurs — schéma MySQL 8
DROP DATABASE IF EXISTS place_marche;
CREATE DATABASE place_marche CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE place_marche;

CREATE TABLE utilisateur (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom           VARCHAR(100) NOT NULL,
  email         VARCHAR(150) NOT NULL UNIQUE,
  mot_de_passe  VARCHAR(255) NOT NULL,        -- hash PBKDF2 (base64)
  sel           VARCHAR(64)  NOT NULL,
  telephone     VARCHAR(30),
  role          ENUM('CLIENT','VENDEUR','ADMIN') NOT NULL DEFAULT 'CLIENT',
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE adresse (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  utilisateur_id BIGINT NOT NULL,
  ligne          VARCHAR(200) NOT NULL,
  ville          VARCHAR(100) NOT NULL,
  telephone      VARCHAR(30),
  par_defaut     BOOLEAN NOT NULL DEFAULT FALSE,
  FOREIGN KEY (utilisateur_id) REFERENCES utilisateur(id) ON DELETE CASCADE,
  INDEX idx_adresse_user (utilisateur_id)
) ENGINE=InnoDB;

CREATE TABLE boutique (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  proprietaire_id  BIGINT NOT NULL,
  nom              VARCHAR(120) NOT NULL UNIQUE,
  description      TEXT,
  reversement      VARCHAR(200) NOT NULL,     -- coordonnées de reversement
  statut           ENUM('EN_ATTENTE','VALIDEE','SUSPENDUE') NOT NULL DEFAULT 'EN_ATTENTE',
  taux_commission  DECIMAL(5,4) NULL,         -- taux propre au vendeur (RG-08)
  FOREIGN KEY (proprietaire_id) REFERENCES utilisateur(id),
  INDEX idx_boutique_statut (statut)
) ENGINE=InnoDB;

CREATE TABLE categorie (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom             VARCHAR(100) NOT NULL,
  parent_id       BIGINT NULL,                -- auto-association (arbre)
  taux_commission DECIMAL(5,4) NULL,
  FOREIGN KEY (parent_id) REFERENCES categorie(id) ON DELETE SET NULL,
  INDEX idx_cat_parent (parent_id)
) ENGINE=InnoDB;

CREATE TABLE produit (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  nom           VARCHAR(200) NOT NULL,
  description   TEXT,
  marque        VARCHAR(100),
  categorie_id  BIGINT NOT NULL,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (categorie_id) REFERENCES categorie(id),
  INDEX idx_produit_cat_marque (categorie_id, marque),
  FULLTEXT INDEX ft_produit (nom, description)
) ENGINE=InnoDB;

CREATE TABLE attribut_produit (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  produit_id BIGINT NOT NULL,
  nom        VARCHAR(50) NOT NULL,            -- couleur, taille, matière...
  valeur     VARCHAR(100) NOT NULL,
  FOREIGN KEY (produit_id) REFERENCES produit(id) ON DELETE CASCADE,
  INDEX idx_attr_facette (nom, valeur, produit_id)
) ENGINE=InnoDB;

CREATE TABLE offre (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  produit_id     BIGINT NOT NULL,
  boutique_id    BIGINT NOT NULL,
  prix           DECIMAL(12,2) NOT NULL CHECK (prix >= 0),
  etat           ENUM('NEUF','OCCASION') NOT NULL DEFAULT 'NEUF',
  stock_physique INT NOT NULL DEFAULT 0 CHECK (stock_physique >= 0),
  stock_reserve  INT NOT NULL DEFAULT 0 CHECK (stock_reserve >= 0),
  seuil_alerte   INT NOT NULL DEFAULT 5,
  active         BOOLEAN NOT NULL DEFAULT TRUE,
  version        INT NOT NULL DEFAULT 0,      -- verrou optimiste (RG-07)
  note_moyenne   DECIMAL(3,2) NULL,           -- dénormalisée : mise à jour à chaque avis (filtre « note moyenne »)
  date_creation  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_stock CHECK (stock_reserve <= stock_physique),
  UNIQUE KEY uq_offre (produit_id, boutique_id, etat),   -- RG-02
  FOREIGN KEY (produit_id)  REFERENCES produit(id),
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  INDEX idx_offre_prix (active, prix),
  INDEX idx_offre_note (active, note_moyenne),
  INDEX idx_offre_boutique (boutique_id, active)
) ENGINE=InnoDB;

CREATE TABLE mouvement_stock (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  offre_id  BIGINT NOT NULL,
  type      ENUM('ENTREE','SORTIE','RESERVATION','LIBERATION','AJUSTEMENT') NOT NULL,
  quantite  INT NOT NULL,
  date_mvt  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (offre_id) REFERENCES offre(id),
  INDEX idx_mvt_offre (offre_id, date_mvt)
) ENGINE=InnoDB;

CREATE TABLE panier (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id BIGINT NOT NULL UNIQUE,
  FOREIGN KEY (client_id) REFERENCES utilisateur(id)
) ENGINE=InnoDB;

CREATE TABLE ligne_panier (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  panier_id BIGINT NOT NULL,
  offre_id  BIGINT NOT NULL,
  quantite  INT NOT NULL CHECK (quantite > 0),
  UNIQUE KEY uq_ligne_panier (panier_id, offre_id),
  FOREIGN KEY (panier_id) REFERENCES panier(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id)  REFERENCES offre(id)
) ENGINE=InnoDB;

CREATE TABLE commande (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  client_id     BIGINT NOT NULL,
  adresse_id    BIGINT NOT NULL,
  statut        ENUM('EN_ATTENTE','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE','EXPIREE') NOT NULL DEFAULT 'EN_ATTENTE',
  total         DECIMAL(12,2) NOT NULL,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (client_id)  REFERENCES utilisateur(id),
  FOREIGN KEY (adresse_id) REFERENCES adresse(id),
  INDEX idx_commande_client (client_id, date_creation),
  INDEX idx_commande_statut (statut, date_creation)
) ENGINE=InnoDB;

CREATE TABLE sous_commande (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id BIGINT NOT NULL,
  boutique_id BIGINT NOT NULL,
  statut      ENUM('EN_ATTENTE','PAYEE','EN_PREPARATION','EXPEDIEE','LIVREE','ANNULEE') NOT NULL DEFAULT 'EN_ATTENTE',
  sous_total  DECIMAL(12,2) NOT NULL,
  FOREIGN KEY (commande_id) REFERENCES commande(id) ON DELETE CASCADE,
  FOREIGN KEY (boutique_id) REFERENCES boutique(id),
  INDEX idx_sc_boutique (boutique_id, statut)
) ENGINE=InnoDB;

CREATE TABLE ligne_commande (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL,
  offre_id         BIGINT NOT NULL,
  quantite         INT NOT NULL CHECK (quantite > 0),
  prix_unitaire    DECIMAL(12,2) NOT NULL,    -- figé (RG-05)
  taux_commission  DECIMAL(5,4) NOT NULL,     -- figé (RG-08)
  commission       DECIMAL(12,2) NOT NULL,    -- RG-09
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id) ON DELETE CASCADE,
  FOREIGN KEY (offre_id) REFERENCES offre(id),
  INDEX idx_lc_offre (offre_id)
) ENGINE=InnoDB;

CREATE TABLE paiement (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  commande_id    BIGINT NOT NULL,
  id_transaction VARCHAR(100) NOT NULL UNIQUE, -- idempotence (RG-10)
  montant        DECIMAL(12,2) NOT NULL,
  statut         ENUM('INITIE','REUSSI','ECHOUE','REMBOURSE') NOT NULL,
  date_paiement  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (commande_id) REFERENCES commande(id)
) ENGINE=InnoDB;

CREATE TABLE expedition (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  sous_commande_id BIGINT NOT NULL UNIQUE,
  transporteur     VARCHAR(80) NOT NULL,
  numero_suivi     VARCHAR(80) NOT NULL UNIQUE,
  FOREIGN KEY (sous_commande_id) REFERENCES sous_commande(id)
) ENGINE=InnoDB;

CREATE TABLE evenement_suivi (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  expedition_id BIGINT NOT NULL,
  statut        ENUM('PREPAREE','EXPEDIEE','EN_TRANSIT','LIVREE','ECHEC') NOT NULL,
  date_evt      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (expedition_id) REFERENCES expedition(id) ON DELETE CASCADE,
  INDEX idx_evt_exp (expedition_id, date_evt)
) ENGINE=InnoDB;

CREATE TABLE avis (
  id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
  ligne_commande_id  BIGINT NOT NULL UNIQUE,   -- RG-14 : un avis par ligne
  offre_id           BIGINT NOT NULL,
  client_id          BIGINT NOT NULL,
  note               TINYINT NOT NULL CHECK (note BETWEEN 1 AND 5),
  commentaire        TEXT,
  date_avis          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (ligne_commande_id) REFERENCES ligne_commande(id),
  FOREIGN KEY (offre_id)  REFERENCES offre(id),
  FOREIGN KEY (client_id) REFERENCES utilisateur(id),
  INDEX idx_avis_offre (offre_id)
) ENGINE=InnoDB;

CREATE TABLE parametre (
  cle    VARCHAR(50) PRIMARY KEY,
  valeur VARCHAR(100) NOT NULL
) ENGINE=InnoDB;
INSERT INTO parametre VALUES ('commission_defaut','0.10');
