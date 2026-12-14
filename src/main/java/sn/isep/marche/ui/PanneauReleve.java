package sn.isep.marche.ui;

import sn.isep.marche.modele.*;
import sn.isep.marche.service.DocumentService;
import sn.isep.marche.util.Formats;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** EF-23 : relevé vendeur par période — CA brut, commissions, net à reverser ; impression (EF-32). */
public class PanneauReleve extends JPanel implements Rafraichissable {
    private final Contexte ctx;
    private final JTextField du = new JTextField(Formats.date(LocalDate.now().withDayOfMonth(1)), 9);
    private final JTextField au = new JTextField(Formats.date(LocalDate.now()), 9);
    private final JLabel erreur = new JLabel(" ");
    private final JLabel brut = Theme.sousTitre("—");
    private final JLabel commissions = Theme.sousTitre("—");
    private final JLabel net = Theme.titre("—");
    private final ModeleTable<LigneReleve> modele = new ModeleTable<LigneReleve>(
            new String[]{"Date", "Commande", "Produit", "Qté", "Brut", "Commission", "Net"},
            l -> l.date(), l -> l.commandeId(), l -> l.produit(), l -> l.quantite(), l -> l.brut(), l -> l.commission(), l -> l.net());
    private ReleveVendeur dernier;

    public PanneauReleve(Contexte ctx) {
        super(new BorderLayout(8, 8));
        this.ctx = ctx;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        haut.add(Theme.titre("Relevé"));
        haut.add(new JLabel("du"));
        haut.add(du);
        haut.add(new JLabel("au"));
        haut.add(au);
        haut.add(new JLabel("(jj/mm/aaaa)"));
        haut.add(Theme.bouton("Calculer", e -> rafraichir()));
        haut.add(Theme.bouton("Imprimer le relevé", e -> imprimer()));
        erreur.setForeground(Theme.ERREUR);
        JPanel nord = new JPanel(new BorderLayout());
        nord.add(haut, BorderLayout.CENTER);
        nord.add(erreur, BorderLayout.SOUTH);
        add(nord, BorderLayout.NORTH);
        add(new JScrollPane(Tableaux.creer(modele)), BorderLayout.CENTER);
        JPanel totaux = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        totaux.add(new JLabel("CA brut :"));
        totaux.add(brut);
        totaux.add(new JLabel("Commissions :"));
        totaux.add(commissions);
        totaux.add(new JLabel("Net à reverser :"));
        totaux.add(net);
        add(totaux, BorderLayout.SOUTH);
    }

    @Override
    public void rafraichir() {
        erreur.setText(" ");
        LocalDate debut, fin;
        try {
            debut = Formats.parseDate(du.getText());
            fin = Formats.parseDate(au.getText());
        } catch (DateTimeParseException e) {
            erreur.setText("Date invalide : utilisez le format jj/mm/aaaa (ex. 01/12/2026).");
            return;
        }
        Taches.executer(this, () -> ctx.releves.releve(debut, fin), r -> {
            dernier = r;
            modele.setLignes(r.lignes());
            brut.setText(Formats.montant(r.chiffreAffairesBrut()));
            commissions.setText(Formats.montant(r.commissions()));
            net.setText(Formats.montant(r.netAReverser()));
        }, t -> {
            if (t instanceof ValidationException v) erreur.setText(v.getMessage()); else Dialogues.erreur(this, t);
        });
    }

    private void imprimer() {
        if (dernier == null) { Dialogues.info(this, "Calculez d'abord le relevé."); return; }
        ApercuImpression.afficher(this, DocumentService.documentReleve(dernier));
    }
}
