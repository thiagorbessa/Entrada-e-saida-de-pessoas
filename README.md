# Sistema de Controle de Entrada, Saída e Auditoria Corporativa

Sistema web corporativo desenvolvido em **Java 22 (Spring Boot 3.3)** e **Thymeleaf**, com arquitetura orientada a serviços, segurança via Spring Security (login por CPF, perfis e autenticação em duas etapas) e isolamento de dados por unidade (HC1, HC2, HC3, HC4, COAD, MP, CPQ e DIPAT).

A documentação completa, com todas as funções, telas, regras e classes, está em [`docs/DOCUMENTACAO.md`](docs/DOCUMENTACAO.md).

---

## Visão geral e perfis

| Perfil | O que faz |
|---|---|
| **Administrador Geral (`ROLE_GERAL`)** | Acesso global: todas as unidades, usuários, auditoria, backup e importação. |
| **Sistema (`ROLE_SISTEMA`)** | Administrador de unidade: gerencia usuários comuns, exclui cadastros e altera limites, só nas unidades atribuídas. |
| **Usuário (`ROLE_USER`)** | Operador: cadastra pessoas, registra entradas e saídas e consulta históricos, só nas unidades atribuídas. |

---

## Principais funcionalidades

- **Controle de entrada e saída** de visitantes e prestadores, com histórico por pessoa.
- **Internação:** pacientes e acompanhantes, com limites, alta e óbito.
- **Fotos de cadastro** por webcam ou arquivo.
- **Auditoria** de criação, edição e exclusão, com comparação "antes e depois".
- **Autenticação em duas etapas (2FA/TOTP)**, obrigatória após um número de acessos sem 2FA.
- **Backup anual** (manter ou apagar), importação de SQL e scripts de backup físico.
- **Tratamento de exceções** com mensagens claras em português.

---

## Configuração do banco no Docker (`.env`)

As credenciais não ficam no código. O `docker-compose.yml` lê o arquivo `.env`, na mesma pasta do compose (a pasta `pessoas/`). Crie-o assim:

```env
DB_NAME=entrada_saida_pessoas
DB_USER=root
DB_PASSWORD=sua_senha_forte_aqui
DB_PORT=3306
```

> **Atenção:**
> - A variável da senha se chama `DB_PASSWORD` (e não `DB_ROOT_PASSWORD`).
> - `DB_USER` deve ser `root`: o compose só define a senha do root.
> - Mantenha o `.env` no `.gitignore`.

---

## Docker Compose

O `docker-compose.yml` sobe dois serviços: `db` (MySQL 8.0) e `app` (a aplicação).

```yaml
services:
  db:
    image: mysql:8.0
    container_name: mysql_db
    restart: always
    environment:
      MYSQL_DATABASE: ${DB_NAME}
      MYSQL_ROOT_PASSWORD: ${DB_PASSWORD}
      TZ: America/Sao_Paulo
    ports:
      - "${DB_PORT}:3306"
    volumes:
      - mysql_data:/var/lib/mysql
    healthcheck:
      test: ["CMD-SHELL", "mysqladmin ping -h localhost -uroot -p$$MYSQL_ROOT_PASSWORD --silent"]
      interval: 5s
      timeout: 5s
      retries: 20
      start_period: 20s

  app:
    build: .
    container_name: spring_app
    restart: always
    ports:
      - "8080:8080"
    depends_on:
      db:
        condition: service_healthy
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://db:3306/${DB_NAME}?createDatabaseIfNotExist=true&useTimezone=true&serverTimezone=UTC
      SPRING_DATASOURCE_USERNAME: ${DB_USER}
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      SPRING_JPA_HIBERNATE_DDL_AUTO: validate
      TZ: America/Sao_Paulo
      SPRING_SERVLET_MULTIPART_MAXFILESIZE: 50MB
      SPRING_SERVLET_MULTIPART_MAXREQUESTSIZE: 50MB

volumes:
  mysql_data:
```

### O que mudou

| Mudança | Motivo |
|---|---|
| `SPRING_JPA_HIBERNATE_DDL_AUTO: validate` (antes `update`) | O Hibernate só confere o esquema. Quem cria e altera tabelas agora é o **Flyway**. |
| `healthcheck` no serviço `db` | O MySQL só é considerado pronto quando responde ao `mysqladmin ping`. |
| `depends_on` com `condition: service_healthy` | A aplicação só sobe depois que o MySQL está pronto. Assim o Flyway não tenta migrar um banco que ainda está iniciando. |
| Remoção da linha `version: '3.8'` | O Docker Compose atual a ignora e emite um aviso. |

---

## Migrações de banco com Flyway

O esquema do banco é versionado por arquivos SQL em `src/main/resources/db/migration/`.

Dependências do `pom.xml`:

```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-mysql</artifactId>
</dependency>
```

Configuração em `application.yml`:

```yaml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true
    baseline-version: 1
  jpa:
    hibernate:
      ddl-auto: validate
```

Como funciona:

- **Banco que já tem dados:** o Flyway cria a tabela `flyway_schema_history`, marca a versão 1 como já aplicada (baseline) e não altera nada.
- **Banco novo (volume limpo):** o Flyway executa `V1__esquema_inicial.sql` e cria todas as tabelas.
- **Mudanças futuras:** crie `V2__descricao.sql`, `V3__descricao.sql` e assim por diante. **Nunca edite um arquivo já aplicado**, porque o Flyway guarda o checksum e se recusa a subir.
- O nome do arquivo usa **dois sublinhados** depois da versão (`V1__...`).
- As tabelas anuais (`registros_ANO` etc.) **não** entram nas migrações: o próprio sistema as cria ao arquivar um ano.

### Gerar o `V1__esquema_inicial.sql` a partir do banco atual

```bash
docker exec mysql_db sh -c "mysqldump -uroot -p'SUA_SENHA' --no-data --skip-triggers --skip-add-drop-table --skip-comments --result-file=/tmp/V1.sql entrada_saida_pessoas"
docker cp mysql_db:/tmp/V1.sql ./V1__esquema_inicial.sql
```

Depois, remova do arquivo as tabelas anuais e `flyway_schema_history`, e salve em `src/main/resources/db/migration/`. Não use o redirecionamento `>` do PowerShell, que grava em UTF-16.

Para conferir o resultado:

```bash
docker compose logs app --tail 80
```

Procure `Successfully baselined schema with version: 1` (ou `Migrating schema ... to version "1"` em banco novo) e `Started PessoasApplication`.

---

## Como executar via Docker

Requer Docker e Docker Compose.

```bash
# Primeira vez ou após alterar o código
docker compose up -d --build

# Acompanhar o log
docker compose logs -f app
```

Acesse `http://localhost:8080`.

Primeiro acesso (banco sem usuários): CPF `00000000000` e senha `admin123`. **Troque essa senha no primeiro login.**

---

# Guia de manutenção, atualização e backup no Docker

## 1. Atualizar a aplicação sem apagar o banco

O parâmetro `-v` de `docker compose down -v` **apaga o volume do banco e todos os dados**. Para atualizar o código mantendo os dados, não use `-v`:

```bash
docker compose down
docker compose build --no-cache
docker compose up -d
```

## 2. Backup do banco

Para o dia a dia, use os scripts `backup-banco.bat` (Windows) ou o equivalente `.sh`. Eles geram o dump da aplicação e o do servidor completo em `backups/`, com retenção configurável.

Backup manual:

```bash
docker exec mysql_db sh -c "mysqldump -uroot -p'SUA_SENHA' --single-transaction --hex-blob --skip-triggers entrada_saida_pessoas --result-file=/tmp/backup.sql"
docker cp mysql_db:/tmp/backup.sql ./backup_sistema.sql
```

Também é possível arquivar cada ano pela tela `/auditoria/backup` (somente Administrador Geral).

## 3. Restaurar

Pela tela `/auditoria/backup` (importar `.sql` do tipo `backup_<banco>_<data>.sql`) ou por linha de comando:

```bash
docker exec -i mysql_db mysql -uroot -p'SUA_SENHA' entrada_saida_pessoas < backup_sistema.sql
```

> Troque `SUA_SENHA` pelo valor de `DB_PASSWORD`.

---

## Exposição pública com Ngrok (opcional)

O **Ngrok** expõe a aplicação local na internet, útil para testes remotos.

1. Crie uma conta em [ngrok.com](https://ngrok.com) e configure o token: `ngrok config add-authtoken SEU_TOKEN`.
2. Com a aplicação rodando, execute `ngrok http 8080` (Windows e macOS).
3. Use a URL `https://xxxx.ngrok-free.app` exibida.

---

## Comandos úteis do Git

```bash
git status
git add .
git commit -m "Mensagem do commit"
git push origin main
```

*(Se o seu ramo principal for `master`, troque `main` por `master`.)*
