package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;
import com.whatsapp.model.Utilisateur;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class UtilisateurDAO {

    public Utilisateur creer(String numeroTel, String pseudo, String motDePasseHash, String photoProfil, String statut) throws SQLException {
        // Matches patched user schema (mot_de_passe_hash + datetime columns)
        String sql = "INSERT INTO UTILISATEUR(numero_tel, pseudo, photo_profil, statut, est_en_ligne, date_creation_utilisateur, mot_de_passe_hash) " +
                "VALUES (?,?,?,?,0,NOW(),?)";
        try (Connection c = DatabaseConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, numeroTel);
            ps.setString(2, pseudo);
            ps.setString(3, photoProfil);
            ps.setString(4, statut == null || statut.isBlank() ? "Hey there! I am using WhatsApp." : statut);
            ps.setString(5, motDePasseHash);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return findById(rs.getInt(1));
            }
        }
        return null;
    }

    public Utilisateur findById(int id) throws SQLException {
        String sql = "SELECT * FROM UTILISATEUR WHERE id_user = ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public Utilisateur findByPhone(String numeroTel) throws SQLException {
        String sql = "SELECT * FROM UTILISATEUR WHERE numero_tel = ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, numeroTel);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public boolean setOnline(int userId, boolean online) throws SQLException {
        String sql = "UPDATE UTILISATEUR SET est_en_ligne = ?, derniere_connexion = NOW() WHERE id_user = ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, online);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateProfile(int userId, String pseudo, String statut, String photoProfil) throws SQLException {
        String sql = "UPDATE UTILISATEUR SET pseudo = COALESCE(?, pseudo), statut = COALESCE(?, statut), photo_profil = COALESCE(?, photo_profil) WHERE id_user = ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, emptyToNull(pseudo));
            ps.setString(2, emptyToNull(statut));
            ps.setString(3, emptyToNull(photoProfil));
            ps.setInt(4, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Utilisateur> searchByPseudoOrPhone(String q, int limit) throws SQLException {
        String sql = "SELECT * FROM UTILISATEUR WHERE pseudo LIKE ? OR numero_tel LIKE ? ORDER BY pseudo LIMIT ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            String like = "%" + q + "%";
            ps.setString(1, like);
            ps.setString(2, like);
            ps.setInt(3, limit);
            List<Utilisateur> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
            return out;
        }
    }

    public List<Utilisateur> listAll() throws SQLException {
        String sql = "SELECT * FROM UTILISATEUR ORDER BY pseudo";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            List<Utilisateur> out = new ArrayList<>();
            while (rs.next()) out.add(map(rs));
            return out;
        }
    }

    private Utilisateur map(ResultSet rs) throws SQLException {
        Utilisateur u = new Utilisateur();
        u.setIdUser(rs.getInt("id_user"));
        u.setNumeroTel(rs.getString("numero_tel"));
        u.setPseudo(rs.getString("pseudo"));
        u.setPhotoProfil(rs.getString("photo_profil"));
        u.setStatut(rs.getString("statut"));
        u.setEstEnLigne(rs.getBoolean("est_en_ligne"));
        u.setMotDePasseHash(getStringSafe(rs, "mot_de_passe_hash"));
        u.setDateCreationUtilisateur(readDateTime(rs, "date_creation_utilisateur"));
        u.setDerniereConnexion(readDateTime(rs, "derniere_connexion"));
        return u;
    }

    private static String getStringSafe(ResultSet rs, String col) {
        try { return rs.getString(col); } catch (SQLException e) { return null; }
    }

    private static LocalDateTime readDateTime(ResultSet rs, String col) {
        try {
            Timestamp ts = rs.getTimestamp(col);
            if (ts != null) return ts.toLocalDateTime();
        } catch (Exception ignored) {}
        try {
            String s = rs.getString(col);
            if (s == null || s.isBlank()) return null;
            // handles "2026-04-18 10:20:30" or "2026-04-18"
            s = s.trim().replace(' ', 'T');
            if (s.length() == 10) return LocalDateTime.parse(s + "T00:00:00");
            if (s.length() >= 19) return LocalDateTime.parse(s.substring(0, 19));
            return LocalDateTime.parse(s);
        } catch (Exception ignored) { return null; }
    }

    private static String emptyToNull(String s) { return s == null || s.isBlank() ? null : s; }
}
