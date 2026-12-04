# Pessoas — versão 2 (microserviços)

Esta pasta contém a V2 em microserviços. Ela pode compartilhar o schema `entrada_saida_pessoas` com a V1; ao habilitar esse modo, as duas versões passam a ler e gravar os mesmos registros.

## Limites dos serviços

| Componente | Responsabilidade | Tabelas compartilhadas |
| --- | --- | --- |
| `web-portal` | Portal Thymeleaf/BFF para os navegadores; deve concentrar a sessão web e encaminhar chamadas aos serviços | — |
| `identity-service` | Usuários, perfis, unidades, autenticação e MFA | `usuarios`, `usuario_unidades` |
| `people-service` | Cadastro de pessoas e movimentações de entrada/saída | `pessoas`, `registros` |
| `hospitalization-service` | Pacientes internados e acompanhantes | `pacientes_internados`, `acompanhantes` |
| `audit-service` | Eventos e consultas de auditoria | `log_auditoria` |
| `photo-service` | Upload, conversão e leitura de fotos | `fotos_cadastro` |
| `contracts` | DTOs HTTP compartilhados; não contém entidades JPA nem acesso a bancos | — |

Os serviços mantêm contratos REST separados, mas neste modo usam o mesmo schema MySQL da V1. As rotas `/api` exigem `X-Internal-Token`, os serviços não publicam portas no host e o portal é o ponto de entrada do navegador. O Hibernate usa `ddl-auto: validate`, portanto não cria nem altera tabelas ao iniciar.

## Funcionalidades implementadas

- Portal Thymeleaf/BFF com sessão, token CSRF, controle de perfil e escopo por unidade.
- Identidade: bootstrap único do primeiro administrador, senha BCrypt, gestão básica de usuários e MFA TOTP.
- Pessoas: cadastro, edição, busca, histórico e registros de entrada/saída.
- Internação: cadastro/edição/alta de pacientes; cadastro/edição de acompanhantes, entradas/saídas, status ativo/inativo e limites configuráveis.
- Auditoria centralizada best-effort para as operações feitas pelo portal; armazenamento de fotos JPEG no serviço próprio.
- Os fluxos gravam diretamente nas tabelas da V1; fotos continuam separadas por tipo de cadastro e CPF.

O compartilhamento é de leitura e gravação, não uma cópia: uma alteração feita por qualquer versão aparece na outra. Faça e teste um backup antes de habilitar a V2; a auditoria distribuída continua best-effort e não é transacional. Esta configuração é para desenvolvimento/homologação, não para produção sem revisão de segurança e operação.

## Executar a base local

1. Faça backup do banco da V1 e inicie a V1 na raiz do projeto com `docker compose up -d`.
2. No MySQL da V1, execute `database/prepare-shared-schema.sql` como administrador. O script adiciona somente colunas compatíveis e preenche snapshots de operadores existentes.
3. Edite `database/grant-shared-schema.sql`: substitua os cinco placeholders por senhas fortes e exclusivas (32+ caracteres alfanuméricos). Execute-o no MySQL como administrador; use exatamente as mesmas senhas e usuários em `.env`.
4. Se ainda não houver `v2/.env`, copie `.env.example` para `.env`; caso já exista, edite-o sem sobrescrever seus segredos. Confirme `V1_DOCKER_NETWORK` e `V2_DB_SCHEMA`; se mudar o schema, ajuste também os nomes nos dois scripts SQL.
5. Na pasta `v2`, execute `docker compose up --build -d`. O portal fica em `http://localhost:18080`; o schema da V1 permanece em `http://localhost:8080`.
6. A V2 usa os usuários existentes da V1; o bootstrap inicial não será exibido quando já houver usuários cadastrados.

Para parar somente a V2, use `docker compose down` dentro de `v2`; isso não remove os dados da V1. Não use `docker compose down -v` na V1.

Para compilar e testar sem Docker, na pasta `v2`, use `mvn test` com Maven e JDK 22.

## Dados da V1

As versões compartilham UUIDs, usuários, movimentações, internações, auditoria e fotos no schema `entrada_saida_pessoas`. Não há cópia nem sincronização: todas as gravações são compartilhadas. O script SQL de compatibilidade é aditivo e idempotente, mas deve ser testado primeiro em backup/homologação. O antigo schema/volume isolado da V2, se já existir, não é usado nem removido por esta configuração.

`database/init-schemas.sql` e `database/init-users.sh` são arquivos legados da configuração isolada da V2; o Compose atual não os executa.

As credenciais e chaves de autenticação de exemplo são apenas locais; use um gestor de segredos, habilite `SESSION_COOKIE_SECURE=true` atrás de HTTPS e faça rotação de chaves em ambientes reais.