package com.whatsapp.model;

import java.time.LocalDateTime;

public class Utilisateur {
    private int idUser;
    private String numeroTel;
    private String pseudo;
    private String photoProfil;
    private String statut;
    private boolean estEnLigne;
    private String motDePasseHash;
    private LocalDateTime dateCreationUtilisateur;
    private LocalDateTime derniereConnexion;

    public Utilisateur() {}

    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
    public String getNumeroTel() { return numeroTel; }
    public void setNumeroTel(String numeroTel) { this.numeroTel = numeroTel; }
    public String getPseudo() { return pseudo; }
    public void setPseudo(String pseudo) { this.pseudo = pseudo; }
    public String getPhotoProfil() { return photoProfil; }
    public void setPhotoProfil(String photoProfil) { this.photoProfil = photoProfil; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
    public boolean isEstEnLigne() { return estEnLigne; }
    public void setEstEnLigne(boolean estEnLigne) { this.estEnLigne = estEnLigne; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String motDePasseHash) { this.motDePasseHash = motDePasseHash; }
    public LocalDateTime getDateCreationUtilisateur() { return dateCreationUtilisateur; }
    public void setDateCreationUtilisateur(LocalDateTime dateCreationUtilisateur) { this.dateCreationUtilisateur = dateCreationUtilisateur; }
    public LocalDateTime getDerniereConnexion() { return derniereConnexion; }
    public void setDerniereConnexion(LocalDateTime derniereConnexion) { this.derniereConnexion = derniereConnexion; }
}
