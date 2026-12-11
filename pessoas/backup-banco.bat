@echo off
REM Backup fisico COMPLETO do MySQL que roda em container Docker (Windows).
REM Gera dois arquivos .sql em .\backups :
REM   1) backup_<banco>_<data>.sql            -> o banco da aplicacao (todas as tabelas: pessoas, registros,
REM                                             pacientes_internados, acompanhantes, usuarios, log_auditoria e tabelas anuais).
REM                                             Restaura pela tela "Importar backup".
REM   2) backup_servidor_completo_<data>.sql  -> o servidor inteiro (todos os bancos + usuarios/permissoes
REM                                             do MySQL). Para desastre; restaure por linha de comando.
REM
REM Uso: de dois cliques ou rode backup-banco.bat
REM Agendar: Agendador de Tarefas do Windows apontando para este arquivo.
REM Obs.: se a senha tiver os caracteres % & ^ ! o .bat pode interpretar errado; prefira uma senha sem eles.

setlocal

REM ==================== CONFIGURACAO ====================
if exist "%~dp0.env" (
    for /f "usebackq tokens=1,* delims==" %%A in ("%~dp0.env") do (
        set "_K=%%A"
        set "_V=%%B"
        if defined _K (
            if not "!_K:~0,1!"=="#" (
                for /f "tokens=* delims= " %%K in ("!_K!") do set "_K=%%K"
                for /f "tokens=* delims= " %%V in ("!_V!") do set "_V=%%V"
                if defined _V (
                    if "!_V:~0,1!"=="""" if "!_V:~-1!"=="""" set "_V=!_V:~1,-1!"
                    if "!_V:~0,1!"=="'" if "!_V:~-1!"=="'" set "_V=!_V:~1,-1!"
                )
                set "!_K!=!_V!"
            )
        )
    )
)

set "CONTAINER=mysql_db"
if not defined DB_NAME set "DB_NAME=entrada_saida_pessoas"
if not defined DB_USER set "DB_USER=root"
if not defined DB_PASS set "DB_PASS=%DB_PASSWORD%"
if not defined DB_PASS (
    echo ERRO: DB_PASSWORD nao encontrado. Crie o arquivo .env ao lado deste script.
    exit /b 1
)
set "DESTINO=%~dp0backups"
set "DIAS_RETENCAO=30"
set "SERVIDOR_COMPLETO=1"
REM DIAS_RETENCAO: apaga backups com mais de N dias; 0 = nunca apagar
REM SERVIDOR_COMPLETO: 1 = gera tambem o dump de todos os bancos do servidor; 0 = so o banco da aplicacao
REM ======================================================

REM Banco da aplicacao: sem --routines/--events/--triggers (evita DELIMITER, que a tela de importar bloqueia).
set "OPTS=--single-transaction --no-tablespaces --default-character-set=utf8mb4 --hex-blob --skip-triggers"
set "OPTS_SERVIDOR=--single-transaction --no-tablespaces --default-character-set=utf8mb4 --hex-blob"

if not exist "%DESTINO%" mkdir "%DESTINO%"

for /f %%i in ('powershell -NoProfile -Command "Get-Date -Format yyyy-MM-dd_HH-mm-ss"') do set "TS=%%i"
set "ARQ=%DESTINO%\backup_%DB_NAME%_%TS%.sql"
set "DESTINO2=%DESTINO%\servidor-completo-NAO-IMPORTAR-PELA-TELA"
set "ARQ2=%DESTINO2%\backup_servidor_completo_%TS%.sql"

REM ---------- 1) Banco da aplicacao ----------
echo [1/2] Gerando backup do banco %DB_NAME% em: %ARQ%

REM A senha vai por variavel de ambiente (MYSQL_PWD) para nao aparecer na lista de processos.
docker exec -e "MYSQL_PWD=%DB_PASS%" %CONTAINER% mysqldump -u %DB_USER% %OPTS% --result-file=/tmp/backup_app.sql %DB_NAME%
if errorlevel 1 (
    echo ERRO: mysqldump do banco falhou.
    docker exec %CONTAINER% rm -f /tmp/backup_app.sql >nul 2>&1
    exit /b 1
)
docker cp %CONTAINER%:/tmp/backup_app.sql "%ARQ%"
docker exec %CONTAINER% rm -f /tmp/backup_app.sql >nul 2>&1
if not exist "%ARQ%" (
    echo ERRO: nao foi possivel copiar o arquivo de backup para o host.
    exit /b 1
)

REM O mysqldump termina com "-- Dump completed on ..."; se nao estiver no arquivo, ele esta truncado.
findstr /C:"Dump completed" "%ARQ%" >nul
if errorlevel 1 (
    echo ERRO: o arquivo gerado parece incompleto.
    del "%ARQ%" 2>nul
    exit /b 1
)

REM Conferencia 1: toda tabela do banco precisa ter um CREATE TABLE no arquivo.
set "N_TAB="
set "N_DUMP="
for /f "usebackq delims=" %%n in (`docker exec -e "MYSQL_PWD=%DB_PASS%" %CONTAINER% mysql -u %DB_USER% -N -B -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='%DB_NAME%'"`) do set "N_TAB=%%n"
for /f %%c in ('findstr /B /C:"CREATE TABLE" "%ARQ%" ^| find /c /v ""') do set "N_DUMP=%%c"
if not defined N_TAB echo AVISO: nao foi possivel contar as tabelas do banco para conferir o arquivo.
if defined N_TAB if not "%N_TAB%"=="%N_DUMP%" (
    echo ERRO: o banco tem %N_TAB% tabelas, mas o arquivo tem %N_DUMP%. Backup descartado.
    del "%ARQ%" 2>nul
    exit /b 1
)

REM Conferencia 2: valida presenca das tabelas principais (incluindo Internacao).
for %%T in (pessoas registros pacientes_internados acompanhantes usuarios log_auditoria) do (
    findstr /C:"CREATE TABLE `%%T`" "%ARQ%" >nul
    if errorlevel 1 (
        echo ERRO: tabela obrigatoria "%%T" nao encontrada no backup. Arquivo descartado.
        del "%ARQ%" 2>nul
        exit /b 1
    )
)

echo Conferido: %N_DUMP% tabelas no arquivo (incluindo pacientes_internados e acompanhantes).

REM ---------- 2) Servidor completo ----------
set "NOME2="
if not "%SERVIDOR_COMPLETO%"=="1" goto apos_servidor
if not exist "%DESTINO2%" mkdir "%DESTINO2%"
echo [2/2] Gerando backup de TODOS os bancos do servidor em: %ARQ2%
docker exec -e "MYSQL_PWD=%DB_PASS%" %CONTAINER% mysqldump -u %DB_USER% %OPTS_SERVIDOR% --routines --triggers --events --all-databases --result-file=/tmp/backup_server.sql
if errorlevel 1 (
    echo AVISO: o dump do servidor completo falhou; o backup do banco da aplicacao foi mantido.
    docker exec %CONTAINER% rm -f /tmp/backup_server.sql >nul 2>&1
    goto apos_servidor
)
docker cp %CONTAINER%:/tmp/backup_server.sql "%ARQ2%"
docker exec %CONTAINER% rm -f /tmp/backup_server.sql >nul 2>&1
if not exist "%ARQ2%" (
    echo AVISO: nao foi possivel copiar o dump do servidor completo; o backup do banco da aplicacao foi mantido.
    goto apos_servidor
)
findstr /C:"Dump completed" "%ARQ2%" >nul
if errorlevel 1 (
    echo AVISO: o dump do servidor completo parece incompleto e foi descartado.
    del "%ARQ2%" 2>nul
    goto apos_servidor
)
for %%A in ("%ARQ2%") do set "NOME2=%%~nxA"
:apos_servidor

REM ---------- Retencao ----------
if not "%DIAS_RETENCAO%"=="0" (
    forfiles /p "%DESTINO%" /m "backup_%DB_NAME%_*.sql" /d -%DIAS_RETENCAO% /c "cmd /c del @path" >nul 2>&1
    forfiles /p "%DESTINO2%" /m "backup_servidor_completo_*.sql" /d -%DIAS_RETENCAO% /c "cmd /c del @path" >nul 2>&1
)

REM ---------- Registra na tela "Logs de Auditoria" ----------
for %%A in ("%ARQ%") do set "TAMANHO=%%~zA"
for %%A in ("%ARQ%") do set "NOME=%%~nxA"
set "DET=Backup fisico gerado: %NOME% - %TAMANHO% bytes - %N_DUMP% tabelas (pessoas, registros, pacientes_internados, acompanhantes, usuarios, logs)."
if defined NOME2 set "DET=%DET% Servidor completo: %NOME2%."

set "SQLTMP=%TEMP%\log_backup_%TS%.sql"
powershell -NoProfile -Command "$det = $env:DET.Replace(\"'\", \"''\"); $linhas = @('SET NAMES utf8mb4;', ('SET @det := ''' + $det + ''';'), 'SET @tab := (SELECT table_name FROM information_schema.columns WHERE table_schema = DATABASE() AND column_name = ''usuario_cpf'' AND table_name NOT REGEXP ''_[0-9]{4}$'' LIMIT 1);', 'SET @idt := (SELECT data_type FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = @tab AND column_name = ''id'' LIMIT 1);', 'SET @sql := CONCAT(''INSERT INTO '', @tab, '' (id, data_hora, usuario_cpf, usuario_nome, acao, entidade, entidade_descricao, detalhes) VALUES ('', IF(@idt IN (''binary'',''varbinary''), ''UUID_TO_BIN(UUID())'', ''UUID()''), '', NOW(), ''''-'''', ''''Rotina de backup'''', ''''BACKUP_FISICO'''', ''''BACKUP'''', ''''Backup fisico do banco (.sql)'''', ?)'');', 'PREPARE st FROM @sql;', 'EXECUTE st USING @det;', 'DEALLOCATE PREPARE st;'); [System.IO.File]::WriteAllLines($env:SQLTMP, $linhas, (New-Object System.Text.UTF8Encoding $false))"

docker exec -i -e "MYSQL_PWD=%DB_PASS%" %CONTAINER% mysql -u %DB_USER% --default-character-set=utf8mb4 %DB_NAME% < "%SQLTMP%"
if errorlevel 1 echo AVISO: backup OK, mas nao foi possivel registrar o log de auditoria.
del "%SQLTMP%" 2>nul

echo OK: backup concluido.
endlocal
exit /b 0