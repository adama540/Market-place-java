package sn.isep.marche.util;

/**
 * Caches du catalogue : arbre des catégories, fiches produit, comptages de facettes.
 * Stratégie d'invalidation : (1) durée de vie courte (TTL) ; (2) invalidation explicite à chaque modification du
 * catalogue (publication/activation d'offre, validation/suspension de boutique, catégories, produits, avis) via
 * Tx.modifierCatalogue. Les commandes n'invalident pas le cache : le stock affiché peut retarder de quelques
 * secondes, mais les réservations se font toujours sur la base (RG-07).
 */
public final class CacheCatalogue {
    public static final CacheTtl ARBRE = new CacheTtl(60, 10);
    public static final CacheTtl FICHES = new CacheTtl(30, 20_000);
    public static final CacheTtl FACETTES = new CacheTtl(30, 5_000);
    private static volatile boolean actif = !"false".equalsIgnoreCase(String.valueOf(Config.get("cache.actif")).trim());

    private CacheCatalogue() {}

    public static boolean isActif() { return actif; }
    /** Désactivé pour la campagne de mesure « avant optimisation ». */
    public static void setActif(boolean valeur) { actif = valeur; if (!valeur) invaliderTout(); }

    public static void invaliderTout() {
        ARBRE.vider();
        FICHES.vider();
        FACETTES.vider();
    }
}
