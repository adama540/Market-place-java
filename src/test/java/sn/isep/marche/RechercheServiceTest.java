package sn.isep.marche;

import org.junit.jupiter.api.*;
import sn.isep.marche.TestEnv.Acteur;
import sn.isep.marche.modele.*;
import sn.isep.marche.service.*;
import sn.isep.marche.util.CacheCatalogue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EF-09..EF-12 : recherche à facettes. Jeu de données de 4 offres, isolé par un mot-clé unique (le token du test) :
 *   p1 « Sneaker rouge » Nike, rouge/42  : A neuf 20 000 (stock 5) ; B occasion 12 000 (stock 2)
 *   p2 « Sneaker bleu »  Nike, bleu/42   : A neuf 25 000 (stock 0)
 *   p3 « Sandale rouge » Adidas, rouge/40: B neuf 8 000 (stock 10)
 */
class RechercheServiceTest {
    static RechercheService recherche;
    static Acteur vendeurA, vendeurB;
    static long racine, enfant, produit1;

    @BeforeAll
    static void init() {
        Assumptions.assumeTrue(TestEnv.init(), "MySQL indisponible : tests ignorés");
        recherche = TestEnv.recherche();
        vendeurA = TestEnv.creerVendeurValide("rechA");
        vendeurB = TestEnv.creerVendeurValide("rechB");

        CatalogueService cat = new CatalogueService(TestEnv.pool, TestEnv.adminSession, TestEnv.cdao, TestEnv.pdao);
        racine = cat.creerCategorie(TestEnv.token + "_vet", null, null);
        enfant = cat.creerCategorie(TestEnv.token + "_chauss", racine, null);
        String t = TestEnv.token;
        produit1 = cat.creerProduit(t + " Sneaker rouge", "Chaussure de sport", "Nike", enfant, Map.of("couleur", "rouge", "taille", "42"));
        long p2 = cat.creerProduit(t + " Sneaker bleu", "Chaussure de sport", "Nike", enfant, Map.of("couleur", "bleu", "taille", "42"));
        long p3 = cat.creerProduit(t + " Sandale rouge", "Chaussure d'été", "Adidas", enfant, Map.of("couleur", "rouge", "taille", "40"));

        TestEnv.offres(vendeurA.session()).publier(produit1, new BigDecimal("20000"), EtatOffre.NEUF, 5, 1);
        TestEnv.offres(vendeurB.session()).publier(produit1, new BigDecimal("12000"), EtatOffre.OCCASION, 2, 1);
        TestEnv.offres(vendeurA.session()).publier(p2, new BigDecimal("25000"), EtatOffre.NEUF, 0, 0);
        TestEnv.offres(vendeurB.session()).publier(p3, new BigDecimal("8000"), EtatOffre.NEUF, 10, 1);
    }

    @AfterAll
    static void nettoyer() throws Exception { TestEnv.nettoyer(); }

    static CritereRecherche base() { return new CritereRecherche().texte(TestEnv.token); }

    @Test
    void EF09_rechercheTexteIsoleeParLeJeuDeDonnees() {
        assertEquals(4, recherche.rechercher(base()).total());
        assertEquals(3, recherche.rechercher(new CritereRecherche().texte(TestEnv.token + " sneaker")).total());   // tous les mots
        assertEquals(0, recherche.rechercher(new CritereRecherche().texte(TestEnv.token + " introuvable")).total());
    }

    @Test
    void EF10_filtresCombinables() {
        assertEquals(3, recherche.rechercher(base().attribut("couleur", "rouge")).total());
        assertEquals(2, recherche.rechercher(base().prix(new BigDecimal("10000"), new BigDecimal("21000"))).total());
        assertEquals(1, recherche.rechercher(base().marque("Adidas")).total());
        assertEquals(3, recherche.rechercher(base().disponibleSeulement(true)).total());                // p2 est à stock 0
        assertEquals(1, recherche.rechercher(base().etat(EtatOffre.OCCASION)).total());
        assertEquals(2, recherche.rechercher(base().boutique(vendeurB.boutiqueId())).total());
        // combinaison : rouge + Nike + disponible -> p1 chez A et chez B
        assertEquals(2, recherche.rechercher(base().attribut("couleur", "rouge").marque("Nike").disponibleSeulement(true)).total());
        // la catégorie racine inclut ses descendants
        assertEquals(4, recherche.rechercher(base().categorie(racine)).total());
        assertEquals(4, recherche.rechercher(base().categorie(enfant)).total());
        assertEquals(0, recherche.rechercher(base().noteMin(5)).total());                               // aucun avis
    }

    @Test
    void EF11_facettesAvecComptages_disjonctives() {
        ResultatRecherche r = recherche.rechercher(base());
        Map<String, Long> couleurs = comptages(r, "attr:couleur");
        assertEquals(3L, couleurs.get("rouge"));
        assertEquals(1L, couleurs.get("bleu"));
        assertEquals(3L, comptages(r, "marque").get("Nike"));
        assertEquals(1L, comptages(r, "marque").get("Adidas"));
        assertEquals(3L, comptages(r, "etat").get("NEUF"));
        assertEquals(1L, comptages(r, "etat").get("OCCASION"));
        assertEquals(new BigDecimal("8000"), r.prixMin().setScale(0));
        assertEquals(new BigDecimal("25000"), r.prixMax().setScale(0));

        // facette disjonctive : avec couleur=rouge coché, la facette couleur montre toujours « bleu »
        ResultatRecherche rouge = recherche.rechercher(base().attribut("couleur", "rouge"));
        assertEquals(1L, comptages(rouge, "attr:couleur").get("bleu"));
        // en revanche les autres facettes tiennent compte du filtre : une seule offre Adidas rouge
        assertEquals(1L, comptages(rouge, "marque").get("Adidas"));
        assertNull(comptages(rouge, "taille").get("xx"));
    }

    @Test
    void EF12_triEtPaginationObligatoire() {
        List<BigDecimal> croissant = recherche.rechercher(base().tri(Tri.PRIX_CROISSANT)).resultats().stream()
                .map(ResultatOffre::prix).toList();
        assertEquals(List.of(8000, 12000, 20000, 25000), croissant.stream().map(BigDecimal::intValue).toList());
        List<BigDecimal> decroissant = recherche.rechercher(base().tri(Tri.PRIX_DECROISSANT)).resultats().stream()
                .map(ResultatOffre::prix).toList();
        assertEquals(List.of(25000, 20000, 12000, 8000), decroissant.stream().map(BigDecimal::intValue).toList());

        ResultatRecherche page0 = recherche.rechercher(base().tri(Tri.PRIX_CROISSANT).taille(2).page(0));
        ResultatRecherche page1 = recherche.rechercher(base().tri(Tri.PRIX_CROISSANT).taille(2).page(1));
        assertEquals(2, page0.resultats().size());
        assertEquals(2, page1.resultats().size());
        assertEquals(4, page0.total());
        Set<Long> ids = page0.resultats().stream().map(ResultatOffre::offreId).collect(Collectors.toSet());
        page1.resultats().forEach(o -> assertFalse(ids.contains(o.offreId())));

        assertTrue(recherche.rechercher(base().taille(500)).resultats().size() <= RechercheService.TAILLE_MAX);   // taille plafonnée
        assertEquals(4, recherche.rechercher(base().tri(Tri.NOUVEAUTE)).resultats().size());
    }

    @Test
    void EF12_paginationParCurseur_sansDoublonNiTrou() {
        ResultatRecherche p1 = recherche.rechercher(base().tri(Tri.PRIX_CROISSANT).taille(2).avecTotal(false));
        assertEquals(-1, p1.total());
        assertNotNull(p1.curseurSuivant());
        ResultatRecherche p2 = recherche.rechercher(base().tri(Tri.PRIX_CROISSANT).taille(2).avecTotal(false).curseur(p1.curseurSuivant()));
        List<Integer> prix = new java.util.ArrayList<>();
        p1.resultats().forEach(o -> prix.add(o.prix().intValue()));
        p2.resultats().forEach(o -> prix.add(o.prix().intValue()));
        assertEquals(List.of(8000, 12000, 20000, 25000), prix);
        assertThrows(ValidationException.class, () -> recherche.rechercher(base().curseur(new Curseur(BigDecimal.ONE, 1))));   // pertinence
    }

    @Test
    void validationEtFicheProduit() {
        assertThrows(ValidationException.class, () -> recherche.rechercher(base().prix(new BigDecimal("500"), new BigDecimal("100"))));
        assertThrows(ValidationException.class, () -> recherche.rechercher(base().noteMin(9)));

        long offre = recherche.rechercher(base().marque("Adidas")).resultats().get(0).offreId();
        FicheOffre fiche = recherche.ficheOffre(offre);
        assertEquals("rouge", fiche.attributs().get("couleur"));
        assertEquals(10, fiche.stockDisponible());
        assertThrows(MetierException.class, () -> recherche.ficheOffre(999_999_999L));
    }

    @Test
    void suspensionDeBoutiqueRetireSesOffresDuCatalogue_etInvalideLeCache() {
        Acteur v = TestEnv.creerVendeurValide("rechC");
        CatalogueService cat = new CatalogueService(TestEnv.pool, TestEnv.adminSession, TestEnv.cdao, TestEnv.pdao);
        String mot = TestEnv.token + "zebre";
        long p = cat.creerProduit(mot + " test", "desc", "MarqueZ", enfant, Map.of());
        TestEnv.offres(v.session()).publier(p, new BigDecimal("1000"), EtatOffre.NEUF, 3, 1);

        assertEquals(1, recherche.rechercher(new CritereRecherche().texte(mot)).total());
        new BoutiqueService(TestEnv.pool, TestEnv.adminSession, TestEnv.bdao, TestEnv.udao).suspendre(v.boutiqueId());   // RG-01
        assertEquals(0, recherche.rechercher(new CritereRecherche().texte(mot)).total());
        assertTrue(CacheCatalogue.FACETTES.echecs() > 0);
    }

    private static Map<String, Long> comptages(ResultatRecherche r, String cle) {
        return r.facettes().stream().filter(f -> f.cle().equals(cle)).findFirst()
                .map(f -> f.valeurs().stream().collect(Collectors.toMap(ValeurFacette::libelle, ValeurFacette::nombre)))
                .orElse(Map.of());
    }
}
