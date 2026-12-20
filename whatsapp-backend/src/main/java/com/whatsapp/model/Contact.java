package com.whatsapp.model;

import java.time.LocalDateTime;

public class Contact {
    private int idContact;
    private String nomContact;
    private boolean estBloque;
    private boolean estFavori;
    private LocalDateTime dateAjoutContact;
    private int idUser;
    private int idUserContact;

    public int getIdContact() { return idContact; }
    public void setIdContact(int idContact) { this.idContact = idContact; }
    public String getNomContact() { return nomContact; }
    public void setNomContact(String nomContact) { this.nomContact = nomContact; }
    public boolean isEstBloque() { return estBloque; }
    public void setEstBloque(boolean estBloque) { this.estBloque = estBloque; }
    public boolean isEstFavori() { return estFavori; }
    public void setEstFavori(boolean estFavori) { this.estFavori = estFavori; }
    public LocalDateTime getDateAjoutContact() { return dateAjoutContact; }
    public void setDateAjoutContact(LocalDateTime dateAjoutContact) { this.dateAjoutContact = dateAjoutContact; }
    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
    public int getIdUserContact() { return idUserContact; }
    public void setIdUserContact(int idUserContact) { this.idUserContact = idUserContact; }
}
