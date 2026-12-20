package com.whatsapp.dao;

import com.whatsapp.database.DatabaseConnection;
import com.whatsapp.model.Notification;

import java.sql.*;
import java.util.*;

public class NotificationDAO {
    public Notification create(int idUser, String titre, String corps, Integer idMessage) throws SQLException {
        String sql = "INSERT INTO NOTIFICATION(titre,corps,est_lue,date_creation,id_user,id_message) VALUES (?,?,0,NOW(),?,?)";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, titre);
            ps.setString(2, corps);
            ps.setInt(3, idUser);
            if (idMessage == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, idMessage);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) { if (rs.next()) return findById(rs.getInt(1)); }
        }
        return null;
    }

    public Notification findById(int id) throws SQLException {
        String sql = "SELECT * FROM NOTIFICATION WHERE id_notification=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? map(rs) : null; }
        }
    }

    public List<Notification> listForUser(int idUser, boolean unreadOnly, int limit) throws SQLException {
        String sql = "SELECT * FROM NOTIFICATION WHERE id_user=? " + (unreadOnly ? "AND est_lue=0 " : "") + "ORDER BY date_creation DESC LIMIT ?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser); ps.setInt(2, limit);
            List<Notification> out = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
            return out;
        }
    }

    public boolean markRead(int idNotif, int idUser) throws SQLException {
        String sql = "UPDATE NOTIFICATION SET est_lue=1 WHERE id_notification=? AND id_user=?";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idNotif); ps.setInt(2, idUser);
            return ps.executeUpdate() > 0;
        }
    }

    public int markAllRead(int idUser) throws SQLException {
        String sql = "UPDATE NOTIFICATION SET est_lue=1 WHERE id_user=? AND est_lue=0";
        try (Connection c = DatabaseConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idUser);
            return ps.executeUpdate();
        }
    }

    private Notification map(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setIdNotification(rs.getInt("id_notification"));
        n.setTitre(rs.getString("titre"));
        n.setCorps(rs.getString("corps"));
        n.setEstLue(rs.getBoolean("est_lue"));
        Timestamp ts = null;
        try { ts = rs.getTimestamp("date_creation"); } catch (Exception ignored) {}
        n.setDateCreation(ts == null ? null : ts.toLocalDateTime());
        n.setIdUser(rs.getInt("id_user"));
        int ref = rs.getInt("id_message");
        n.setIdMessage(rs.wasNull() ? null : ref);
        return n;
    }
}
