package com.whatsapp.model;

import java.time.LocalDateTime;

public class Notification {
    private int idNotification;
    private String titre;
    private String corps;
    private boolean estLue;
    private LocalDateTime dateCreation;
    private int idUser;
    private Integer idMessage;

    public int getIdNotification() { return idNotification; }
    public void setIdNotification(int idNotification) { this.idNotification = idNotification; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getCorps() { return corps; }
    public void setCorps(String corps) { this.corps = corps; }
    public boolean isEstLue() { return estLue; }
    public void setEstLue(boolean estLue) { this.estLue = estLue; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
    public Integer getIdMessage() { return idMessage; }
    public void setIdMessage(Integer idMessage) { this.idMessage = idMessage; }
}
