package com.whatsapp.service;

import com.whatsapp.dao.UtilisateurDAO;
import com.whatsapp.model.Utilisateur;
import com.whatsapp.util.PasswordUtil;

import java.sql.SQLException;

public class AuthService {
    private final UtilisateurDAO utilisateurDAO;

    public AuthService(UtilisateurDAO utilisateurDAO) {
        this.utilisateurDAO = utilisateurDAO;
    }

    public Utilisateur register(String numeroTel, String pseudo, String password) throws SQLException {
        validatePhone(numeroTel);
        if (pseudo == null || pseudo.isBlank()) throw new IllegalArgumentException("Pseudo requis");
        if (password == null || password.length() < 4) throw new IllegalArgumentException("Mot de passe trop court (min 4)");
        if (utilisateurDAO.findByPhone(numeroTel.trim()) != null) throw new IllegalArgumentException("Numero deja utilise");
        String hash = PasswordUtil.hashPassword(password);
        return utilisateurDAO.creer(numeroTel.trim(), pseudo.trim(), hash, null, "Hey there! I am using WhatsApp.");
    }

    public Utilisateur login(String numeroTel, String password) throws SQLException {
        validatePhone(numeroTel);
        if (password == null) throw new IllegalArgumentException("Mot de passe requis");
        Utilisateur u = utilisateurDAO.findByPhone(numeroTel.trim());
        if (u == null) throw new IllegalArgumentException("Utilisateur introuvable");
        String stored = u.getMotDePasseHash();
        if (stored == null || stored.isBlank()) {
            throw new IllegalArgumentException("Compte sans mot de passe. Appliquez schema_patch.sql puis reinscrivez l'utilisateur.");
        }
        if (!PasswordUtil.verifyPassword(password, stored)) {
            throw new IllegalArgumentException("Mot de passe incorrect");
        }
        utilisateurDAO.setOnline(u.getIdUser(), true);
        return utilisateurDAO.findById(u.getIdUser());
    }

    public void logout(int userId) throws SQLException { utilisateurDAO.setOnline(userId, false); }
    public Utilisateur getById(int id) throws SQLException { return utilisateurDAO.findById(id); }
    public Utilisateur updateProfile(int userId, String pseudo, String statut, String photoProfil) throws SQLException {
        utilisateurDAO.updateProfile(userId, pseudo, statut, photoProfil);
        return utilisateurDAO.findById(userId);
    }

    private void validatePhone(String numeroTel) {
        if (numeroTel == null || numeroTel.trim().length() < 6) throw new IllegalArgumentException("Numero de telephone invalide");
    }
}
