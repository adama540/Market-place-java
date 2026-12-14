package sn.isep.marche.service;

import sn.isep.marche.modele.AccesRefuseException;
import sn.isep.marche.modele.Role;
import sn.isep.marche.modele.Utilisateur;

/** Session de l'application : conserve l'utilisateur connecté ; le rôle est vérifié par les services. */
public class Session {
    private volatile Utilisateur utilisateur;

    public Utilisateur utilisateur() { return utilisateur; }
    public boolean estConnecte() { return utilisateur != null; }
    public void ouvrir(Utilisateur u) { this.utilisateur = u; }
    public void fermer() { this.utilisateur = null; }

    /** Renvoie l'utilisateur connecté s'il a l'un des rôles demandés, sinon AccesRefuseException. */
    public Utilisateur exiger(Role... roles) {
        Utilisateur u = utilisateur;
        if (u == null) throw new AccesRefuseException("Vous devez être connecté pour effectuer cette action");
        for (Role r : roles) if (u.getRole() == r) return u;
        throw new AccesRefuseException("Cette action n'est pas autorisée pour votre profil");
    }
}
