-- Campagne « avant optimisation » : retire les index de recherche (les index imposés par les clés étrangères restent).
-- À associer aux options -Drecherche.fulltext=false -Dcache.actif=false -Dpool.actif=false
USE place_marche;
ALTER TABLE offre DROP INDEX idx_offre_prix;
ALTER TABLE offre DROP INDEX idx_offre_note;
ALTER TABLE produit DROP INDEX ft_produit;
ALTER TABLE attribut_produit DROP INDEX idx_attr_facette;
ALTER TABLE commande DROP INDEX idx_commande_statut;
ANALYZE TABLE offre, produit, attribut_produit, commande;
