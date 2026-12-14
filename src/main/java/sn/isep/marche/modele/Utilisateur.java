package sn.isep.marche.modele;

public class Utilisateur {
    private long id;
    private String nom;
    private String email;
    private String motDePasseHash;
    private String sel;
    private String telephone;
    private Role role = Role.CLIENT;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String h) { this.motDePasseHash = h; }
    public String getSel() { return sel; }
    public void setSel(String sel) { this.sel = sel; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
}
