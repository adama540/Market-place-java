package sn.isep.marche.service;

import sn.isep.marche.dao.UtilisateurDao;
import sn.isep.marche.modele.*;
import sn.isep.marche.util.ConnectionPool;
import sn.isep.marche.util.PasswordHasher;
import sn.isep.marche.util.Tx;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;
import java.util.regex.Pattern;

/** EF-01 : inscription et connexion ; RG-15 : mots de passe hachés avec sel (PBKDF2). */
public class AuthService {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern TEL = Pattern.compile("^[+0-9 ]{7,20}$");

    private final ConnectionPool pool;
    private final UtilisateurDao dao;
    private final Session session;

    public AuthService(ConnectionPool pool, UtilisateurDao dao, Session session) {
        this.pool = pool;
        this.dao = dao;
        this.session = session;
    }

    public long inscrire(String nom, String email, String motDePasse, String telephone) {
        if (nom == null || nom.trim().length() < 2) throw new ValidationException("nom", "Le nom doit contenir au moins 2 caractères");
        String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(mail).matches()) throw new ValidationException("email", "Adresse e-mail invalide");
        if (motDePasse == null || motDePasse.length() < 8)
            throw new ValidationException("motDePasse", "Le mot de passe doit contenir au moins 8 caractères");
        String tel = telephone == null || telephone.isBlank() ? null : telephone.trim();
        if (tel != null && !TEL.matcher(tel).matches()) throw new ValidationException("telephone", "Numéro de téléphone invalide");

        Utilisateur u = new Utilisateur();
        u.setNom(nom.trim());
        u.setEmail(mail);
        u.setSel(PasswordHasher.genererSel());
        u.setMotDePasseHash(PasswordHasher.hacher(motDePasse, u.getSel()));
        u.setTelephone(tel);
        u.setRole(Role.CLIENT);

        return Tx.executer(pool, c -> {
            if (dao.trouverParEmail(c, mail).isPresent())
                throw new ValidationException("email", "Cette adresse e-mail est déjà utilisée");
            try {
                return dao.inserer(c, u);
            } catch (SQLIntegrityConstraintViolationException e) { // inscription simultanée
                throw new ValidationException("email", "Cette adresse e-mail est déjà utilisée");
            }
        });
    }

    public Utilisateur connecter(String email, String motDePasse) {
        String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String mdp = motDePasse == null ? "" : motDePasse;
        Utilisateur u = Tx.lire(pool, c -> dao.trouverParEmail(c, mail)).orElse(null);
        // message identique dans les deux cas : ne pas révéler si l'e-mail existe
        if (u == null || !PasswordHasher.verifier(mdp, u.getSel(), u.getMotDePasseHash()))
            throw new MetierException("E-mail ou mot de passe incorrect");
        session.ouvrir(u);
        return u;
    }

    public void deconnecter() { session.fermer(); }
}
