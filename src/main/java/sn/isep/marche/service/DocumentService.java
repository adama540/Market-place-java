package sn.isep.marche.service;

import sn.isep.marche.dao.*;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Formats;
import sn.isep.marche.util.Tx;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** EF-32, EF-33 : construit les documents commerciaux (facture, bon de préparation, étiquette, relevé). */
public class DocumentService {
    private final ConnectionPool pool;
    private final Session session;
    private final CommandeDao commandeDao;
    private final DocumentDao documentDao;
    private final BoutiqueDao boutiqueDao;
    private final ExpeditionDao expeditionDao;

    public DocumentService(ConnectionPool pool, Session session, CommandeDao commandeDao, DocumentDao documentDao,
                           BoutiqueDao boutiqueDao, ExpeditionDao expeditionDao) {
        this.pool = pool;
        this.session = session;
        this.commandeDao = commandeDao;
        this.documentDao = documentDao;
        this.boutiqueDao = boutiqueDao;
        this.expeditionDao = expeditionDao;
    }

    /** Lignes d'une commande avec les libellés des produits et des vendeurs (le client ne voit que les siennes). */
    public List<LigneDoc> lignesDeCommande(long commandeId) {
        Utilisateur u = session.exiger(Role.CLIENT, Role.ADMIN);
        return Tx.lire(pool, c -> {
            charger(c, commandeId, u);
            return documentDao.lignes(c, commandeId);
        });
    }

    /** Facture client par commande. */
    public Document facture(long commandeId) {
        Utilisateur u = session.exiger(Role.CLIENT, Role.ADMIN);
        return Tx.lire(pool, c -> {
            Commande cmd = charger(c, commandeId, u);
            Destinataire d = documentDao.destinataire(c, commandeId).orElseThrow();
            List<List<String>> lignes = new ArrayList<>();
            for (LigneDoc l : documentDao.lignes(c, commandeId))
                lignes.add(List.of(l.boutique(), l.produit(), String.valueOf(l.quantite()),
                        Formats.montant(l.prixUnitaire()), Formats.montant(l.total())));
            return new Document("FACTURE", String.format("FAC-%d-%06d", cmd.getDateCreation().getYear(), cmd.getId()),
                    cmd.getDateCreation().toLocalDate(),
                    List.of("Client : " + d.nom(), "Livraison : " + d.ligne() + ", " + d.ville(),
                            "Commande n° " + cmd.getId() + " — statut : " + cmd.getStatut()),
                    List.of("Vendeur", "Produit", "Qté", "Prix unitaire", "Total"), lignes,
                    List.<String[]>of(new String[]{"TOTAL", Formats.montant(cmd.getTotal())}));
        });
    }

    /** Bon de préparation d'une sous-commande (vendeur). */
    public Document bonPreparation(long sousCommandeId) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        return Tx.lire(pool, c -> {
            Boutique b = boutiqueDao.trouverParProprietaire(c, u.getId()).orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
            SousCommande sc = sousCommandeDe(c, sousCommandeId, b);
            Commande cmd = commandeDao.trouverParId(c, sc.getCommandeId()).orElseThrow();
            Destinataire d = documentDao.destinataire(c, sc.getCommandeId()).orElseThrow();
            List<List<String>> lignes = new ArrayList<>();
            int articles = 0;
            for (LigneDoc l : documentDao.lignes(c, sc.getCommandeId())) {
                if (l.sousCommandeId() != sousCommandeId) continue;
                lignes.add(List.of(l.produit(), String.valueOf(l.quantite())));
                articles += l.quantite();
            }
            return new Document("BON DE PRÉPARATION", String.format("BP-%06d", sousCommandeId), cmd.getDateCreation().toLocalDate(),
                    List.of("Boutique : " + b.getNom(), "Commande n° " + cmd.getId() + " — sous-commande n° " + sousCommandeId,
                            "Client : " + d.nom() + " (" + d.ville() + ")"),
                    List.of("Produit", "Quantité"), lignes,
                    List.<String[]>of(new String[]{"Nombre d'articles", String.valueOf(articles)}));
        });
    }

    /** Étiquette d'expédition (vendeur) : il faut que l'expédition ait été créée. */
    public Document etiquetteExpedition(long sousCommandeId) {
        Utilisateur u = session.exiger(Role.VENDEUR);
        return Tx.lire(pool, c -> {
            Boutique b = boutiqueDao.trouverParProprietaire(c, u.getId()).orElseThrow(() -> new MetierException("Vous n'avez pas de boutique"));
            SousCommande sc = sousCommandeDe(c, sousCommandeId, b);
            Expedition e = expeditionDao.trouverParSousCommande(c, sousCommandeId)
                    .orElseThrow(() -> new MetierException("Créez d'abord l'expédition de cette sous-commande"));
            Commande cmd = commandeDao.trouverParId(c, sc.getCommandeId()).orElseThrow();
            Destinataire d = documentDao.destinataire(c, sc.getCommandeId()).orElseThrow();
            return new Document("ÉTIQUETTE D'EXPÉDITION", e.getNumeroSuivi(), cmd.getDateCreation().toLocalDate(),
                    List.of("Expéditeur : " + b.getNom(), "Destinataire : " + d.nom(), "Adresse : " + d.ligne(),
                            "Ville : " + d.ville(), "Téléphone : " + (d.telephone() == null ? "—" : d.telephone()),
                            "Transporteur : " + e.getTransporteur(), "N° de suivi : " + e.getNumeroSuivi()),
                    List.of(), List.of(),
                    List.<String[]>of(new String[]{"Colis", "Sous-commande n° " + sousCommandeId}));
        });
    }

    /** Relevé vendeur sur une période (EF-23) mis en forme pour l'impression. */
    public static Document documentReleve(ReleveVendeur r) {
        List<List<String>> lignes = new ArrayList<>();
        for (LigneReleve l : r.lignes())
            lignes.add(List.of(Formats.date(l.date().toLocalDate()), String.valueOf(l.commandeId()), l.produit(),
                    String.valueOf(l.quantite()), Formats.montant(l.brut()), Formats.montant(l.commission()), Formats.montant(l.net())));
        List<String[]> totaux = new ArrayList<>();
        totaux.add(new String[]{"Chiffre d'affaires brut", Formats.montant(r.chiffreAffairesBrut())});
        totaux.add(new String[]{"Commissions de la plateforme", Formats.montant(r.commissions())});
        totaux.add(new String[]{"NET À REVERSER", Formats.montant(r.netAReverser())});
        return new Document("RELEVÉ VENDEUR",
                "REL-" + r.du().toString().replace("-", "") + "-" + r.au().toString().replace("-", ""),
                java.time.LocalDate.now(),
                List.of("Boutique : " + r.boutique(), "Période : du " + Formats.date(r.du()) + " au " + Formats.date(r.au()),
                        r.nbSousCommandes() + " commande(s)"),
                List.of("Date", "Commande", "Produit", "Qté", "Brut", "Commission", "Net"), lignes, totaux);
    }

    private Commande charger(java.sql.Connection c, long commandeId, Utilisateur u) throws java.sql.SQLException {
        Commande cmd = commandeDao.trouverParId(c, commandeId).orElseThrow(() -> new MetierException("Commande introuvable : " + commandeId));
        if (u.getRole() == Role.CLIENT && cmd.getClientId() != u.getId())
            throw new AccesRefuseException("Cette commande ne vous appartient pas");
        return cmd;
    }

    private SousCommande sousCommandeDe(java.sql.Connection c, long id, Boutique b) throws java.sql.SQLException {
        SousCommande sc = commandeDao.trouverSousCommande(c, id).orElseThrow(() -> new MetierException("Sous-commande introuvable : " + id));
        if (sc.getBoutiqueId() != b.getId()) throw new AccesRefuseException("Cette sous-commande n'appartient pas à votre boutique");
        return sc;
    }
}
