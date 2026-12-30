# Implantação no Kubernetes

Os manifestos assumem um MySQL gerenciado ou externo ao cluster, um Ingress NGINX com TLS e uma réplica da aplicação. Edite `configmap.yaml` (`DB_HOST`), `ingress.yaml` (host e Secret TLS) e o tamanho/classe de armazenamento em `backup-pvc.yaml` antes de implantar.

## Credenciais e publicação

Crie no GitHub os secrets `KUBE_CONFIG`, `DB_USER`, `DB_PASSWORD` e `INITIAL_ADMIN_PASSWORD`. Defina a variável de repositório `DEPLOY_TO_K8S=true` para habilitar o deploy automático de commits na branch `main`. O workflow compila e testa com Java 22, publica a imagem no GHCR com a tag do commit e aplica os manifestos. O usuário MySQL precisa de permissões de leitura para o backup (`SELECT`, `SHOW VIEW`, `TRIGGER`, `EVENT` e `LOCK TABLES`, conforme a configuração do servidor).

O workflow cria o Secret `pessoas-secrets` no namespace `pessoas`; não coloque credenciais no ConfigMap nem nos arquivos versionados. Configure a imagem do GHCR como pública ou crie no cluster um `imagePullSecret` para permitir que os nós baixem imagens privadas.

Para criar os recursos manualmente, primeiro crie o namespace e o Secret `pessoas-secrets` com as chaves `DB_USER`, `DB_PASSWORD` e `INITIAL_ADMIN_PASSWORD`, depois execute `kubectl apply -k pessoas/k8s`. A senha inicial de administrador é obrigatória no ambiente Kubernetes e não é impressa nos logs.

## Saúde, backup e limitações

As probes consultam `/actuator/health/liveness` e `/actuator/health/readiness`. O Ingress deve terminar TLS, encaminhar os cabeçalhos do proxy e aceitar corpos de pelo menos 50 MiB. A sessão fica em memória, então mantenha uma réplica; escalar requer afinidade de sessão ou Spring Session compartilhada.

O CronJob anual executa `mysqldump` e grava os arquivos no PVC `pessoas-backups`; configure uma classe de armazenamento adequada, monitore o espaço e copie os arquivos para armazenamento externo conforme a política de retenção. O agendamento da aplicação arquiva registros dentro do banco e é uma função separada do dump do CronJob, portanto continua ativo com uma réplica. Se escalar, coordene esse agendamento com ShedLock ou um CronJob dedicado. O PVC não substitui backup externo nem restauração testada.

O V1 cria um schema vazio e o Flyway aplica V2 para completar colunas atuais ausentes. O administrador criado no primeiro boot usa a senha fornecida por `INITIAL_ADMIN_PASSWORD`; restrinja o acesso inicial e force sua troca no primeiro acesso pela política operacional.