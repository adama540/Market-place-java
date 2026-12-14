-- Jeu de données de démonstration — à exécuter APRÈS schema.sql
-- Comptes : admin@marche.sn / Admin1234!  ·  vendeur1@marche.sn et vendeur2@marche.sn / Vendeur1234!  ·  client@marche.sn et client2@marche.sn / Client1234!
USE place_marche;

INSERT INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES ('Administrateur', 'admin@marche.sn', '4YLeSQVrPm/pnY/CdiRERa+4WsjMMcnvgMDe5/gTCxs=', 'Nsyl9b0ZGEaxGtFnpnDs6A==', '+221 77 000 00 01', 'ADMIN');
SET @admin := LAST_INSERT_ID();
INSERT INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES ('Awa Diop', 'vendeur1@marche.sn', 'DZ7nKyIoflfkpee4eNFC89QF7iFIC/oSN9+Z7EdTKiY=', 'sANTb7LrtkFjylTqHgEj5A==', '+221 77 100 00 01', 'VENDEUR');
SET @v1 := LAST_INSERT_ID();
INSERT INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES ('Moussa Fall', 'vendeur2@marche.sn', 'zUEdnT7AJHkyp/G9gI1xN9tOoMi48tMSqnjc4d06EeM=', 'BKOldhsxX3FRbys6nvzklg==', '+221 77 100 00 02', 'VENDEUR');
SET @v2 := LAST_INSERT_ID();
INSERT INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES ('Fatou Ndiaye', 'client@marche.sn', 'ruu9AMS2bIK3mjkeYnk85iTao8C40g2gTK7uujpdfIk=', 'kEGWQLvYMkS5kLwY43zx6w==', '+221 78 200 00 01', 'CLIENT');
SET @c1 := LAST_INSERT_ID();
INSERT INTO utilisateur (nom, email, mot_de_passe, sel, telephone, role) VALUES ('Ibrahima Sow', 'client2@marche.sn', 'KgGwMrZddHl/CAyBlCkaCd5/mBGCwMTsoC2P/dcizWc=', 'df1wM2ElFGfqtkEWH4mpug==', '+221 78 200 00 02', 'CLIENT');
SET @c2 := LAST_INSERT_ID();

INSERT INTO boutique (proprietaire_id, nom, description, reversement, statut) VALUES (@v1, 'Boutique Teranga', 'Mode, accessoires et high-tech', 'Wave 77 100 00 01', 'VALIDEE');
SET @b1 := LAST_INSERT_ID();
INSERT INTO boutique (proprietaire_id, nom, description, reversement, statut) VALUES (@v2, 'Atelier Sahel', 'Artisanat, maison et décoration', 'Orange Money 77 100 00 02', 'VALIDEE');
SET @b2 := LAST_INSERT_ID();

INSERT INTO adresse (utilisateur_id, ligne, ville, telephone, par_defaut) VALUES (@c1, 'Rue 10 x 15, Médina', 'Dakar', '+221 78 200 00 01', TRUE);
INSERT INTO adresse (utilisateur_id, ligne, ville, telephone, par_defaut) VALUES (@c2, 'Cité Keur Gorgui, Villa 24', 'Dakar', '+221 78 200 00 02', TRUE);

-- Catégories (le taux de l'électronique illustre RG-08 : taux de la catégorie)
INSERT INTO categorie (nom) VALUES ('Mode'); SET @mode := LAST_INSERT_ID();
INSERT INTO categorie (nom) VALUES ('Maison'); SET @maison := LAST_INSERT_ID();
INSERT INTO categorie (nom, taux_commission) VALUES ('Électronique', 0.0700); SET @elec := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Vêtements', @mode); SET @vet := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Chaussures', @mode); SET @chauss := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Accessoires', @mode); SET @acc := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Mobilier', @maison); SET @mob := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Décoration', @maison); SET @deco := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Audio', @elec); SET @audio := LAST_INSERT_ID();
INSERT INTO categorie (nom, parent_id) VALUES ('Téléphonie', @elec); SET @tel := LAST_INSERT_ID();

INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Sneaker rouge', 'Sneaker de sport confortable, semelle amortissante', 'Nike', @chauss);
SET @p1 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p1, 'couleur', 'rouge');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p1, 'taille', '42');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p1, 'matière', 'cuir');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p1, @b1, 25000, 'NEUF', 12, 5);
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p1, @b2, 15000, 'OCCASION', 3, 2);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Sneaker bleu', 'Sneaker légère pour la ville', 'Nike', @chauss);
SET @p2 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p2, 'couleur', 'bleu');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p2, 'taille', '42');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p2, 'matière', 'cuir');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p2, @b1, 27000, 'NEUF', 8, 5);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Sandale en cuir', 'Sandale artisanale en cuir véritable', 'Adidas', @chauss);
SET @p3 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p3, 'couleur', 'marron');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p3, 'taille', '40');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p3, 'matière', 'cuir');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p3, @b2, 9000, 'NEUF', 20, 5);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Boubou brodé', 'Boubou traditionnel brodé à la main', 'Teranga Couture', @vet);
SET @p4 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p4, 'couleur', 'bleu');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p4, 'taille', 'L');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p4, 'matière', 'coton');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p4, @b1, 35000, 'NEUF', 5, 3);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Robe en wax', 'Robe wax coupe droite, tissu wax premium', 'Wax Studio', @vet);
SET @p5 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p5, 'couleur', 'jaune');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p5, 'taille', 'M');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p5, 'matière', 'wax');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p5, @b2, 18000, 'NEUF', 15, 5);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Sac en cuir', 'Sac à main en cuir, fermeture zippée', 'Maroquinerie Dakar', @acc);
SET @p6 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p6, 'couleur', 'noir');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p6, 'matière', 'cuir');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p6, @b1, 22000, 'NEUF', 2, 5);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Montre classique', 'Montre à quartz, bracelet métal', 'Casio', @acc);
SET @p7 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p7, 'couleur', 'noir');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p7, 'matière', 'métal');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p7, @b2, 30000, 'NEUF', 7, 3);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Chaise en bois', 'Chaise artisanale en bois massif', 'Atelier Bois', @mob);
SET @p8 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p8, 'couleur', 'marron');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p8, 'matière', 'bois');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p8, @b1, 15000, 'NEUF', 10, 4);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Lampe artisanale', 'Lampe de table en métal ajouré', 'Déco Sahel', @deco);
SET @p9 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p9, 'couleur', 'orange');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p9, 'matière', 'métal');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p9, @b2, 12000, 'NEUF', 9, 3);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Casque audio', 'Casque sans fil avec réduction de bruit', 'Sony', @audio);
SET @p10 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p10, 'couleur', 'noir');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p10, 'matière', 'plastique');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p10, @b1, 45000, 'NEUF', 6, 3);
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p10, @b2, 47000, 'NEUF', 4, 3);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Enceinte Bluetooth', 'Enceinte portable étanche', 'JBL', @audio);
SET @p11 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p11, 'couleur', 'bleu');
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p11, 'matière', 'plastique');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p11, @b2, 38000, 'NEUF', 11, 4);
INSERT INTO produit (nom, description, marque, categorie_id) VALUES ('Smartphone 128 Go', 'Smartphone double SIM, écran 6,5 pouces', 'Tecno', @tel);
SET @p12 := LAST_INSERT_ID();
INSERT INTO attribut_produit (produit_id, nom, valeur) VALUES (@p12, 'couleur', 'noir');
INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, seuil_alerte) VALUES (@p12, @b1, 120000, 'NEUF', 4, 2);

INSERT INTO parametre (cle, valeur) VALUES ('commission_defaut', '0.10') ON DUPLICATE KEY UPDATE valeur = VALUES(valeur);

