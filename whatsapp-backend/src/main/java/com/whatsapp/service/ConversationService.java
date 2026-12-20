package com.whatsapp.service;

import com.whatsapp.dao.*;
import com.whatsapp.model.Groupe;
import com.whatsapp.model.Utilisateur;

import java.sql.SQLException;
import java.util.*;

public class ConversationService {
    private final ConversationDAO conversationDAO;
    private final GroupeDAO groupeDAO;
    private final UtilisateurDAO utilisateurDAO;
    private final ContactDAO contactDAO;

    public ConversationService(ConversationDAO conversationDAO, GroupeDAO groupeDAO, UtilisateurDAO utilisateurDAO, ContactDAO contactDAO) {
        this.conversationDAO = conversationDAO;
        this.groupeDAO = groupeDAO;
        this.utilisateurDAO = utilisateurDAO;
        this.contactDAO = contactDAO;
    }

    public List<Map<String, Object>> listConversations(int userId) throws SQLException {
        return conversationDAO.listConversationsForUser(userId);
    }

    public Map<String, Object> getConversation(int idConversation, int requesterId) throws SQLException {
        requireParticipant(idConversation, requesterId);
        Map<String, Object> info = conversationDAO.getConversationInfo(idConversation, requesterId);
        if (info != null && "GROUPE".equalsIgnoreCase(String.valueOf(info.get("type")))) {
            info.put("membres", groupeDAO.listMembers(idConversation));
        }
        return info;
    }

    public int openPrivateConversation(int requesterId, String targetPhone) throws SQLException {
        Utilisateur target = utilisateurDAO.findByPhone(targetPhone);
        if (target == null) throw new IllegalArgumentException("Utilisateur cible introuvable");
        if (target.getIdUser() == requesterId) throw new IllegalArgumentException("Impossible de creer une conversation avec soi-meme");
        return conversationDAO.getOrCreatePrivateConversation(requesterId, target.getIdUser());
    }

    public Map<String, Object> createGroup(int creatorId, String nom, String description, List<Integer> memberIds) throws SQLException {
        if (nom == null || nom.isBlank()) throw new IllegalArgumentException("Nom du groupe requis");
        // creatorId comes from the authenticated server session (ClientHandler.userId after login).
        if (creatorId <= 0 || utilisateurDAO.findById(creatorId) == null) {
            throw new IllegalArgumentException("Utilisateur connecte invalide (id_user=" + creatorId + ")");
        }

        // Validate requested members up front so we never pass a non-existent id_user to the DAO/FK.
        List<Integer> safeMemberIds = new ArrayList<>();
        if (memberIds != null) {
            Set<Integer> seen = new HashSet<>();
            for (Integer id : memberIds) {
                if (id == null || id == creatorId) continue;
                if (!seen.add(id)) continue; // dedupe
                if (id <= 0 || utilisateurDAO.findById(id) == null) {
                    throw new IllegalArgumentException("Utilisateur introuvable pour id_user=" + id);
                }
                safeMemberIds.add(id);
            }
        }

        Groupe g = groupeDAO.createGroup(nom.trim(), description, null, creatorId, safeMemberIds);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("idGroupe", g.getIdGroupe());
        out.put("idConversation", g.getIdConversation());
        out.put("idConv", g.getIdConversation());
        out.put("nom", g.getNomGroupe());
        out.put("nomGroupe", g.getNomGroupe());
        out.put("description", g.getDescription());
        out.put("idCreateur", g.getIdUser());
        return out;
    }

    public void addGroupMember(int actorId, int idConversation, int userIdToAdd) throws SQLException {
        requireParticipant(idConversation, actorId);
        Groupe g = groupeDAO.findByConversation(idConversation);
        if (g == null) throw new IllegalArgumentException("Conversation de groupe introuvable");
        if (userIdToAdd <= 0 || utilisateurDAO.findById(userIdToAdd) == null) {
            throw new IllegalArgumentException("Utilisateur introuvable pour id_user=" + userIdToAdd);
        }
        groupeDAO.addMember(idConversation, userIdToAdd, "MEMBRE");
    }

    public void removeGroupMember(int actorId, int idConversation, int userIdToRemove) throws SQLException {
        requireParticipant(idConversation, actorId);
        Groupe g = groupeDAO.findByConversation(idConversation);
        if (g == null) throw new IllegalArgumentException("Conversation de groupe introuvable");
        if (actorId != userIdToRemove && actorId != g.getIdUser()) {
            throw new IllegalArgumentException("Seul le createur peut retirer un membre");
        }
        groupeDAO.removeMember(idConversation, userIdToRemove);
    }

    public List<Map<String, Object>> listGroupMembers(int requesterId, int idConversation) throws SQLException {
        requireParticipant(idConversation, requesterId);
        return groupeDAO.listMembers(idConversation);
    }

    public List<Map<String, Object>> listContacts(int userId) throws SQLException {
        return contactDAO.listContactsWithUser(userId);
    }

    public Map<String, Object> addContact(int userId, String phone, String nomAffiche) throws SQLException {
        Utilisateur target = utilisateurDAO.findByPhone(phone);
        if (target == null) throw new IllegalArgumentException("Utilisateur introuvable");
        if (target.getIdUser() == userId) throw new IllegalArgumentException("Impossible de s'ajouter soi-meme");
        String display = (nomAffiche == null || nomAffiche.isBlank()) ? target.getPseudo() : nomAffiche.trim();
        contactDAO.addContact(userId, target.getIdUser(), display);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("idUserContact", target.getIdUser());
        out.put("numeroTel", target.getNumeroTel());
        out.put("pseudo", target.getPseudo());
        out.put("nomAffiche", display);
        return out;
    }

    public void blockContact(int userId, String phone, boolean blocked) throws SQLException {
        Utilisateur target = utilisateurDAO.findByPhone(phone);
        if (target == null) throw new IllegalArgumentException("Utilisateur introuvable");
        contactDAO.setBlocked(userId, target.getIdUser(), blocked);
    }

    public void requireParticipant(int idConversation, int userId) throws SQLException {
        if (!conversationDAO.isParticipant(idConversation, userId)) {
            throw new IllegalArgumentException("Acces refuse: non membre de la conversation");
        }
    }
}
