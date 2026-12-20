package com.whatsapp.service;

import com.whatsapp.dao.ConversationDAO;
import com.whatsapp.dao.MessageDAO;
import com.whatsapp.dao.NotificationDAO;
import com.whatsapp.dao.UtilisateurDAO;
import com.whatsapp.model.Message;
import com.whatsapp.model.Utilisateur;

import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;

public class MessageService {
    private final MessageDAO messageDAO;
    private final ConversationDAO conversationDAO;
    private final NotificationDAO notificationDAO;
    private final UtilisateurDAO utilisateurDAO;
    private final Path uploadDir;

    public MessageService(MessageDAO messageDAO, ConversationDAO conversationDAO, NotificationDAO notificationDAO, UtilisateurDAO utilisateurDAO) {
        this.messageDAO = messageDAO;
        this.conversationDAO = conversationDAO;
        this.notificationDAO = notificationDAO;
        this.utilisateurDAO = utilisateurDAO;
        this.uploadDir = Paths.get("uploads");
        try { Files.createDirectories(uploadDir); } catch (IOException ignored) {}
    }

    public Map<String, Object> sendText(int senderId, int idConversation, String contenu, Integer replyTo) throws SQLException {
        requireMember(senderId, idConversation);
        if (contenu == null || contenu.isBlank()) throw new IllegalArgumentException("Message vide");
        Message m = new Message();
        m.setContenu(contenu);
        m.setTypeMessage("TEXTE");
        m.setIdUser(senderId);
        m.setIdConversation(idConversation);
        m.setMessageParentIdMessage(replyTo);
        Message saved = messageDAO.insert(m);
        Map<String, Object> out = toPayload(saved);
        createMessageNotifications(senderId, idConversation, saved, "Nouveau message");
        return out;
    }

    public Map<String, Object> sendAttachment(int senderId, int idConversation, String typeMsg, String nomFichier, String base64Data, String caption, Integer replyTo) throws Exception {
        requireMember(senderId, idConversation);
        if (nomFichier == null || nomFichier.isBlank()) throw new IllegalArgumentException("nomFichier requis");
        String safeName = System.currentTimeMillis() + "_" + sanitizeFileName(nomFichier);
        Path target = uploadDir.resolve(safeName).normalize();
        Files.createDirectories(target.getParent());
        byte[] bytes = (base64Data == null || base64Data.isBlank()) ? new byte[0] : Base64.getDecoder().decode(base64Data);
        Files.write(target, bytes);

        Message m = new Message();
        m.setContenu(caption);
        m.setTypeMessage(normalizeType(typeMsg));
        m.setIdUser(senderId);
        m.setIdConversation(idConversation);
        m.setMessageParentIdMessage(replyTo);
        Message saved = messageDAO.insert(m);
        if (saved != null) {
            messageDAO.insertAttachment(saved.getIdMessage(), nomFichier, target.toString().replace('\\', '/'), bytes.length, guessMime(nomFichier, typeMsg));
            // reload to include attachment fields
            Message reloaded = messageDAO.findById(saved.getIdMessage());
            if (reloaded != null) saved = reloaded;
        }
        Map<String, Object> out = toPayload(saved);
        createMessageNotifications(senderId, idConversation, saved, "Piece jointe: " + nomFichier);
        return out;
    }

    public List<Map<String, Object>> history(int requesterId, int idConversation, int limit, int offset) throws SQLException {
        requireMember(requesterId, idConversation);
        if (limit <= 0 || limit > 200) limit = 50;
        if (offset < 0) offset = 0;
        List<Map<String, Object>> msgs = messageDAO.listByConversation(idConversation, limit, offset);
        for (Map<String, Object> msg : msgs) {
            int idMsg = ((Number) msg.get("idMessage")).intValue();
            msg.put("reactions", messageDAO.listReactions(idMsg));
        }
        return msgs;
    }

    public Map<String, Object> editMessage(int userId, int idMessage, String newContent) throws SQLException {
        if (newContent == null || newContent.isBlank()) throw new IllegalArgumentException("Contenu vide");
        Integer convId = messageDAO.getConversationIdForMessage(idMessage);
        if (convId == null) throw new IllegalArgumentException("Message introuvable");
        requireMember(userId, convId);
        boolean ok = messageDAO.updateContent(idMessage, userId, newContent);
        if (!ok) throw new IllegalArgumentException("Modification impossible (pas auteur ou message supprime)");
        Message m = messageDAO.findById(idMessage);
        return toPayload(m);
    }

    public Map<String, Object> deleteMessage(int userId, int idMessage) throws SQLException {
        Integer convId = messageDAO.getConversationIdForMessage(idMessage);
        if (convId == null) throw new IllegalArgumentException("Message introuvable");
        requireMember(userId, convId);
        boolean ok = messageDAO.softDelete(idMessage, userId);
        if (!ok) throw new IllegalArgumentException("Suppression impossible");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("idMessage", idMessage);
        out.put("idMsg", idMessage);
        out.put("idConversation", convId);
        out.put("idConv", convId);
        out.put("estSupprime", true);
        return out;
    }

    public Map<String, Object> react(int userId, int idMessage, String emoji) throws SQLException {
        Integer convId = messageDAO.getConversationIdForMessage(idMessage);
        if (convId == null) throw new IllegalArgumentException("Message introuvable");
        requireMember(userId, convId);
        if (emoji == null || emoji.isBlank()) throw new IllegalArgumentException("Emoji requis");
        messageDAO.addReaction(idMessage, userId, emoji.trim());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("idMessage", idMessage);
        out.put("idMsg", idMessage);
        out.put("idConversation", convId);
        out.put("idConv", convId);
        out.put("idUser", userId);
        out.put("emoji", emoji.trim());
        out.put("reactions", messageDAO.listReactions(idMessage));
        Message m = messageDAO.findById(idMessage);
        if (m != null && m.getIdUser() != userId) {
            Utilisateur actor = utilisateurDAO.findById(userId);
            String who = actor != null ? actor.getPseudo() : ("User " + userId);
            notificationDAO.create(m.getIdUser(), "REACTION", who + " a reagit: " + emoji, idMessage);
        }
        return out;
    }

    public Map<String, Object> unreact(int userId, int idMessage) throws SQLException {
        Integer convId = messageDAO.getConversationIdForMessage(idMessage);
        if (convId == null) throw new IllegalArgumentException("Message introuvable");
        requireMember(userId, convId);
        messageDAO.removeReaction(idMessage, userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("idMessage", idMessage);
        out.put("idMsg", idMessage);
        out.put("idConversation", convId);
        out.put("idConv", convId);
        out.put("idUser", userId);
        out.put("reactions", messageDAO.listReactions(idMessage));
        return out;
    }

    public List<Integer> participantsForConversation(int idConversation) throws SQLException {
        return conversationDAO.getParticipantIds(idConversation);
    }

    private void requireMember(int userId, int idConversation) throws SQLException {
        if (!conversationDAO.isParticipant(idConversation, userId)) {
            throw new IllegalArgumentException("Acces refuse: non membre de la conversation");
        }
    }

    private void createMessageNotifications(int senderId, int idConversation, Message saved, String prefix) throws SQLException {
        if (saved == null) return;
        List<Integer> participants = conversationDAO.getParticipantIds(idConversation);
        Utilisateur sender = utilisateurDAO.findById(senderId);
        String senderName = sender != null ? sender.getPseudo() : ("User " + senderId);
        for (Integer uid : participants) {
            if (uid == null || uid == senderId) continue;
            notificationDAO.create(uid, "MESSAGE", senderName + ": " + trim(prefix, 120), saved.getIdMessage());
        }
    }

    private Map<String, Object> toPayload(Message m) throws SQLException {
        Map<String, Object> out = new LinkedHashMap<>();
        if (m == null) return out;
        out.put("idMessage", m.getIdMessage());
        out.put("idMsg", m.getIdMessage());
        out.put("contenu", m.getContenu());
        out.put("typeMessage", m.getTypeMessage());
        out.put("typeMsg", m.getTypeMessage());
        out.put("dateEnvoi", m.getDateEnvoi() == null ? null : m.getDateEnvoi().toString());
        out.put("estModifie", m.isEstModifie());
        out.put("estSupprime", m.isEstSupprime());
        out.put("idMsgReponse", m.getMessageParentIdMessage());
        out.put("messageParentIdMessage", m.getMessageParentIdMessage());
        out.put("idUser", m.getIdUser());
        out.put("idConversation", m.getIdConversation());
        out.put("idConv", m.getIdConversation());
        out.put("cheminFichier", m.getCheminFichier());
        out.put("nomFichier", m.getNomFichier());
        Utilisateur u = utilisateurDAO.findById(m.getIdUser());
        out.put("senderPseudo", u != null ? u.getPseudo() : null);
        out.put("reactions", messageDAO.listReactions(m.getIdMessage()));
        return out;
    }

    private static String normalizeType(String t) {
        if (t == null) return "FICHIER";
        String up = t.trim().toUpperCase();
        switch (up) {
            case "TEXTE": case "IMAGE": case "VIDEO": case "AUDIO": case "FICHIER": return up;
            default: return "FICHIER";
        }
    }
    private static String sanitizeFileName(String name) { return name.replaceAll("[^a-zA-Z0-9._-]", "_"); }
    private static String trim(String s, int max) { if (s == null) return null; return s.length() <= max ? s : s.substring(0, max); }
    private static String guessMime(String name, String type) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        if (n.endsWith(".pdf")) return "application/pdf";
        if ("IMAGE".equalsIgnoreCase(type)) return "image/*";
        if ("VIDEO".equalsIgnoreCase(type)) return "video/*";
        if ("AUDIO".equalsIgnoreCase(type)) return "audio/*";
        return "application/octet-stream";
    }
}
