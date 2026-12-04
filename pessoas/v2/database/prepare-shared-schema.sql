USE entrada_saida_pessoas;

DROP PROCEDURE IF EXISTS v2_add_column_if_missing;
DELIMITER //
CREATE PROCEDURE v2_add_column_if_missing(
    IN p_table_name VARCHAR(64),
    IN p_column_name VARCHAR(64),
    IN p_definition VARCHAR(255)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table_name
          AND column_name = p_column_name
    ) THEN
        SET @v2_ddl = CONCAT(
            'ALTER TABLE `', p_table_name,
            '` ADD COLUMN `', p_column_name, '` ', p_definition
        );
        PREPARE v2_stmt FROM @v2_ddl;
        EXECUTE v2_stmt;
        DEALLOCATE PREPARE v2_stmt;
    END IF;
END//
DELIMITER ;

CALL v2_add_column_if_missing('pessoas', 'version', 'BIGINT NOT NULL DEFAULT 0');
CALL v2_add_column_if_missing('acompanhantes', 'usuario_entrada_cpf', 'VARCHAR(255) NULL');
CALL v2_add_column_if_missing('acompanhantes', 'usuario_entrada_nome', 'VARCHAR(255) NULL');
CALL v2_add_column_if_missing('acompanhantes', 'usuario_saida_cpf', 'VARCHAR(255) NULL');
CALL v2_add_column_if_missing('acompanhantes', 'usuario_saida_nome', 'VARCHAR(255) NULL');

DROP PROCEDURE v2_add_column_if_missing;

UPDATE acompanhantes a
JOIN usuarios u ON u.id = a.usuario_entrada_id
SET a.usuario_entrada_cpf = u.cpf,
    a.usuario_entrada_nome = u.nome_completo
WHERE a.usuario_entrada_id IS NOT NULL
  AND (a.usuario_entrada_cpf IS NULL OR a.usuario_entrada_nome IS NULL);

UPDATE acompanhantes a
JOIN usuarios u ON u.id = a.usuario_saida_id
SET a.usuario_saida_cpf = u.cpf,
    a.usuario_saida_nome = u.nome_completo
WHERE a.usuario_saida_id IS NOT NULL
  AND (a.usuario_saida_cpf IS NULL OR a.usuario_saida_nome IS NULL);