package sn.isep.marche.modele;

public class Adresse {
    private long id;
    private long utilisateurId;
    private String ligne;
    private String ville;
    private String telephone;
    private boolean parDefaut;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(long v) { this.utilisateurId = v; }
    public String getLigne() { return ligne; }
    public void setLigne(String ligne) { this.ligne = ligne; }
    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String t) { this.telephone = t; }
    public boolean isParDefaut() { return parDefaut; }
    public void setParDefaut(boolean p) { this.parDefaut = p; }
}
