CREATE TABLE `UTILISATEUR` (
                               `id_user` INT NOT NULL AUTO_INCREMENT,
                               `numero_tel` VARCHAR(255) NOT NULL,
                               `pseudo` VARCHAR(255) NOT NULL,
                               `photo_profil` VARCHAR(255) NOT NULL,
                               `statut` VARCHAR(255) NOT NULL,
                               `derniere_connexion` VARCHAR(255) NOT NULL,
                               `est_en_ligne` BOOLEAN NOT NULL,
                               `date_creation_utilisateur` VARCHAR(255) NOT NULL,
                               PRIMARY KEY (`id_user`)
);

CREATE TABLE `CONVERSATION` (
                                `id_conversation` INT NOT NULL AUTO_INCREMENT,
                                `type_conv` VARCHAR(255) NOT NULL,
                                `date_creation_conversation` DATETIME NOT NULL,
                                `date_maj_conversation` DATETIME NOT NULL,
                                PRIMARY KEY (`id_conversation`)
);

CREATE TABLE `MESSAGE` (
                           `id_message` INT NOT NULL AUTO_INCREMENT,
                           `contenu` VARCHAR(255) NOT NULL,
                           `type_message` VARCHAR(255) NOT NULL,
                           `est_supprime` BOOLEAN NOT NULL,
                           `date_envoi` DATE NOT NULL,
                           `date_modif` DATE NOT NULL,
                           `id_user` INT NOT NULL,
                           `id_conversation` INT NOT NULL,
                           `MESSAGE_parent_id_message` INT NOT NULL,
                           PRIMARY KEY (`id_message`)
);

CREATE TABLE `GROUPE` (
                          `id_groupe` INT NOT NULL AUTO_INCREMENT,
                          `nom_groupe` VARCHAR(255) NOT NULL,
                          `description` VARCHAR(255) NOT NULL,
                          `photo_groupe` VARCHAR(255) NOT NULL,
                          `date_creation_groupe` DATE NOT NULL,
                          `id_conversation` INT NOT NULL,
                          `id_user` INT NOT NULL,
                          PRIMARY KEY (`id_groupe`)
);

CREATE TABLE `CONTACT` (
                           `id_contact` INT NOT NULL AUTO_INCREMENT,
                           `nom_contact` VARCHAR(255) NOT NULL,
                           `est_bloque` BOOLEAN NOT NULL,
                           `est_favori` BOOLEAN NOT NULL,
                           `date_ajout_contact` VARCHAR(255) NOT NULL,
                           `id_user` INT NOT NULL,
                           PRIMARY KEY (`id_contact`)
);

CREATE TABLE `PIECE_JOINTE` (
                                `id_piece_jointe` INT NOT NULL AUTO_INCREMENT,
                                `nom_fichier` VARCHAR(255) NOT NULL,
                                `chemin_stockage` VARCHAR(255) NOT NULL,
                                `taille_piece_jointe` BIGINT NOT NULL,
                                `date_ajout` DATETIME NOT NULL,
                                `type_mime` VARCHAR(255) NOT NULL,
                                `id_message` INT NOT NULL,
                                PRIMARY KEY (`id_piece_jointe`)
);

CREATE TABLE `NOTIFICATION` (
                                `id_notification` INT NOT NULL AUTO_INCREMENT,
                                `titre` VARCHAR(255) NOT NULL,
                                `corps` VARCHAR(255) NOT NULL,
                                `est_lue` BOOLEAN NOT NULL,
                                `date_creation` DATE NOT NULL,
                                `id_user` INT NOT NULL,
                                `id_message` INT,
                                PRIMARY KEY (`id_notification`)
);

CREATE TABLE `STATUT_MESSAGE` (
                                  `id_statut` INT NOT NULL AUTO_INCREMENT,
                                  `etat` VARCHAR(255) NOT NULL,
                                  `date_maj` DATE NOT NULL,
                                  `id_message` INT NOT NULL,
                                  `id_user` INT NOT NULL,
                                  PRIMARY KEY (`id_statut`)
);

CREATE TABLE `MEMBRE_GROUPE` (
                                 `id_membre` INT NOT NULL AUTO_INCREMENT,
                                 `role_membre` VARCHAR(255) NOT NULL,
                                 `date_adhesion` DATETIME NOT NULL,
                                 `est_actif` BOOLEAN NOT NULL,
                                 `id_groupe` INT NOT NULL,
                                 `id_user` INT NOT NULL,
                                 PRIMARY KEY (`id_membre`)
);

CREATE TABLE `REACTION` (
                            `id_reaction` INT NOT NULL AUTO_INCREMENT,
                            `emoji` VARCHAR(255) NOT NULL,
                            `date_reaction` VARCHAR(255) NOT NULL,
                            PRIMARY KEY (`id_reaction`)
);

CREATE TABLE `PARTICIPE` (
                             `id_user` INT NOT NULL,
                             `id_conversation` INT NOT NULL,
                             PRIMARY KEY (`id_user`, `id_conversation`)
);

CREATE TABLE `REACTIONNE` (
                              `id_user` INT NOT NULL,
                              `id_reaction` INT NOT NULL,
                              PRIMARY KEY (`id_user`, `id_reaction`)
);

ALTER TABLE `MESSAGE`
    ADD CONSTRAINT `fk_message_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `MESSAGE`
    ADD CONSTRAINT `fk_message_conversation` FOREIGN KEY (`id_conversation`) REFERENCES `CONVERSATION` (`id_conversation`);

ALTER TABLE `MESSAGE`
    ADD CONSTRAINT `fk_message_message` FOREIGN KEY (`MESSAGE_parent_id_message`) REFERENCES `MESSAGE` (`id_message`);

ALTER TABLE `GROUPE`
    ADD CONSTRAINT `fk_groupe_conversation` FOREIGN KEY (`id_conversation`) REFERENCES `CONVERSATION` (`id_conversation`);

ALTER TABLE `GROUPE`
    ADD CONSTRAINT `fk_groupe_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `CONTACT`
    ADD CONSTRAINT `fk_contact_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `PIECE_JOINTE`
    ADD CONSTRAINT `fk_piece_jointe_message` FOREIGN KEY (`id_message`) REFERENCES `MESSAGE` (`id_message`);

ALTER TABLE `NOTIFICATION`
    ADD CONSTRAINT `fk_notification_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `NOTIFICATION`
    ADD CONSTRAINT `fk_notification_message` FOREIGN KEY (`id_message`) REFERENCES `MESSAGE` (`id_message`);

ALTER TABLE `STATUT_MESSAGE`
    ADD CONSTRAINT `fk_statut_message_message` FOREIGN KEY (`id_message`) REFERENCES `MESSAGE` (`id_message`);

ALTER TABLE `STATUT_MESSAGE`
    ADD CONSTRAINT `fk_statut_message_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `MEMBRE_GROUPE`
    ADD CONSTRAINT `fk_membre_groupe_groupe` FOREIGN KEY (`id_groupe`) REFERENCES `GROUPE` (`id_groupe`);

ALTER TABLE `MEMBRE_GROUPE`
    ADD CONSTRAINT `fk_membre_groupe_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `PARTICIPE`
    ADD CONSTRAINT `fk_participe_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `PARTICIPE`
    ADD CONSTRAINT `fk_participe_conversation` FOREIGN KEY (`id_conversation`) REFERENCES `CONVERSATION` (`id_conversation`);

ALTER TABLE `REACTIONNE`
    ADD CONSTRAINT `fk_reactionne_utilisateur` FOREIGN KEY (`id_user`) REFERENCES `UTILISATEUR` (`id_user`);

ALTER TABLE `REACTIONNE`
    ADD CONSTRAINT `fk_reactionne_reaction` FOREIGN KEY (`id_reaction`) REFERENCES `REACTION` (`id_reaction`);
