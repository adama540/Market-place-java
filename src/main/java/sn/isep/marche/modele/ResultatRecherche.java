package sn.isep.marche.modele;

import java.math.BigDecimal;
import java.util.List;

/** total = -1 si non calculé (pagination par curseur). */
public record ResultatRecherche(List<ResultatOffre> resultats, long total, List<Facette> facettes,
                                BigDecimal prixMin, BigDecimal prixMax, int page, int taille, Curseur curseurSuivant) {}
