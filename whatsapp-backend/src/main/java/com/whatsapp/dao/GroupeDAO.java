package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;
import com.whatsapp.model.Groupe;

import java.sql.*;
import java.util.*;

public class GroupeDAO {
    private final ConversationDAO conversationDAO = new ConversationDAO();

    public Groupe createGroup(String nom, String description, String photo, int idCreateur, List<Integer> memberIds) throws SQLException {
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean old = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                // Validate creator (logged-in user id) before any insert.
                requireUserExists(c, idCreateur, "createur");

                int idConv = conversationDAO.createConversation("GROUPE", c);

                // 1) Create the GROUPE row first: MEMBRE_GROUPE.id_groupe has a FK to GROUPE.
                String sql = "INSERT INTO GROUPE(nom_groupe, description, photo_groupe, date_creation_groupe, id_conversation, id_user) VALUES (?,?,?,NOW(),?,?)";
                int groupId;
                try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, nom);
                    ps.setString(2, description);
                    ps.setString(3, photo);
                    ps.setInt(4, idConv);
                    ps.setInt(5, idCreateur);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("Creating group failed: no generated id_groupe returned");
                        }
                        groupId = rs.getInt(1);
                    }
                }
                if (groupId <= 0) {
                    throw new SQLException("Creating group failed: invalid generated id_groupe=" + groupId);
                }

                // 2) Add creator as conversation participant + group member (group now exists).
                conversationDAO.addParticipant(idConv, idCreateur, "ADMIN", c);
                insertMembreGroupe(c, groupId, idCreateur, "ADMIN");

                // 3) Add other members after the group row exists.
                if (memberIds != null) {
                    for (Integer id : memberIds) {
                        if (id == null || id == idCreateur) continue;
                        requireUserExists(c, id, "membre");
                        conversationDAO.addParticipant(idConv, id, "MEMBRE", c);
                        insertMembreGroupe(c, groupId, id, "MEMBRE");
                    }
                }

                c.commit();
                return findById(groupId);
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(old);
            }
        }
    }

    private void insertMembreGroupe(Connection c, int idGroupe, int idUser, String role) throws SQLException {
        if (idGroupe <= 0) {
            throw new SQLException("Cannot insert MEMBRE_GROUPE: invalid id_groupe=" + idGroupe);
        }
        if (idUser <= 0) {
            throw new SQLException("Cannot insert MEMBRE_GROUPE: invalid id_user=" + idUser);
        }
        String sql = "INSERT INTO MEMBRE_GROUPE(role_membre, date_adhesion, est_actif, id_groupe, id_user) VALUES (?,?,1,?,?) " +
                "ON DUPLICATE KEY UPDATE est_actif=1, role_membre=VALUES(role_membre)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, (role == null || role.isBlank()) ? "MEMBRE" : role);
            ps.setTimestamp(2, new Timestamp(System.currentTimeMillis()));
            ps.setInt(3, idGroupe); // FK -> GROUPE.id_groupe (must exist)
            ps.setInt(4, idUser);   // FK -> UTILISATEUR.id_user
            ps.executeUpdate();
        }
    }

    public Groupe findById(int idGroupe) throws SQLException {
        String sql = "SELECT * FROM GROUPE WHERE id_groupe=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idGroupe);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public Groupe findByConversation(int idConv) throws SQLException {
        String sql = "SELECT * FROM GROUPE WHERE id_conversation=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConv);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public boolean addMember(int idConv, int idUser, String role) throws SQLException {
        Groupe g = findByConversation(idConv);
        if (g == null) throw new SQLException("Groupe introuvable pour conversation " + idConv);
        if (idUser <= 0) throw new SQLException("Cannot add group member: invalid id_user=" + idUser);
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean old = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                // Validate before insert to avoid FK_MEMBRE_GROUPE_UTILISATEUR / FK_PARTICIPE_UTILISATEUR.
                requireUserExists(c, idUser, "membre");
                conversationDAO.addParticipant(idConv, idUser, role, c);
                insertMembreGroupe(c, g.getIdGroupe(), idUser, role == null ? "MEMBRE" : role);
                c.commit();
                return true;
            } catch (SQLException e) { c.rollback(); throw e; } finally { c.setAutoCommit(old); }
        }
    }

    public boolean removeMember(int idConv, int idUser) throws SQLException {
        Groupe g = findByConversation(idConv);
        try (Connection c = DatabaseConnection.getConnection()) {
            boolean old = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM PARTICIPE WHERE id_conversation=? AND id_user=?")) {
                    ps.setInt(1, idConv); ps.setInt(2, idUser); ps.executeUpdate();
                }
                if (g != null) {
                    try (PreparedStatement ps = c.prepareStatement("UPDATE MEMBRE_GROUPE SET est_actif=0 WHERE id_groupe=? AND id_user=?")) {
                        ps.setInt(1, g.getIdGroupe()); ps.setInt(2, idUser); ps.executeUpdate();
                    }
                }
                c.commit();
                return true;
            } catch (SQLException e) { c.rollback(); throw e; } finally { c.setAutoCommit(old); }
        }
    }

    public List<Map<String, Object>> listMembers(int idConv) throws SQLException {
        String sql = "SELECT u.id_user,u.numero_tel,u.pseudo,u.photo_profil,u.statut,u.est_en_ligne," +
                "COALESCE(mg.role_membre,'MEMBRE') as role_membre " +
                "FROM PARTICIPE pc JOIN UTILISATEUR u ON u.id_user=pc.id_user " +
                "LEFT JOIN GROUPE g ON g.id_conversation=pc.id_conversation " +
                "LEFT JOIN MEMBRE_GROUPE mg ON mg.id_groupe=g.id_groupe AND mg.id_user=u.id_user " +
                "WHERE pc.id_conversation=? ORDER BY role_membre DESC, u.pseudo";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idConv);
            List<Map<String, Object>> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("idUser", rs.getInt("id_user"));
                    m.put("numeroTel", rs.getString("numero_tel"));
                    m.put("pseudo", rs.getString("pseudo"));
                    m.put("photoProfil", rs.getString("photo_profil"));
                    m.put("statut", rs.getString("statut"));
                    m.put("estEnLigne", rs.getBoolean("est_en_ligne"));
                    m.put("role", rs.getString("role_membre"));
                    out.add(m);
                }
            }
            return out;
        }
    }

    private Groupe map(ResultSet rs) throws SQLException {
        Groupe g = new Groupe();
        g.setIdGroupe(rs.getInt("id_groupe"));
        g.setNomGroupe(rs.getString("nom_groupe"));
        g.setDescription(rs.getString("description"));
        g.setPhotoGroupe(rs.getString("photo_groupe"));
        Timestamp ts = null;
        try { ts = rs.getTimestamp("date_creation_groupe"); } catch (Exception ignored) {}
        g.setDateCreationGroupe(ts == null ? null : ts.toLocalDateTime());
        g.setIdConversation(rs.getInt("id_conversation"));
        g.setIdUser(rs.getInt("id_user"));
        return g;
    }

    private static void requireUserExists(Connection c, int idUser, String label) throws SQLException {
        if (idUser <= 0) {
            throw new SQLException("Invalid " + label + " id_user=" + idUser + " (must reference UTILISATEUR.id_user)");
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM UTILISATEUR WHERE id_user = ?")) {
            ps.setInt(1, idUser);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Invalid " + label + " id_user=" + idUser + ": no matching UTILISATEUR row");
                }
            }
        }
    }

    private static void throwIfClosed(Connection c) throws SQLException { if (c == null || c.isClosed()) throw new SQLException("Connection closed"); }
}
