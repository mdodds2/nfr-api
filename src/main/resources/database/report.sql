  CREATE TABLE `nfr`.`reports` (
     `id` binary(16) NOT NULL DEFAULT (uuid_to_bin(uuid())),
     `user_id` binary(16) DEFAULT NULL,
     `name` varchar(50) NOT NULL,
     `description` varchar(255) NOT NULL,
     `is_active` tinyint NOT NULL DEFAULT '1',
     `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
     `modified_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
     `org_id` binary(16) NOT NULL,
     PRIMARY KEY (`id`),
     UNIQUE KEY `uq_reports_org_name` (`org_id`,`name`),
     KEY `idx_reports_org_active` (`org_id`,`is_active`),
     KEY `idx_reports_user` (`user_id`),
     CONSTRAINT `fk_reports_org_id` FOREIGN KEY (`org_id`) REFERENCES `organizations` (`id`),
     CONSTRAINT `fk_reports_user_id` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL
   )