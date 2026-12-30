SET @migration_sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE pessoas ADD COLUMN version BIGINT NOT NULL DEFAULT 0',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'pessoas' AND column_name = 'version'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE acompanhantes ADD COLUMN usuario_entrada_cpf VARCHAR(255) DEFAULT NULL',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'acompanhantes' AND column_name = 'usuario_entrada_cpf'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE acompanhantes ADD COLUMN usuario_entrada_nome VARCHAR(255) DEFAULT NULL',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'acompanhantes' AND column_name = 'usuario_entrada_nome'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE acompanhantes ADD COLUMN usuario_saida_cpf VARCHAR(255) DEFAULT NULL',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'acompanhantes' AND column_name = 'usuario_saida_cpf'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;

SET @migration_sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE acompanhantes ADD COLUMN usuario_saida_nome VARCHAR(255) DEFAULT NULL',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'acompanhantes' AND column_name = 'usuario_saida_nome'
);
PREPARE migration_statement FROM @migration_sql;
EXECUTE migration_statement;
DEALLOCATE PREPARE migration_statement;