package sn.isep.marche.modele;

public class AdresseLivraison {
    private Long id;
    private Long utilisateurId;
    private String libelle;
    private String rue;
    private String ville;
    private String codePostal;
    private String pays;
    private boolean parDefaut;

    public AdresseLivraison() {
    }

    public AdresseLivraison(Long id, Long utilisateurId, String libelle, String rue, String ville, String codePostal, String pays, boolean parDefaut) {
        this.id = id;
        this.utilisateurId = utilisateurId;
        this.libelle = libelle;
        this.rue = rue;
        this.ville = ville;
        this.codePostal = codePostal;
        this.pays = pays;
        this.parDefaut = parDefaut;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(Long utilisateurId) { this.utilisateurId = utilisateurId; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getRue() { return rue; }
    public void setRue(String rue) { this.rue = rue; }

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getCodePostal() { return codePostal; }
    public void setCodePostal(String codePostal) { this.codePostal = codePostal; }

    public String getPays() { return pays; }
    public void setPays(String pays) { this.pays = pays; }

    public boolean isParDefaut() { return parDefaut; }
    public void setParDefaut(boolean parDefaut) { this.parDefaut = parDefaut; }
}