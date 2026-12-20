package com.whatsapp.model;

import java.time.LocalDateTime;

public class Conversation {
    private int idConversation;
    private String typeConv; // PRIVEE or GROUPE
    private LocalDateTime dateCreationConversation;
    private LocalDateTime dateMajConversation;

    public Conversation() {}
    public int getIdConversation() { return idConversation; }
    public void setIdConversation(int idConversation) { this.idConversation = idConversation; }
    public String getTypeConv() { return typeConv; }
    public void setTypeConv(String typeConv) { this.typeConv = typeConv; }
    public LocalDateTime getDateCreationConversation() { return dateCreationConversation; }
    public void setDateCreationConversation(LocalDateTime dateCreationConversation) { this.dateCreationConversation = dateCreationConversation; }
    public LocalDateTime getDateMajConversation() { return dateMajConversation; }
    public void setDateMajConversation(LocalDateTime dateMajConversation) { this.dateMajConversation = dateMajConversation; }
}
