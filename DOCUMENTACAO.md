# Controle de Entrada e Saída de Pessoas — Documentação do Projeto

Dezembro de 2026

## Visão geral

O sistema controla quem entra e sai de um complexo hospitalar dividido em unidades (HC1, HC2, HC3, HC4, COAD, MP, CPQ e DIPAT), registra quem fez cada operação e guarda o histórico por ano. É uma aplicação web em Java (Spring Boot) com telas em Thymeleaf, banco MySQL em Docker e login por CPF.

Ele cobre três fluxos de portaria e um conjunto de recursos de controle:

- **Pessoas (visitantes e prestadores):** cadastro, registro de entrada e de saída, histórico e último movimento de cada pessoa.
- **Internação:** pacientes internados e seus acompanhantes, com limites de acompanhantes por paciente, alta ou óbito e saída automática dos acompanhantes.
- **Fotos de cadastro:** foto por webcam ou arquivo para pessoa, paciente e acompanhante, guardada no banco.
- **Controle:** usuários com perfis e unidades, verificação em duas etapas (2FA), auditoria de todas as ações, backup anual e importação de backup.

### Perfis de acesso

O perfil de cada usuário define o que ele vê e altera. Todo acesso a dados de pessoas, pacientes e acompanhantes também é limitado às unidades atribuídas ao usuário.

| Perfil | Papel | O que pode fazer |
| --- | --- | --- |
| `ROLE_GERAL` | Administrador Geral | Tudo, em todas as unidades: usuários de qualquer perfil, logs de auditoria, backup e importação, reset de 2FA e limites de acesso sem 2FA. |
| `ROLE_SISTEMA` | Administrador do Sistema | Gerencia usuários comuns, exclui registros de internação e altera limites de acompanhantes, nas unidades que possui. Também exclui pessoas (visitantes). |
| `ROLE_USER` | Operador | Cadastra pessoas, registra entradas e saídas e consulta históricos, só nas unidades atribuídas. Não exclui cadastros nem gerencia usuários. |

Um usuário que não é `ROLE_GERAL` só cria usuários com perfil `ROLE_USER`; o sistema força esse valor no servidor.

## Tecnologias e arquitetura

A aplicação segue a arquitetura em camadas do Spring MVC: o navegador chama um controller, que delega a regra de negócio a um service, que lê e grava por meio de repositories JPA. Todos os erros passam por um tratador global.

| Camada | Pacote | Responsabilidade |
| --- | --- | --- |
| Apresentação | `templates/`, `static/css`, `static/js` | Páginas Thymeleaf, folha de estilos única (`estilo.css`) e script de captura de foto (`captura-foto.js`). |
| Controllers | `controller` | Recebem a requisição, validam os dados e escolhem a tela ou o redirecionamento. |
| Services | `service` | Regras de negócio, permissão por unidade, auditoria e backup. |
| Repositories | `repository` | Consultas JPA (Spring Data) e SQL dos backups anuais. |
| Modelo | `model`, `dto` | Entidades do banco e objetos de formulário com validação. |
| Configuração | `configuration` | Spring Security, interceptador de 2FA, usuário da requisição e migrações de inicialização. |
| Exceções | `exception` | Hierarquia `SistemaException` e `GlobalExceptionHandler`. |

### Stack

| Item | Versão ou detalhe |
| --- | --- |
| Linguagem | Java 22 |
| Framework | Spring Boot 3.3.0 (MVC, Data JPA, Security, Validation) |
| Telas | Thymeleaf com `thymeleaf-extras-springsecurity6` |
| Banco | MySQL 8.0 em Docker; Hibernate com `ddl-auto: validate, esquema pelo Flyway` |
| 2FA | Biblioteca `dev.samstevens.totp` (código TOTP de 6 dígitos, compatível com Google Authenticator) e ZXing para o QR Code |
| Documentação da API | springdoc-openapi 2.5.0 |
| Empacotamento | Dockerfile em dois estágios (Maven, depois JRE) e `docker-compose.yml` com banco e aplicação |
| Fuso horário | `America/Sao_Paulo`, fixado na inicialização |

## Funcionalidades

### Acesso ao sistema

A página inicial (`/`) é a tela de login: o usuário entra com CPF e senha (senhas gravadas com BCrypt). Se o 2FA estiver ativo, o sistema pede o código de 6 dígitos em `/login-2fa` antes de liberar o acesso; sem 2FA, o usuário vai direto para `/pessoas`. Na primeira execução, com a tabela de usuários vazia, o sistema cria o Administrador Geral inicial (CPF `00000000000`, senha `admin123`).

O menu superior é um fragmento único (`fragments/header.html`) e mostra à pessoa logada apenas o que o perfil dela permite. Todo usuário autenticado pode alterar a própria senha em um modal da página inicial, informando a senha antiga.

### Pessoas (visitantes e prestadores)

Tela `/pessoas`, controlada por `PessoaController` e `PessoaService`.

- **Lista com busca instantânea.** A busca por nome, CPF, identidade ou telefone atualiza a tabela por AJAX (`/pessoas/buscar`), sem recarregar a página. A tabela é paginada e ordenada por clique no cabeçalho (A–Z ou Z–A); só campos de uma lista permitida são aceitos na ordenação.
- **Último movimento.** Cada linha mostra a última entrada e saída da pessoa. Os últimos registros da página inteira vêm de uma só consulta (`buscarUltimosRegistrosPorPessoas`), não de uma por linha.
- **Cadastro e edição.** Campos: nome, unidade, setor, andar e paciente visitado (obrigatórios); CPF, identidade, telefone, observação e foto (opcionais). CPF e telefone são gravados só com números e o CPF não pode se repetir. Usuários comuns só cadastram e editam pessoas das suas unidades, e não podem transferir um cadastro para uma unidade sem permissão.
- **Histórico da pessoa.** `/pessoas/{id}/historico` lista todas as entradas e saídas, da mais recente para a mais antiga, com o operador de cada movimento.
- **Exclusão.** Remove a pessoa e, em cascata, os registros dela, e grava o fato na auditoria.

### Entrada e saída

Os botões da lista chamam `POST /registros/entrada` e `POST /registros/saida` (`RegistroController` e `RegistroService`).

1. **Entrada:** cria um registro com a hora atual, o operador e uma cópia da unidade, setor, andar e paciente da pessoa naquele momento. Se a pessoa já tem uma entrada sem saída, o sistema recusa com a mensagem "Pessoa já possui uma entrada aberta".
2. **Saída:** preenche a hora de saída e o operador no registro aberto. Um registro já finalizado não aceita nova saída.
3. **Histórico fiel:** cada registro guarda o operador como vínculo com o usuário e também como nome e CPF em texto, então o histórico continua legível mesmo se o usuário for excluído depois.
4. **Operações simultâneas:** a pessoa e o registro são lidos com bloqueio de linha no banco, e as entidades de movimento têm controle de versão. Dois cliques rápidos ou dois operadores ao mesmo tempo não geram duas entradas abertas.

### Internação: pacientes e acompanhantes

Tela `/internacao` (`InternacaoController` e `InternacaoService`). Ela mostra duas tabelas, uma de pacientes internados e outra de acompanhantes, cada uma com busca, ordenação e paginação próprias (5, 10, 25, 50 ou 100 linhas). Três filtros controlam o que aparece: **Todos**, **Em andamento** (pacientes internados e acompanhantes presentes) e **Histórico encerrado**.

**Paciente internado**

- **Entrada:** exige nome, CPF, unidade, andar e leito. Se o CPF já existe, o sistema reaproveita o cadastro e abre uma nova internação; se a pessoa já está internada ou teve óbito, recusa.
- **Saída:** o operador escolhe **Alta** ou **Óbito**. Ao registrar a saída, todos os acompanhantes que ainda estão presentes recebem saída automática, cada uma com seu log de auditoria.
- **Reentrada:** um paciente com alta pode voltar a ser internado; um paciente com óbito não.
- **Limites de acompanhantes:** cada paciente tem um limite de acompanhantes simultâneos (padrão 1) e um limite total de acompanhantes ativos (padrão 5). O valor 0 significa ilimitado. Só `ROLE_GERAL` e `ROLE_SISTEMA` alteram esses limites, e qualquer limite diferente do padrão exige informar quem autorizou (nome e cargo), que fica gravado e vai para a auditoria.
- **Editar e excluir:** a edição atualiza os dados e a foto; a exclusão é permitida a `ROLE_GERAL` e `ROLE_SISTEMA`.
- **Histórico:** `/internacao/paciente/{id}/historico` mostra o log de auditoria do paciente.

**Acompanhante**

- **Entrada:** exige o paciente vinculado e só é aceita se o paciente está internado, se não excede o limite simultâneo, se não excede o limite total de ativos e se o CPF não está presente em outro vínculo. Acompanhante desativado não entra.
- **Reentrada e saída:** o mesmo cadastro é reutilizado nas visitas seguintes, com nova hora de entrada; a saída registra a hora e o operador.
- **Ativar e desativar:** desativar um acompanhante presente registra a saída dele automaticamente; reativar só é aceito se o paciente não estourar o limite total.
- **Editar, excluir e histórico:** as mesmas permissões do paciente.

Em todas as operações o sistema confere se o usuário tem a unidade do paciente ou do acompanhante e grava o operador de entrada e de saída como vínculo e como nome e CPF em texto. O paciente e o acompanhante são lidos com bloqueio de linha, e as entidades têm controle de versão para impedir alterações simultâneas.

### Fotos de cadastro

Pessoa, paciente e acompanhante podem ter uma foto, tirada pela webcam ou enviada como arquivo (`captura-foto.js`, `FotoCadastroService` e `FotoCadastroController`).

- **No navegador:** a captura reduz a imagem a no máximo 1280 pixels de largura e gera um JPEG; arquivos grandes são recomprimidos com qualidade decrescente até caberem no limite. A webcam só funciona em HTTPS ou em `localhost`, e a tela explica cada falha de permissão ou de dispositivo.
- **No servidor:** aceita só JPEG ou PNG de até 5 MB, com no máximo 6000 pixels por lado e 16 milhões de pixels no total; PNG é convertido para JPEG. O servidor confere o conteúdo real da imagem e não confia na extensão do arquivo.
- **Armazenamento:** a foto fica na tabela `fotos_cadastro`, identificada pelo tipo e pelo CPF. Se o CPF do cadastro muda e nenhuma foto nova é enviada, a foto antiga é copiada para o novo CPF.
- **Exibição:** `GET /fotos/{tipo}/{cpf}` entrega a imagem só a quem tem acesso à unidade do cadastro; sem permissão ou sem foto, responde 404. A resposta usa `nosniff` e não fica em cache do navegador.

### Usuários

Tela `/usuarios`, restrita a `ROLE_SISTEMA` e `ROLE_GERAL` (`UsuarioController` e `UsuarioService`).

- **Cadastro e edição:** nome completo, CPF (login), senha, perfil e unidades. A senha é obrigatória só para usuários novos; na edição, deixá-la em branco mantém a atual. O CPF não pode se repetir.
- **Quem vê quem:** `ROLE_GERAL` lista todos os usuários e escolhe o perfil; `ROLE_SISTEMA` lista e cria apenas usuários `ROLE_USER`.
- **Exclusão:** ninguém exclui a si mesmo. Antes de apagar, o sistema copia o nome e o CPF do usuário para os cadastros e registros que ele criou, para o histórico não perder o responsável.
- **Senha própria:** `POST /usuarios/alterar-senha-propria` exige a senha antiga e está disponível a qualquer perfil.

## Segurança

A segurança é configurada em `SecurityConfig` e nas classes de apoio do pacote `configuration`.

### Autenticação

- **Login:** formulário na raiz (`/`), processado em `/login`, com CPF como usuário. As senhas são guardadas com BCrypt.
- **Rotas públicas:** apenas `/`, `/css/**`, `/js/**` e `/images/**`. Todo o resto exige login.
- **Sessão expirada:** se um POST chega com uma sessão que já não vale, o usuário volta ao login com o aviso `sessaoExpirada`, em vez de ver uma página de erro.

### Perfis e permissões por rota

| Rota | Quem acessa |
| --- | --- |
| `/pessoas/**`, `/registros/**`, internação e demais telas | `USER`, `SISTEMA`, `GERAL` |
| `DELETE /pessoas/**` | `SISTEMA`, `GERAL` na rota; o service também libera os dois |
| `/usuarios/**` | `SISTEMA`, `GERAL` |
| `/usuarios/alterar-senha-propria` | `USER`, `SISTEMA`, `GERAL` |
| `/2fa/**` | `USER`, `SISTEMA`, `GERAL` |
| `/login-2fa` | somente `ROLE_PRE_AUTH_2FA` (estado intermediário) |
| `/2fa/resetar/{id}` e `/2fa/gerenciar-acessos/{id}` | só `ROLE_GERAL`, conferido no controller |

Além do perfil, cada usuário só enxerga dados das unidades a ele associadas.

### Autenticação em duas etapas (2FA)

Usa códigos TOTP de 6 dígitos, compatíveis com aplicativos autenticadores (`MfaController` e `MfaService`).

1. **Login com 2FA ativo:** depois de validar CPF e senha, o `TwoFactorAuthenticationSuccessHandler` troca as permissões por `ROLE_PRE_AUTH_2FA` e envia o usuário a `/login-2fa`. Nessa fase ele não acessa nenhuma outra tela. O código correto libera o acesso completo.
2. **Ativar:** em `/2fa/configurar` o sistema gera uma chave temporária (guardada só na sessão) e mostra um QR Code e a chave em texto. A chave só é gravada no usuário depois que ele digita um código válido.
3. **Desativar:** exige um código válido.
4. **Login sem 2FA:** cada acesso conta em `acessosSemMfa` (`LoginSuccessListener`). Quando a contagem passa de `limiteAcessosSemMfa` (padrão 3), o `MfaInterceptor` redireciona todas as telas, exceto `/2fa/**` e `/logout`, para `/2fa/configurar?bloqueado=true` até o usuário ativar o 2FA.
5. **Administração:** o Geral pode resetar o 2FA de outro usuário (remove a chave, desativa e zera a contagem), zerar a contagem ou alterar o limite. Cada ação fica no log de auditoria.

### Acesso negado

O `AcessoNegadoHandler` não mostra erro 403. Ele redireciona com `?bloqueio=1`, e a tela exibe o aviso de bloqueio. Quem tenta ações em `/registros/**` volta à lista de pessoas em que estava, e o destino do `Referer` só é aceito se for dentro de `/pessoas`, o que impede redirecionamento para sites externos.

### Auditoria

O `AuditoriaService.registrar` grava no `LogAuditoria` quem fez, a ação, a entidade, o alvo e os detalhes. Para pessoas e usuários, `compararEDetalharPessoa` e `compararEDetalharUsuario` descrevem os campos alterados (valor anterior e novo). A tela `/auditoria/logs` lista tudo com paginação.

## Backup e arquivamento anual

Tudo fica em `/auditoria/backup` e só o `ROLE_GERAL` acessa (`AuditoriaController` e `BackupService`). O objetivo é guardar o histórico de cada ano em tabelas próprias, sem perder dados e sem deixar o sistema pesado.

### Arquivar um ano

`BackupService.arquivarAno(ano, apagar)` aceita anos de 2000 a 2100 e cria, se não existirem, as tabelas `registros_ANO`, `pessoas_ANO`, `logs_ANO`, `pacientes_internados_ANO` e `acompanhantes_ANO`, com a mesma estrutura das originais. Todo o trabalho roda em uma única transação: se algo falhar, nada é copiado nem apagado.

| Modo | O que faz |
| --- | --- |
| **Backup e manter** | Copia para as tabelas do ano e não remove nada do sistema. |
| **Backup e apagar** | Copia e, em seguida, remove do sistema o que já está no backup (registros, pessoas, internados e acompanhantes). Exige digitar `APAGAR <ano>`; qualquer outro texto cancela sem alterar nada. |

- **Pode repetir:** registros e acompanhantes que já estão no backup não são copiados de novo; pessoas e pacientes internados são atualizados com a versão mais recente.
- **Resultado:** a tela informa quantos itens foram copiados (e apagados, no modo apagar), e a operação fica registrada no log como `BACKUP_E_MANTER` ou `BACKUP_E_APAGAR`.

### Consultar backups

Por ano, o Geral abre telas somente de leitura: pessoas (`/auditoria/backup/pessoas`), histórico de entradas e saídas de uma pessoa (`/historico`), logs do ano (`/logs-ano`) e internação (`/internacao`). `verificarExistenciaBackup(ano)` indica se o ano já foi arquivado.

### Importar um backup SQL

`POST /auditoria/backup/importar` restaura um arquivo `.sql` e exige digitar `IMPORTAR`. Antes de tocar no banco, `importarSql` lê o arquivo inteiro e recusa o que seria perigoso, sempre com a mensagem "Nada foi alterado no banco":

- arquivo vazio, ou sem extensão `.sql`;
- dump de servidor (`CREATE DATABASE`, `DROP DATABASE`);
- dump com rotinas, gatilhos ou eventos (`DELIMITER`);
- dump antigo gerado sem `--hex-blob` (identificadores em `_binary`, que não restauram com segurança).

Comandos sobre tabelas de log são ignorados, para que a importação não sobrescreva o log de auditoria atual. O limite de upload é de 50 MB. Se a restauração falhar no meio, a mensagem avisa que o banco pode estar parcialmente restaurado e orienta refazer a importação.

### Backup automático

`BackupAutomaticoService` roda em 1º de janeiro, às 01:00, e arquiva o ano anterior no modo **manter** (nunca apaga). Falhas vão para o log da aplicação sem derrubar o sistema.

### Scripts de backup físico

`backup-banco.bat` (Windows) e o equivalente `.sh` (Linux) usam `mysqldump` dentro do container Docker e gravam em `backups/`:

- `backup_<banco>_<data>.sql`: o banco da aplicação inteiro, no formato aceito pela tela de importação;
- `backup_servidor_completo_<data>.sql`: todos os bancos e usuários do MySQL, para desastre, restaurado só por linha de comando.

A configuração fica no topo do script (container, banco, usuário, senha, destino). Por padrão apaga backups com mais de 30 dias (`DIAS_RETENCAO`, `0` desliga) e gera o dump do servidor (`SERVIDOR_COMPLETO`). Pode ser agendado no Agendador de Tarefas do Windows ou no cron.

## Modelo de dados

O banco é MySQL 8. O esquema é versionado pelo Flyway (pasta db/migration, com o V1 como esquema inicial) e o Hibernate apenas o confere (`ddl-auto: validate`). Há ainda pequenas migrações em Java na inicialização (`FotoCadastroSchemaMigration`, `AcompanhanteStatusMigration`). Os identificadores são UUID.

### Entidades

| Entidade (tabela) | Para que serve | Campos principais |
| --- | --- | --- |
| `Usuario` (`usuarios`) | Quem usa o sistema | nome completo, CPF único, senha (BCrypt), perfil, unidades (tabela `usuario_unidades`), segredo e estado do 2FA, contagem e limite de acessos sem 2FA |
| `Pessoa` (`pessoas`) | Visitante ou prestador | nome, CPF, identidade, telefone, unidade, setor, andar, paciente visitado, observação, usuário responsável |
| `Registro` (`registros`) | Uma passagem: entrada e saída | hora de entrada e de saída, unidade, setor, andar, paciente, quem registrou a entrada e a saída |
| `PacienteInternado` (`pacientes_internados`) | Paciente em Internação | nome, CPF único, telefone, unidade, andar, leito, observação, status, horas de entrada e saída, limites de acompanhantes, autorizado por |
| `Acompanhante` (`acompanhantes`) | Acompanhante de um paciente | nome, CPF, telefone, unidade, andar, leito, horas de entrada e saída, ativo, quem registrou |
| `FotoCadastro` (`fotos_cadastro`) | Foto de cadastro | tipo, CPF, nome do arquivo, tipo do conteúdo, imagem (`LONGBLOB`); única por tipo e CPF |
| `LogAuditoria` (`log_auditoria`) | Trilha de auditoria | data e hora, CPF e nome de quem agiu, ação, entidade, alvo, detalhes (texto) |

### Enums

- **`Unidade`:** HC1, HC2, HC3, HC4, COAD, MP, CPQ e DIPAT.
- **`StatusInternacao`:** INTERNADO, ALTA e ÓBITO.
- **`TipoFotoCadastro`:** PESSOA, PACIENTE e ACOMPANHANTE.
- **Perfil do usuário:** guardado como texto (`ROLE_GERAL`, `ROLE_SISTEMA`, `ROLE_USER`).

### Relacionamentos

- Uma `Pessoa` tem muitos `Registro`; ao excluir a pessoa, seus registros vão junto.
- Um `PacienteInternado` tem muitos `Acompanhante`; ao excluir o paciente, os acompanhantes vão junto.
- `Registro`, `Pessoa`, `PacienteInternado` e `Acompanhante` apontam para o `Usuario` que fez a entrada ou a saída. Todas as ligações são `LAZY`.
- Esses registros também guardam uma cópia do **nome e CPF** do usuário. Se o usuário for excluído, o histórico continua mostrando quem foi o responsável.
- A foto não tem chave estrangeira: liga-se ao cadastro pelo tipo e pelo CPF.

### Controle de concorrência

`Pessoa`, `Registro`, `PacienteInternado` e `Acompanhante` têm o campo `version` (`@Version`). Se duas pessoas editarem o mesmo cadastro ao mesmo tempo, a segunda grava com um aviso de conflito em vez de sobrescrever a primeira (ver Exceções).

### Tabelas anuais

Cada ano arquivado cria `registros_ANO`, `pessoas_ANO`, `pacientes_internados_ANO`, `acompanhantes_ANO` e `logs_ANO`, com a estrutura das originais (ver Backup e arquivamento anual).

## Tratamento de exceções

O sistema nunca mostra uma pilha de erro ao usuário. Os erros esperados viram mensagens claras em português, e os inesperados são registrados no log com uma mensagem genérica na tela.

### Exceções do sistema

Todas herdam de `SistemaException`, que carrega um título, uma mensagem para o usuário e o status HTTP.

| Classe | Título | Status | Quando é lançada |
| --- | --- | --- | --- |
| `RegraNegocioException` | Operação não permitida (ou título informado) | 422 | Violação de uma regra: limite de acompanhantes, ano inválido, arquivo de importação recusado |
| `CpfDuplicadoException` | CPF duplicado | 422 | CPF já cadastrado como paciente ou acompanhante (especializa a anterior) |
| `CpfPessoaDuplicadoException` | CPF duplicado | 422 | CPF já cadastrado como pessoa (especializa a anterior) |
| `RecursoNaoEncontradoException` | Registro não encontrado | 404 | Pessoa, registro, paciente ou usuário que não existe |
| `AcessoNegadoException` | Acesso negado | 403 | Ação fora do perfil ou da unidade do usuário |

### Como o erro chega à tela

`GlobalExceptionHandler` (`@ControllerAdvice`) escolhe o formato pelo tipo de requisição, o que evita telas quebradas e laços de redirecionamento:

- **Busca ou AJAX** (cabeçalho `X-Requested-With` ou URL terminada em `/buscar`): devolve só o trecho de mensagem (`error :: mensagemParcial`), que a página encaixa no lugar da lista.
- **GET:** renderiza a página `error` com status, título e mensagem.
- **POST, PUT ou DELETE:** guarda a mensagem como aviso temporário (flash) e redireciona de volta para a tela de origem (`Referer`). Erros da Internação voltam sempre para `/internacao`; sem origem válida, vai para `/pessoas`.

### Erros tratados além dos do sistema

| Situação | Status | Mensagem ao usuário |
| --- | --- | --- |
| Acesso negado do Spring Security | 403 | Acesso negado |
| Formulário com campos inválidos | 400 | Dados inválidos, com a lista dos campos |
| Parâmetro com tipo errado, ordenação inválida, argumento ilegal | 400 | Requisição inválida |
| Parâmetro obrigatório ausente, corpo ilegível | 400 | Parâmetro ausente / Dados inválidos |
| Método HTTP não permitido | 405 | Método não permitido |
| Falha no upload ou arquivo acima de 50 MB | 400 / 413 | Falha no upload / Arquivo muito grande |
| Banco de dados fora do ar | 503 | Serviço temporariamente indisponível |
| Edição simultânea do mesmo cadastro (`@Version`) | 409 | Registro alterado por outro operador |
| Estado inválido da operação (`IllegalStateException`) | 409 | Conflito de operação |
| CPF repetido que escapou da checagem (corrida entre dois operadores) | 409 | CPF já cadastrado |
| Outra violação de integridade do banco | 409 | Conflito de dados |
| Página ou arquivo inexistente | 404 | Página não encontrada |
| Qualquer outro erro | 500 | Erro interno do sistema (detalhe só no log) |

## Desempenho e testes

### Medidas de desempenho e consistência

| Medida | Efeito |
| --- | --- |
| `open-in-view: false` | A conexão com o banco é liberada ao fim do service, não ao fim da renderização da página. |
| Ligações `LAZY` com `@EntityGraph` | Os dados relacionados só são carregados quando a tela precisa, e numa única consulta, evitando o problema de N+1 consultas. |
| Paginação | Pessoas, Internação e log de auditoria carregam uma página por vez. |
| Índices nas tabelas | Pessoa, Registro, Paciente e Acompanhante têm índices declarados nas entidades para as buscas mais comuns. |
| Compressão HTTP | Respostas de HTML, CSS, JavaScript e JSON acima de 1 KB são comprimidas. |
| Cache de arquivos estáticos | CSS, JavaScript e imagens ficam 7 dias no cache do navegador. |
| Bloqueio otimista (`@Version`) | Duas edições simultâneas não se sobrescrevem; a segunda recebe um aviso. |
| Bloqueio pessimista (consultas `...ComBloqueio`) | Em operações críticas, como entrada e saída, dois operadores não mexem no mesmo registro ao mesmo tempo, o que evita registros duplicados. |
| Foto fora das listas | A imagem fica em tabela própria e só é lida quando exibida, sem pesar nas consultas de cadastro. |
| Arquivamento anual | Mover anos antigos para as tabelas `_ANO` mantém as tabelas ativas pequenas. |

### Testes automatizados

Usam JUnit 5 com `spring-boot-starter-test`. No projeto enviado estão:

| Classe | O que verifica |
| --- | --- |
| `PessoasApplicationTests` | O contexto do Spring sobe. |
| `GlobalExceptionHandlerTests` | Status e mensagem de cada exceção e o formato da resposta (GET, AJAX e POST). |
| `AcessoNegadoHandlerTests` | Redirecionamento de acesso negado e proteção contra destinos externos. |
| `FotoCadastroServiceTests` | Validação e conversão das fotos. |
| `FotoCadastroTemplateTests` e `InternacaoTemplateTests` | As telas Thymeleaf renderizam sem erro. |
| `RegistroRepositoryTests` e `InternacaoPaginacaoRepositoryTests` | Consultas e paginação dos repositórios. |

Um pacote adicional com 20 classes de teste (services, controllers, handlers e repositórios) foi entregue à parte. Elas foram escritas sem acesso ao Maven neste ambiente e **ainda não foram executadas**: rode `./mvnw test` e corrija o que o compilador ou os testes apontarem.

Para executar tudo: `./mvnw test` na pasta do projeto.

## Referência de classes e métodos

Pacote base: `com.br.entrada.saida.pessoas`. O fluxo de uma requisição é sempre controller → service → repository.

### Controllers e rotas

**`PessoaController`** (`/pessoas`)

| Rota | Função |
| --- | --- |
| `GET /pessoas` | Lista paginada das pessoas das unidades do usuário, com o último registro de cada uma |
| `GET /pessoas/buscar` | Busca por termo; devolve só o trecho da lista (AJAX) |
| `GET /pessoas/novo` | Formulário de cadastro |
| `POST /pessoas` | Cria ou atualiza uma pessoa, com foto opcional |
| `GET /pessoas/{id}/editar` | Formulário de edição |
| `GET /pessoas/{id}/historico` | Histórico paginado de entradas e saídas |
| `DELETE /pessoas/{id}` | Exclui a pessoa e seus registros |

**`RegistroController`** (`/registros`)

| Rota | Função |
| --- | --- |
| `POST /registros/entrada` | Registra a entrada de uma pessoa |
| `POST /registros/saida` | Registra a saída do registro aberto |

**`InternacaoController`** (`/internacao`)

| Rota | Função |
| --- | --- |
| `GET /internacao` | Painel de pacientes e acompanhantes, com busca, paginação e filtros de ativos e histórico |
| `GET /paciente/novo` e `/acompanhante/novo` | Formulários de cadastro |
| `POST /paciente` e `/acompanhante` | Cadastram e registram a primeira entrada |
| `POST /paciente/entrada/{id}` e `/acompanhante/entrada/{id}` | Nova entrada de quem já foi cadastrado |
| `POST /paciente/saida/{id}` | Saída do paciente como alta ou óbito; encerra os acompanhantes ativos |
| `POST /acompanhante/saida/{id}` | Saída do acompanhante |
| `POST /paciente/editar/{id}` e `/acompanhante/editar/{id}` | Edição de dados e foto |
| `POST /paciente/deletar/{id}` e `/acompanhante/deletar/{id}` | Exclusão |
| `POST /acompanhante/alternar-status/{id}` | Ativa ou inativa o acompanhante |
| `GET /paciente/{id}/historico` e `/acompanhante/{id}/historico` | Histórico de auditoria do paciente ou acompanhante |

**`UsuarioController`** (`/usuarios`)

| Rota | Função |
| --- | --- |
| `GET /usuarios` | Lista de usuários |
| `GET /usuarios/novo` e `/usuarios/{id}/editar` | Formulários |
| `POST /usuarios` | Cria ou atualiza usuário |
| `DELETE /usuarios/{id}` | Exclui usuário |
| `POST /usuarios/alterar-senha-propria` | Troca a própria senha |

**`MfaController`**

| Rota | Função |
| --- | --- |
| `GET` e `POST /login-2fa` | Tela e validação do código no login |
| `GET /2fa/configurar` | QR Code e chave para ativar |
| `POST /2fa/ativar` e `/2fa/desativar` | Liga ou desliga o 2FA, mediante código válido |
| `POST /2fa/resetar/{id}` | Geral remove o 2FA de um usuário |
| `POST /2fa/gerenciar-acessos/{id}` | Geral zera a contagem ou altera o limite de acessos sem 2FA |

**`AuditoriaController`** (`/auditoria`, só Geral nas telas de backup)

| Rota | Função |
| --- | --- |
| `GET /auditoria/logs` | Log de auditoria paginado |
| `GET /auditoria/backup` | Tela de backup, anos arquivados e importação |
| `GET /auditoria/backup/pessoas`, `/historico`, `/logs-ano`, `/internacao` | Consulta dos dados arquivados de um ano |
| `POST /auditoria/backup/arquivar` | Arquiva um ano (manter ou apagar) |
| `POST /auditoria/backup/importar` | Importa um arquivo `.sql` |

**`FotoCadastroController`:** `GET /fotos/{tipo}/{cpf}` entrega a foto. **`GlobalControllerAdvice`** coloca o usuário logado em todas as telas e monta o aviso de 2FA obrigatório ("restam N acessos").

### Services

**`PessoaService`**

| Método | Função |
| --- | --- |
| `isAdmin` | Diz se o usuário é Geral (perfil que vê todas as unidades) |
| `listarPorUsuario`, `listarPorUsuarioPaginado` | Pessoas das unidades do usuário (todas, para o Geral) |
| `buscarPorTermoEUsuario`, `buscarPorTermoEUsuarioPaginado` | Busca por nome, CPF ou outro termo dentro do que o usuário pode ver |
| `buscarPorId`, `buscarComUsuarioResponsavel` | Localiza uma pessoa, falhando com 404 se não existir |
| `salvar` | Valida CPF duplicado e permissão na unidade, grava a pessoa, atualiza a foto e registra a auditoria com antes e depois |
| `deletar` | Exclui a pessoa e seus registros; Geral e Sistema |

**`RegistroService`**

| Método | Função |
| --- | --- |
| `registrarEntrada` | Abre um registro com hora e operador; recusa se a pessoa já está dentro |
| `registrarSaida` | Fecha o registro com hora e operador; recusa se já foi fechado |
| `buscarRegistrosAbertos`, `buscarRegistroAbertoPorPessoa` | Quem está dentro agora |
| `buscarHistoricoPorPessoaPaginado` | Histórico de uma pessoa |
| `buscarUltimoRegistroDaPessoa`, `buscarUltimosRegistrosPorPessoas` | Último registro de uma ou de várias pessoas (usado na lista, sem consulta por linha) |

**`InternacaoService`**

| Método | Função |
| --- | --- |
| `isAdmin`, `validarPermissaoUnidade`, `podeAlterarLimiteAcompanhantes` | Regras de perfil e de unidade |
| `listarPacientes...` e `listarAcompanhantes...` (por usuário, paginado, ativos) | Consultas da tela de Internação |
| `registrarEntradaPaciente`, `registrarNovaEntradaPaciente` | Cadastra e interna; ou reinterna quem já existe |
| `registrarSaidaPaciente` | Alta ou óbito, com saída automática dos acompanhantes |
| `registrarEntradaAcompanhante`, `registrarNovaEntradaAcompanhante` | Cadastra e registra entrada, respeitando os limites |
| `registrarSaidaAcompanhante`, `alternarStatusAcompanhante` | Saída e ativação ou inativação |
| `editarPaciente`, `editarAcompanhante` | Atualiza dados e foto, com auditoria |
| `excluirPaciente`, `excluirAcompanhante` | Exclusão com auditoria |
| `buscarLogsPaciente`, `buscarLogsAcompanhante` | Histórico de auditoria de um deles |

**`UsuarioService`**

| Método | Função |
| --- | --- |
| `listarTodos`, `buscarPorId` | Consulta |
| `salvar` | Cria ou edita (CPF único, senha em BCrypt, perfil e unidades), com auditoria |
| `deletar` | Exclui, preservando nome e CPF nos registros; ninguém exclui a si mesmo |
| `alterarSenha` | Troca a senha exigindo a antiga |

**`AuditoriaService`:** `registrar` grava o log; `compararEDetalharPessoa` e `compararEDetalharUsuario` descrevem o que mudou; `listarTodosPaginados` alimenta a tela de logs; os métodos `...PorAnoBackup` leem as tabelas arquivadas.

**`BackupService`:** `arquivarAno`, `verificarExistenciaBackup`, `importarSql`. **`BackupAutomaticoService`:** `executarBackupAnual` (cron). **`FotoCadastroService`:** `atualizarFoto`, `buscarFoto`, `normalizarCpf` (deixa só dígitos). **`MfaService`:** `gerarNovaChaveSecreta`, `gerarQrCodeDataUri`, `validarCodigo`. **`AutenticacaoService`:** `loadUserByUsername` carrega o usuário pelo CPF para o Spring Security.

### Configuração

| Classe | Função |
| --- | --- |
| `SecurityConfig` | Regras de acesso, login, logout e BCrypt |
| `TwoFactorAuthenticationSuccessHandler` | Desvia para a tela do código quando o 2FA está ativo |
| `MfaInterceptor`, `WebConfig` | Bloqueia o sistema após o limite de acessos sem 2FA |
| `LoginSuccessListener` | Conta os acessos sem 2FA |
| `AcessoNegadoHandler` | Redireciona acessos negados |
| `UsuarioLogadoContexto` | Carrega o usuário logado uma vez por requisição |
| `DadosIniciaisConfig` | Cria o administrador inicial se não houver usuários |
| `FotoCadastroSchemaMigration`, `AcompanhanteStatusMigration` | Ajustes de esquema na inicialização |

### Repositórios e DTOs

Um repositório Spring Data por entidade (`PessoaRepository`, `RegistroRepository`, `PacienteInternadoRepository`, `AcompanhanteRepository`, `UsuarioRepository`, `LogAuditoriaRepository`, `FotoCadastroRepository`), com consultas por unidade, busca por termo e versões com bloqueio. Os dados de formulário chegam em `PessoaRequestDTO`, `UsuarioRequestDTO`, `PacienteInternadoRecord` e `AcompanhanteRecord`.

## Como executar e operar

### Requisitos

Docker com Docker Compose. Para rodar fora do Docker: Java 22 e Maven (o projeto traz `mvnw`), mais um MySQL 8 acessível.

### Configuração (`.env`)

Na raiz do projeto, crie o arquivo `.env`, que não deve ir para o Git. O `docker-compose.yml` lê estas variáveis:

```
DB_NAME=entrada_saida_pessoas
DB_USER=root
DB_PASSWORD=<senha forte>
DB_PORT=3306
```

### Subir o sistema

- **Atalhos:** `iniciar.bat` (Windows) e `iniciar.sh` (Linux e Mac) compilam o JAR se for preciso e sobem o Docker. Se o volume do banco já existe, preservam os dados.
- **Manual:** `docker compose up -d --build`. O Dockerfile compila com Maven em Java 22 e executa a aplicação em uma imagem JRE.
- **Endereço:** `http://localhost:8080`. O MySQL fica na porta definida em `DB_PORT`, com o contêiner `mysql_db`, fuso `America/Sao_Paulo` e dados no volume `mysql_data`.
- **Atualizar o código:** `atualizar.bat`, ou `docker compose build --no-cache` seguido de `docker compose up -d`.

### Primeiro acesso

Sem nenhum usuário no banco, `DadosIniciaisConfig` cria o **Administrador Geral**: CPF `00000000000`, senha `admin123`. Entre, cadastre os usuários reais, ative o 2FA e troque essa senha (ou exclua esse usuário depois de criar outro Geral).

### Migrações de banco (Flyway)

O esquema é versionado em `src/main/resources/db/migration/`. O `V1__esquema_inicial.sql` descreve as tabelas atuais; mudanças futuras entram como `V2__...sql`, `V3__...sql`, e um arquivo já aplicado nunca é editado.

- **Banco com dados:** o Flyway cria `flyway_schema_history`, marca a versão 1 como aplicada (`baseline-on-migrate`) e não altera nada.
- **Banco novo:** executa o V1 e cria as tabelas. As tabelas anuais ficam de fora, porque o arquivamento as cria.
- **Compose:** `SPRING_JPA_HIBERNATE_DDL_AUTO` passa a `validate`, e o serviço `app` só sobe depois do `healthcheck` do MySQL.
- **Variável do banco:** o `.env` usa `DB_PASSWORD` (e `DB_USER=root`).

### Rotina de operação

- **Backup diário:** agende `backup-banco.bat` ou o `.sh` e copie a pasta `backups/` para fora do servidor.
- **Virada de ano:** o sistema já arquiva o ano anterior sozinho em 1º de janeiro. Confira em `/auditoria/backup` e, se quiser liberar espaço, use "Backup e apagar".
- **Teste de restauração:** importe de vez em quando um backup em um ambiente de teste para ter certeza de que ele funciona.
- **Testes:** `./mvnw test`.

## Pontos de atenção

Itens encontrados na leitura do código que vale decidir ou corrigir antes de colocar em produção.

| Ponto | Detalhe e sugestão |
| --- | --- |
| `docker compose down -v` apaga o banco | O `-v` remove o volume `mysql_data`, e com ele todos os dados. O README sugere esse comando como primeiro passo; use-o só em ambiente de teste, ou faça backup antes. |
| Senha do administrador inicial | `admin123` é pública no código. Troque no primeiro login. |
| Senha do banco | `application.yml` traz `root`/`root` para uso local. No Docker o compose sobrescreve com o `.env`, mas o script de backup também traz `DB_PASS=root` e precisa ser ajustado. |
| README x `docker-compose.yml` | O README manda definir `DB_ROOT_PASSWORD`, mas o compose usa `DB_PASSWORD` e `DB_PORT`. Corrigido no novo README, que passa a usar DB\_PASSWORD. |
| Perfil na exclusão de pessoas | A rota `DELETE /pessoas/**` permite `SISTEMA`, e `PessoaService.deletar` agora aceita Geral e Sistema, igual à rota. Cuidado: o perfil é gravado com prefixo (ROLE\_GERAL, ROLE\_SISTEMA). Se podeExcluir comparar com "GERAL" e "SISTEMA" sem o prefixo, ninguém consegue excluir; compare com os valores completos. |
| `Esquema do banco (Flyway)` | Resolvido: o esquema agora é versionado pelo Flyway e o Hibernate só valida. Falta testar o V1 em um banco novo, porque em banco existente ele é apenas marcado como aplicado. |
| Arquivos que não precisam estar no repositório | `.DS_Store` e a pasta `.idea`, se existir, devem ir para o `.gitignore`. |
| Testes extras | As 20 classes de teste entregues à parte ainda não foram executadas. |
