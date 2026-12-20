package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;
import com.whatsapp.model.Contact;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

public class ContactDAO {

    public Contact addContact(int idUser, int idUserContact, String nomAffiche) throws SQLException {
        // Patched schema: CONTACT has id_user_contact and nom_contact
        String sql = "INSERT INTO CONTACT(id_user, id_user_contact, nom_contact, est_bloque, est_favori, date_ajout_contact) " +
                "VALUES (?,?,?,0,0,NOW()) " +
                "ON DUPLICATE KEY UPDATE nom_contact=VALUES(nom_contact), est_bloque=0";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser);
            ps.setInt(2, idUserContact);
            ps.setString(3, nomAffiche);
            ps.executeUpdate();
            return findByUsers(idUser, idUserContact);
        }
    }

    public Contact findByUsers(int idUser, int idUserContact) throws SQLException {
        String sql = "SELECT * FROM CONTACT WHERE id_user=? AND id_user_contact=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser); ps.setInt(2, idUserContact);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public boolean setBlocked(int idUser, int idUserContact, boolean blocked) throws SQLException {
        String sql = "UPDATE CONTACT SET est_bloque=? WHERE id_user=? AND id_user_contact=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, blocked); ps.setInt(2, idUser); ps.setInt(3, idUserContact);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int idUser, int idUserContact) throws SQLException {
        String sql = "DELETE FROM CONTACT WHERE id_user=? AND id_user_contact=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser); ps.setInt(2, idUserContact);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Map<String, Object>> listContactsWithUser(int idUser) throws SQLException {
        String sql = "SELECT c.id_contact,c.id_user,c.id_user_contact,c.nom_contact,c.est_bloque,c.est_favori,c.date_ajout_contact, " +
                "u.numero_tel,u.pseudo,u.photo_profil,u.statut,u.est_en_ligne " +
                "FROM CONTACT c JOIN UTILISATEUR u ON u.id_user=c.id_user_contact WHERE c.id_user=? ORDER BY COALESCE(c.nom_contact,u.pseudo)";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser);
            List<Map<String, Object>> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("idContact", rs.getInt("id_contact"));
                    m.put("idUser", rs.getInt("id_user"));
                    m.put("idUserContact", rs.getInt("id_user_contact"));
                    m.put("nomAffiche", rs.getString("nom_contact"));
                    m.put("nomContact", rs.getString("nom_contact"));
                    m.put("estBloque", rs.getBoolean("est_bloque"));
                    m.put("estFavori", rs.getBoolean("est_favori"));
                    m.put("numeroTel", rs.getString("numero_tel"));
                    m.put("pseudo", rs.getString("pseudo"));
                    m.put("photoProfil", rs.getString("photo_profil"));
                    m.put("statut", rs.getString("statut"));
                    m.put("estEnLigne", rs.getBoolean("est_en_ligne"));
                    out.add(m);
                }
            }
            return out;
        }
    }

    private Contact map(ResultSet rs) throws SQLException {
        Contact c = new Contact();
        c.setIdContact(rs.getInt("id_contact"));
        c.setIdUser(rs.getInt("id_user"));
        c.setIdUserContact(rs.getInt("id_user_contact"));
        c.setNomContact(rs.getString("nom_contact"));
        c.setEstBloque(rs.getBoolean("est_bloque"));
        c.setEstFavori(rs.getBoolean("est_favori"));
        Timestamp ts = null;
        try { ts = rs.getTimestamp("date_ajout_contact"); } catch (Exception ignored) {}
        c.setDateAjoutContact(ts == null ? null : ts.toLocalDateTime());
        return c;
    }
}
