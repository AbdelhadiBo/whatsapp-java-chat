package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;

import java.sql.*;
import java.util.*;

public class ConversationDAO {

    public int createConversation(String typeConv, Connection c) throws SQLException {
        String sql = "INSERT INTO CONVERSATION(type_conv, date_creation_conversation, date_maj_conversation) VALUES (?,?,NOW())";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, typeConv);
            ps.setTimestamp(2, new Timestamp(System.currentTimeMillis()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { if (rs.next()) return rs.getInt(1); }
        }
        throw new SQLException("Failed to create conversation");
    }

    public void addParticipant(int idConversation, int idUser, String role, Connection c) throws SQLException {
        if (idUser <= 0) {
            throw new SQLException("Cannot add participant: invalid id_user=" + idUser);
        }
        if (idConversation <= 0) {
            throw new SQLException("Cannot add participant: invalid id_conversation=" + idConversation);
        }
        // PARTICIPE PK is (id_user, id_conversation). Use ON DUPLICATE KEY (not INSERT IGNORE)
        // so duplicate membership is idempotent but FK/other SQL errors are not silently swallowed.
        String sql = "INSERT INTO PARTICIPE(id_user, id_conversation) VALUES (?,?) " +
                "ON DUPLICATE KEY UPDATE id_user = VALUES(id_user)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser);          // FK -> UTILISATEUR.id_user
            ps.setInt(2, idConversation);  // FK -> CONVERSATION.id_conversation
            ps.executeUpdate();
        }
        // Group-role tracking is handled by GroupeDAO.insertMembreGroupe(...)
    }

    public boolean isParticipant(int idConversation, int idUser) throws SQLException {
        String sql = "SELECT 1 FROM PARTICIPE WHERE id_conversation=? AND id_user=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConversation); ps.setInt(2, idUser);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public Integer findPrivateConversation(int userA, int userB) throws SQLException {
        String sql = "SELECT c.id_conversation FROM CONVERSATION c " +
                "JOIN PARTICIPE p1 ON p1.id_conversation=c.id_conversation AND p1.id_user=? " +
                "JOIN PARTICIPE p2 ON p2.id_conversation=c.id_conversation AND p2.id_user=? " +
                "WHERE c.type_conv='PRIVEE' LIMIT 1";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userA); ps.setInt(2, userB);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : null; }
        }
    }

    public int getOrCreatePrivateConversation(int userA, int userB) throws SQLException {
        Integer existing = findPrivateConversation(userA, userB);
        if (existing != null) return existing;
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean old = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                int idConv = createConversation("PRIVEE", c);
                addParticipant(idConv, userA, "MEMBRE", c);
                addParticipant(idConv, userB, "MEMBRE", c);
                c.commit();
                return idConv;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(old);
            }
        }
    }

    public List<Integer> getParticipantIds(int idConversation) throws SQLException {
        String sql = "SELECT id_user FROM PARTICIPE WHERE id_conversation=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConversation);
            List<Integer> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(rs.getInt(1)); }
            return out;
        }
    }

    public List<Map<String, Object>> listConversationsForUser(int userId) throws SQLException {
        String sql = "SELECT c.id_conversation, c.type_conv, c.date_creation_conversation, c.date_maj_conversation, " +
                "g.id_groupe, g.nom_groupe, g.description, g.photo_groupe, " +
                "m.id_message AS last_msg_id, m.contenu AS last_contenu, m.type_message AS last_type, m.date_envoi AS last_date, m.id_user AS last_sender " +
                "FROM CONVERSATION c " +
                "JOIN PARTICIPE pc ON pc.id_conversation=c.id_conversation AND pc.id_user=? " +
                "LEFT JOIN GROUPE g ON g.id_conversation=c.id_conversation " +
                "LEFT JOIN MESSAGE m ON m.id_message = (SELECT m2.id_message FROM MESSAGE m2 WHERE m2.id_conversation=c.id_conversation ORDER BY m2.date_envoi DESC, m2.id_message DESC LIMIT 1) " +
                "ORDER BY COALESCE(m.date_envoi, c.date_maj_conversation, c.date_creation_conversation) DESC";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, userId);
            List<Map<String, Object>> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    int idConv = rs.getInt("id_conversation");
                    String type = rs.getString("type_conv");
                    m.put("idConversation", idConv);
                    m.put("idConv", idConv); // alias for frontend convenience
                    m.put("type", type);
                    m.put("typeConv", type);
                    m.put("dateCreation", String.valueOf(rs.getTimestamp("date_creation_conversation")));
                    if ("GROUPE".equalsIgnoreCase(type)) {
                        m.put("idGroupe", (Integer) rs.getObject("id_groupe"));
                        m.put("titre", rs.getString("nom_groupe"));
                        m.put("nomGroupe", rs.getString("nom_groupe"));
                        m.put("description", rs.getString("description"));
                        m.put("photo", rs.getString("photo_groupe"));
                    } else {
                        Map<String, Object> peer = findPeerForPrivate(idConv, userId, c);
                        m.put("titre", peer.getOrDefault("pseudo", "Conversation"));
                        m.put("peer", peer);
                        m.put("photo", peer.get("photoProfil"));
                    }
                    if (rs.getObject("last_msg_id") != null) {
                        Map<String, Object> last = new LinkedHashMap<>();
                        last.put("idMessage", rs.getInt("last_msg_id"));
                        last.put("idMsg", rs.getInt("last_msg_id"));
                        last.put("contenu", rs.getString("last_contenu"));
                        last.put("typeMessage", rs.getString("last_type"));
                        Timestamp ts = rs.getTimestamp("last_date");
                        last.put("dateEnvoi", ts == null ? null : ts.toString());
                        last.put("idUser", rs.getInt("last_sender"));
                        m.put("lastMessage", last);
                    }
                    out.add(m);
                }
            }
            return out;
        }
    }

    private Map<String, Object> findPeerForPrivate(int idConv, int userId, Connection c) throws SQLException {
        String sql = "SELECT u.id_user,u.numero_tel,u.pseudo,u.photo_profil,u.statut,u.est_en_ligne " +
                "FROM PARTICIPE pc JOIN UTILISATEUR u ON u.id_user=pc.id_user " +
                "WHERE pc.id_conversation=? AND pc.id_user<>? LIMIT 1";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConv); ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Object> m = new LinkedHashMap<>();
                if (rs.next()) {
                    m.put("idUser", rs.getInt("id_user"));
                    m.put("numeroTel", rs.getString("numero_tel"));
                    m.put("pseudo", rs.getString("pseudo"));
                    m.put("photoProfil", rs.getString("photo_profil"));
                    m.put("statut", rs.getString("statut"));
                    m.put("estEnLigne", rs.getBoolean("est_en_ligne"));
                }
                return m;
            }
        }
    }

    public Map<String, Object> getConversationInfo(int idConv, int requesterId) throws SQLException {
        String sql = "SELECT c.id_conversation,c.type_conv,c.date_creation_conversation,c.date_maj_conversation," +
                "g.id_groupe,g.nom_groupe,g.description,g.photo_groupe,g.id_user AS createur " +
                "FROM CONVERSATION c LEFT JOIN GROUPE g ON g.id_conversation=c.id_conversation WHERE c.id_conversation=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConv);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("idConversation", rs.getInt("id_conversation"));
                m.put("idConv", rs.getInt("id_conversation"));
                String type = rs.getString("type_conv");
                m.put("type", type);
                m.put("typeConv", type);
                m.put("dateCreation", String.valueOf(rs.getTimestamp("date_creation_conversation")));
                if ("GROUPE".equalsIgnoreCase(type)) {
                    m.put("idGroupe", rs.getInt("id_groupe"));
                    m.put("nom", rs.getString("nom_groupe"));
                    m.put("nomGroupe", rs.getString("nom_groupe"));
                    m.put("description", rs.getString("description"));
                    m.put("photoGroupe", rs.getString("photo_groupe"));
                    m.put("idCreateur", rs.getInt("createur"));
                } else {
                    m.put("peer", findPeerForPrivate(idConv, requesterId, c));
                }
                m.put("participants", getParticipantIds(idConv));
                return m;
            }
        }
    }

    public void touchConversation(int idConversation, Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE CONVERSATION SET date_maj_conversation=NOW() WHERE id_conversation=?")) {
            ps.setInt(1, idConversation);
            ps.executeUpdate();
        }
    }

    // Debug helper: confirms the participant row references an existing UTILISATEUR.id_user.
    public boolean participantRowExists(int idConversation, int idUser, Connection c) throws SQLException {
        String sql = "SELECT 1 FROM PARTICIPE WHERE id_conversation=? AND id_user=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConversation);
            ps.setInt(2, idUser);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }
}
