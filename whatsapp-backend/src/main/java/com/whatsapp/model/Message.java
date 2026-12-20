package com.whatsapp.model;

import java.time.LocalDateTime;

public class Message {
    private int idMessage;
    private String contenu;
    private String typeMessage; // TEXTE, IMAGE, VIDEO, AUDIO, FICHIER
    private boolean estSupprime;
    private boolean estModifie;
    private LocalDateTime dateEnvoi;
    private LocalDateTime dateModif;
    private int idUser;
    private int idConversation;
    private Integer messageParentIdMessage;

    // attachment fields (from PIECE_JOINTE) for transport convenience
    private String cheminFichier;
    private String nomFichier;

    public int getIdMessage() { return idMessage; }
    public void setIdMessage(int idMessage) { this.idMessage = idMessage; }
    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
    public String getTypeMessage() { return typeMessage; }
    public void setTypeMessage(String typeMessage) { this.typeMessage = typeMessage; }
    public boolean isEstSupprime() { return estSupprime; }
    public void setEstSupprime(boolean estSupprime) { this.estSupprime = estSupprime; }
    public boolean isEstModifie() { return estModifie; }
    public void setEstModifie(boolean estModifie) { this.estModifie = estModifie; }
    public LocalDateTime getDateEnvoi() { return dateEnvoi; }
    public void setDateEnvoi(LocalDateTime dateEnvoi) { this.dateEnvoi = dateEnvoi; }
    public LocalDateTime getDateModif() { return dateModif; }
    public void setDateModif(LocalDateTime dateModif) { this.dateModif = dateModif; }
    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
    public int getIdConversation() { return idConversation; }
    public void setIdConversation(int idConversation) { this.idConversation = idConversation; }
    public Integer getMessageParentIdMessage() { return messageParentIdMessage; }
    public void setMessageParentIdMessage(Integer messageParentIdMessage) { this.messageParentIdMessage = messageParentIdMessage; }
    public String getCheminFichier() { return cheminFichier; }
    public void setCheminFichier(String cheminFichier) { this.cheminFichier = cheminFichier; }
    public String getNomFichier() { return nomFichier; }
    public void setNomFichier(String nomFichier) { this.nomFichier = nomFichier; }
}
