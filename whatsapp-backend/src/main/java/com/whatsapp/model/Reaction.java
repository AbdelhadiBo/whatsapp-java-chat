package com.whatsapp.model;

import java.time.LocalDateTime;

public class Reaction {
    private int idReaction;
    private String emoji;
    private LocalDateTime dateReaction;
    private int idMsg;
    private int idUser;

    public Reaction() {}

    public int getIdReaction() { return idReaction; }
    public void setIdReaction(int idReaction) { this.idReaction = idReaction; }
    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public LocalDateTime getDateReaction() { return dateReaction; }
    public void setDateReaction(LocalDateTime dateReaction) { this.dateReaction = dateReaction; }
    public int getIdMsg() { return idMsg; }
    public void setIdMsg(int idMsg) { this.idMsg = idMsg; }
    public int getIdUser() { return idUser; }
    public void setIdUser(int idUser) { this.idUser = idUser; }
}
