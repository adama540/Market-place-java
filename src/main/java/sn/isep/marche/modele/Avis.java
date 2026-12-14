package sn.isep.marche.modele;

import java.time.LocalDateTime;

public class Avis {
    private long id;
    private long ligneCommandeId;
    private long offreId;
    private long clientId;
    private int note;
    private String commentaire;
    private LocalDateTime date;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getLigneCommandeId() { return ligneCommandeId; }
    public void setLigneCommandeId(long v) { this.ligneCommandeId = v; }
    public long getOffreId() { return offreId; }
    public void setOffreId(long v) { this.offreId = v; }
    public long getClientId() { return clientId; }
    public void setClientId(long v) { this.clientId = v; }
    public int getNote() { return note; }
    public void setNote(int note) { this.note = note; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String c) { this.commentaire = c; }
    public LocalDateTime getDate() { return date; }
    public void setDate(LocalDateTime d) { this.date = d; }
}
