-- schema_patch.sql
-- Minimal ALTERs required to support the requested backend features.
-- Run this in phpMyAdmin after importing the original schema (schema.sql).
-- Safe to run once; if a column/index already exists, phpMyAdmin may show an error for that line.

USE whatsapp_db;

-- Auth (required)
ALTER TABLE `UTILISATEUR`
  ADD COLUMN `mot_de_passe_hash` VARCHAR(255) NOT NULL AFTER `date_creation_utilisateur`,
  MODIFY `photo_profil` VARCHAR(255) NULL,
  MODIFY `statut` VARCHAR(255) NULL,
  MODIFY `derniere_connexion` DATETIME NULL,
  MODIFY `date_creation_utilisateur` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ADD UNIQUE KEY `uk_utilisateur_numero_tel` (`numero_tel`);

-- Messages (replies/edit/delete/history)
ALTER TABLE `MESSAGE`
  MODIFY `contenu` TEXT NULL,
  MODIFY `date_envoi` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  MODIFY `date_modif` DATETIME NULL,
  MODIFY `MESSAGE_parent_id_message` INT NULL,
  ADD COLUMN `est_modifie` BOOLEAN NOT NULL DEFAULT FALSE AFTER `est_supprime`;

-- Contacts (need target user)
ALTER TABLE `CONTACT`
  ADD COLUMN `id_user_contact` INT NOT NULL AFTER `id_user`,
  MODIFY `nom_contact` VARCHAR(255) NULL,
  MODIFY `date_ajout_contact` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ADD UNIQUE KEY `uk_contact_owner_target` (`id_user`, `id_user_contact`),
  ADD CONSTRAINT `fk_contact_cible` FOREIGN KEY (`id_user_contact`) REFERENCES `UTILISATEUR`(`id_user`);

-- Reactions (link reaction to message + user)
ALTER TABLE `REACTION`
  ADD COLUMN `id_message` INT NOT NULL AFTER `date_reaction`,
  ADD COLUMN `id_user` INT NOT NULL AFTER `id_message`,
  MODIFY `date_reaction` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ADD UNIQUE KEY `uk_reaction_msg_user` (`id_message`, `id_user`),
  ADD CONSTRAINT `fk_reaction_message` FOREIGN KEY (`id_message`) REFERENCES `MESSAGE`(`id_message`) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_reaction_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR`(`id_user`) ON DELETE CASCADE;

-- Notifications
ALTER TABLE `NOTIFICATION`
  MODIFY `corps` VARCHAR(500) NULL,
  MODIFY `date_creation` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Groups
ALTER TABLE `GROUPE`
  MODIFY `description` VARCHAR(255) NULL,
  MODIFY `photo_groupe` VARCHAR(255) NULL,
  MODIFY `date_creation_groupe` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Attachments
ALTER TABLE `PIECE_JOINTE`
  MODIFY `type_mime` VARCHAR(255) NULL,
  MODIFY `taille_piece_jointe` BIGINT NOT NULL DEFAULT 0;

-- Helpful indexes
CREATE INDEX `idx_participe_conv` ON `PARTICIPE` (`id_conversation`);
CREATE INDEX `idx_message_conv_date` ON `MESSAGE` (`id_conversation`, `date_envoi`);
CREATE INDEX `idx_notif_user_lue` ON `NOTIFICATION` (`id_user`, `est_lue`);
