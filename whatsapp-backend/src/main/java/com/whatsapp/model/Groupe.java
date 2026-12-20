package com.whatsapp.model;

import java.time.LocalDateTime;

public class Groupe {
    private int idGroupe;
    private String nomGroupe;
    private String description;
    private String photoGroupe;
    private LocalDateTime dateCreationGroupe;
    private int idConversation;
    private int idUser; // createur

    public int getIdGroupe() { return idGroupe; }
    public void setIdGroupe(int idGroupe) { this.idGroupe = idGroupe; }
    public String getNomGroupe() { return nomGroupe; }
    public void setNomGroupe(String nomGroupe) { this.nomGroupe = nomGroupe; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPhotoGroupe() { return photoGroupe; }
    public void setPhotoGroupe(String photoGroupe) { this.photoGroupe = photoGroupe; }
    public LocalDateTime getDateCreationGroupe() { return dateCreationGroupe; }
    public void setDateCreationGroupe(LocalDateTime dateCreationGroupe) { this.dateCreationGroupe = dateCreationGroupe; }
    public int getIdConversation() { return idConversation; }
    public void setIdConversation(int idConversation) { this.idConversation = idConversation; }
    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
}
