package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;
import com.whatsapp.model.Message;

import java.sql.*;
import java.util.*;

public class MessageDAO {

    public Message insert(Message m) throws SQLException {
        // Matches patched schema: MESSAGE has est_modifie, nullable parent, DATETIME date_envoi
        String sql = "INSERT INTO MESSAGE(contenu,type_message,est_supprime,est_modifie,date_envoi,date_modif,id_user,id_conversation,MESSAGE_parent_id_message) " +
                "VALUES (?,?,0,0,NOW(),NULL,?,?,?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, m.getContenu());
            ps.setString(2, m.getTypeMessage() == null ? "TEXTE" : m.getTypeMessage());
            ps.setInt(3, m.getIdUser());
            ps.setInt(4, m.getIdConversation());
            if (m.getMessageParentIdMessage() == null) ps.setNull(5, Types.INTEGER); else ps.setInt(5, m.getMessageParentIdMessage());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return findById(rs.getInt(1));
            }
        }
        return null;
    }

    public void insertAttachment(int idMessage, String nomFichier, String chemin, long taille, String mime) throws SQLException {
        String sql = "INSERT INTO PIECE_JOINTE(nom_fichier, chemin_stockage, taille_piece_jointe, date_ajout, type_mime, id_message) VALUES (?,?,?,NOW(),?,?)";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, nomFichier);
            ps.setString(2, chemin);
            ps.setLong(3, taille);
            ps.setString(4, mime);
            ps.setInt(5, idMessage);
            ps.executeUpdate();
        }
    }

    public Message findById(int idMessage) throws SQLException {
        String sql = "SELECT m.*, u.pseudo AS sender_pseudo, pj.nom_fichier, pj.chemin_stockage " +
                "FROM MESSAGE m JOIN UTILISATEUR u ON u.id_user=m.id_user " +
                "LEFT JOIN PIECE_JOINTE pj ON pj.id_message=m.id_message " +
                "WHERE m.id_message=? ORDER BY pj.id_piece_jointe DESC LIMIT 1";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idMessage);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public List<Map<String, Object>> listByConversation(int idConv, int limit, int offset) throws SQLException {
        String sql = "SELECT m.*, u.pseudo AS sender_pseudo, " +
                "pj.nom_fichier, pj.chemin_stockage, pj.type_mime, " +
                "rm.contenu AS reply_contenu, ru.pseudo AS reply_sender " +
                "FROM MESSAGE m " +
                "JOIN UTILISATEUR u ON u.id_user=m.id_user " +
                "LEFT JOIN PIECE_JOINTE pj ON pj.id_message=m.id_message " +
                "LEFT JOIN MESSAGE rm ON rm.id_message=m.MESSAGE_parent_id_message " +
                "LEFT JOIN UTILISATEUR ru ON ru.id_user=rm.id_user " +
                "WHERE m.id_conversation=? " +
                "ORDER BY m.date_envoi ASC, m.id_message ASC " +
                "LIMIT ? OFFSET ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConv);
            ps.setInt(2, limit);
            ps.setInt(3, offset);
            List<Map<String, Object>> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(mapToMap(rs));
            }
            return out;
        }
    }

    public boolean updateContent(int idMessage, int idUser, String newContent) throws SQLException {
        String sql = "UPDATE MESSAGE SET contenu=?, est_modifie=1, date_modif=NOW() WHERE id_message=? AND id_user=? AND est_supprime=0";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newContent);
            ps.setInt(2, idMessage);
            ps.setInt(3, idUser);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean softDelete(int idMessage, int idUser) throws SQLException {
        String sql = "UPDATE MESSAGE SET est_supprime=1, contenu=NULL, date_modif=NOW() WHERE id_message=? AND id_user=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idMessage);
            ps.setInt(2, idUser);
            return ps.executeUpdate() > 0;
        }
    }

    public Integer getConversationIdForMessage(int idMessage) throws SQLException {
        String sql = "SELECT id_conversation FROM MESSAGE WHERE id_message=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idMessage);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : null; }
        }
    }

    public boolean addReaction(int idMessage, int idUser, String emoji) throws SQLException {
        // Patched schema stores reaction per message/user in REACTION table
        String sql = "INSERT INTO REACTION(emoji, date_reaction, id_message, id_user) VALUES (?,NOW(),?,?) " +
                "ON DUPLICATE KEY UPDATE emoji=VALUES(emoji), date_reaction=NOW()";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, emoji);
            ps.setInt(2, idMessage);
            ps.setInt(3, idUser);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean removeReaction(int idMessage, int idUser) throws SQLException {
        String sql = "DELETE FROM REACTION WHERE id_message=? AND id_user=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idMessage); ps.setInt(2, idUser);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Map<String, Object>> listReactions(int idMessage) throws SQLException {
        String sql = "SELECT r.*, u.pseudo FROM REACTION r JOIN UTILISATEUR u ON u.id_user=r.id_user WHERE r.id_message=? ORDER BY r.date_reaction";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idMessage);
            List<Map<String, Object>> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("idReaction", rs.getInt("id_reaction"));
                    m.put("emoji", rs.getString("emoji"));
                    m.put("idMessage", rs.getInt("id_message"));
                    m.put("idMsg", rs.getInt("id_message"));
                    m.put("idUser", rs.getInt("id_user"));
                    m.put("pseudo", rs.getString("pseudo"));
                    m.put("dateReaction", String.valueOf(rs.getTimestamp("date_reaction")));
                    out.add(m);
                }
            }
            return out;
        }
    }

    private Message map(ResultSet rs) throws SQLException {
        Message m = new Message();
        m.setIdMessage(rs.getInt("id_message"));
        m.setContenu(rs.getString("contenu"));
        m.setTypeMessage(rs.getString("type_message"));
        m.setEstSupprime(rs.getBoolean("est_supprime"));
        m.setEstModifie(getBoolSafe(rs, "est_modifie"));
        m.setDateEnvoi(getTs(rs, "date_envoi"));
        m.setDateModif(getTs(rs, "date_modif"));
        m.setIdUser(rs.getInt("id_user"));
        m.setIdConversation(rs.getInt("id_conversation"));
        int rep = rs.getInt("MESSAGE_parent_id_message");
        m.setMessageParentIdMessage(rs.wasNull() ? null : rep);
        m.setNomFichier(getStringSafe(rs, "nom_fichier"));
        m.setCheminFichier(getStringSafe(rs, "chemin_stockage"));
        return m;
    }

    private Map<String, Object> mapToMap(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("idMessage", rs.getInt("id_message"));
        m.put("idMsg", rs.getInt("id_message"));
        m.put("contenu", rs.getString("contenu"));
        m.put("typeMessage", rs.getString("type_message"));
        m.put("typeMsg", rs.getString("type_message"));
        Timestamp ts = getTsRaw(rs, "date_envoi");
        m.put("dateEnvoi", ts == null ? null : ts.toString());
        m.put("estSupprime", rs.getBoolean("est_supprime"));
        m.put("estModifie", getBoolSafe(rs, "est_modifie"));
        int rep = rs.getInt("MESSAGE_parent_id_message");
        m.put("idMsgReponse", rs.wasNull() ? null : rep);
        m.put("messageParentIdMessage", rs.wasNull() ? null : rep);
        m.put("idUser", rs.getInt("id_user"));
        m.put("idConversation", rs.getInt("id_conversation"));
        m.put("idConv", rs.getInt("id_conversation"));
        m.put("cheminFichier", getStringSafe(rs, "chemin_stockage"));
        m.put("nomFichier", getStringSafe(rs, "nom_fichier"));
        m.put("senderPseudo", rs.getString("sender_pseudo"));
        m.put("replyContenu", getStringSafe(rs, "reply_contenu"));
        m.put("replySender", getStringSafe(rs, "reply_sender"));
        return m;
    }

    private static boolean getBoolSafe(ResultSet rs, String col) {
        try { return rs.getBoolean(col); } catch (SQLException e) { return false; }
    }
    private static String getStringSafe(ResultSet rs, String col) {
        try { return rs.getString(col); } catch (SQLException e) { return null; }
    }
    private static java.time.LocalDateTime getTs(ResultSet rs, String col) {
        Timestamp ts = getTsRaw(rs, col);
        return ts == null ? null : ts.toLocalDateTime();
    }
    private static Timestamp getTsRaw(ResultSet rs, String col) {
        try { return rs.getTimestamp(col); } catch (Exception ignored) {}
        try {
            String s = rs.getString(col);
            if (s == null || s.isBlank()) return null;
            s = s.trim().replace(' ', 'T');
            if (s.length() == 10) s = s + "T00:00:00";
            return Timestamp.valueOf(s.replace('T', ' ').substring(0, 19));
        } catch (Exception ignored) { return null; }
    }
}
