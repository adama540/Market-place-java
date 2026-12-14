package sn.isep.marche.service;

import sn.isep.marche.dao.AdresseDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.Tx;

import java.util.List;

/** EF-04 : adresses de livraison du client (plusieurs, une par défaut). */
public class AdresseService {
    private final ConnectionPool pool;
    private final Session session;
    private final AdresseDao dao;

    public AdresseService(ConnectionPool pool, Session session, AdresseDao dao) {
        this.pool = pool;
        this.session = session;
        this.dao = dao;
    }

    public long ajouter(String ligne, String ville, String telephone, boolean parDefaut) {
        Utilisateur u = session.exiger(Role.CLIENT);
        if (ligne == null || ligne.isBlank()) throw new ValidationException("ligne", "L'adresse est obligatoire");
        if (ville == null || ville.isBlank()) throw new ValidationException("ville", "La ville est obligatoire");
        Adresse a = new Adresse();
        a.setUtilisateurId(u.getId());
        a.setLigne(ligne.trim());
        a.setVille(ville.trim());
        a.setTelephone(telephone);
        return Tx.executer(pool, c -> {
            // la première adresse devient automatiquement l'adresse par défaut
            a.setParDefaut(parDefaut || dao.listerParUtilisateur(c, u.getId()).isEmpty());
            return dao.inserer(c, a);
        });
    }

    public List<Adresse> mesAdresses() {
        Utilisateur u = session.exiger(Role.CLIENT);
        return Tx.lire(pool, c -> dao.listerParUtilisateur(c, u.getId()));
    }
}
