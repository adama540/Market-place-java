-- Campagne « après optimisation » : recrée les index justifiés par EXPLAIN.
USE place_marche;
ALTER TABLE offre ADD INDEX idx_offre_prix (active, prix);          -- filtre de prix + tri par prix
ALTER TABLE offre ADD INDEX idx_offre_note (active, note_moyenne);   -- filtre « note moyenne »
ALTER TABLE produit ADD FULLTEXT INDEX ft_produit (nom, description); -- recherche plein texte
ALTER TABLE attribut_produit ADD INDEX idx_attr_facette (nom, valeur, produit_id); -- comptage des facettes (index couvrant)
ALTER TABLE commande ADD INDEX idx_commande_statut (statut, date_creation);        -- expiration des commandes (RG-06)
ANALYZE TABLE offre, produit, attribut_produit, commande;
