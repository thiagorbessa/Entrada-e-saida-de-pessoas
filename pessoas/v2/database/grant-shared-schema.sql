USE entrada_saida_pessoas;

-- Replace each placeholder with the matching secret from v2/.env before running.
CREATE USER IF NOT EXISTS 'v2_identity_app'@'%' IDENTIFIED BY 'REPLACE_IDENTITY_DB_PASSWORD';
CREATE USER IF NOT EXISTS 'v2_people_app'@'%' IDENTIFIED BY 'REPLACE_PEOPLE_DB_PASSWORD';
CREATE USER IF NOT EXISTS 'v2_hospitalization_app'@'%' IDENTIFIED BY 'REPLACE_HOSPITALIZATION_DB_PASSWORD';
CREATE USER IF NOT EXISTS 'v2_audit_app'@'%' IDENTIFIED BY 'REPLACE_AUDIT_DB_PASSWORD';
CREATE USER IF NOT EXISTS 'v2_photos_app'@'%' IDENTIFIED BY 'REPLACE_PHOTOS_DB_PASSWORD';

GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.usuarios TO 'v2_identity_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.usuario_unidades TO 'v2_identity_app'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.pessoas TO 'v2_people_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.registros TO 'v2_people_app'@'%';

GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.pacientes_internados TO 'v2_hospitalization_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.acompanhantes TO 'v2_hospitalization_app'@'%';

GRANT SELECT, INSERT ON entrada_saida_pessoas.log_auditoria TO 'v2_audit_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON entrada_saida_pessoas.fotos_cadastro TO 'v2_photos_app'@'%';

FLUSH PRIVILEGES;