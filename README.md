# Spring application repository

Aplicação Spring Boot mínima usada para validar o pipeline. Este repositório
é autocontido: pipeline e charts são repositórios separados, consumidos por
variáveis — nada aqui referencia caminho de pasta irmã.

```text
. (raiz deste repo)
├── Dockerfile              # build multi-stage (Maven -> JRE Alpine), UID 65532
├── maven-settings.xml      # mirror do Maven Central (Google) p/ evitar HTTP 429
├── pom.xml                 # Spring Boot 4.2.0, Java 21
├── src/main/java/...        # GET /ping -> pong; GET /whoami -> pong from <pod>
├── src/test/java/...        # integração de /ping e /whoami
├── deploy/                  # values do app para o chart spring-app
│   ├── values.yaml          # standalone (Service próprio)
│   ├── values-blue.yaml     # trilha blue (Service desligado)
│   └── values-green.yaml    # trilha green (Service desligado)
└── .github/workflows/       # build.yml, deploy.yml, hpa.yml, load-test.yml, promote.yml (ver abaixo)
```

## Rodar localmente

Localmente você usa os scripts do repo pipeline clonado ao lado (ou em
qualquer caminho — ajuste as variáveis abaixo):

```sh
# uma vez: clones separados (irmãos deste repo, por exemplo)
git clone https://github.com/AugustoSavi/spring-pipeline-lab.git ../spring-pipeline-lab
git clone https://github.com/AugustoSavi/spring-charts-lab.git   ../spring-charts-lab

PIPELINE_SCRIPTS="$PWD/../spring-pipeline-lab/scripts"

# testes (usa a imagem Maven, não precisa de JDK no host)
APP_DIR="$PWD" "$PIPELINE_SCRIPTS/01-test.sh"

# imagem ARM64
APP_DIR="$PWD" IMAGE_REPO=localhost:5000/spring-app \
  "$PIPELINE_SCRIPTS/02-build.sh"

# container local (amd64/arm64 conforme o host)
docker run --rm -p 8080:8080 localhost:5000/spring-app:<tag>
curl http://127.0.0.1:8080/ping
```

## Pipeline completo

```sh
APP_DIR="$PWD" \
HELM_CHART="$PWD/../spring-charts-lab/spring-app" \
ROUTER_CHART="$PWD/../spring-charts-lab/spring-router" \
IMAGE_REPO=localhost:5000/spring-app \
"$PIPELINE_SCRIPTS/pipeline.sh" --track blue --values deploy/values-blue.yaml
```

O script de deploy abre um túnel SSH até o k3s do Galaxy A50, copia o
kubeconfig e executa `helm upgrade --install`. Detalhes das variáveis e
flags: README do repositório pipeline (`PIPELINE_REPO` na tabela abaixo).

## Workflow do GitHub Actions

São cinco workflows-caller em `.github/workflows/` que chamam os **reusable
workflows** (`workflow_call`) mantidos no repositório `spring-pipeline-lab`
(`.github/workflows/build.yml`, `deploy.yml`, `hpa.yml`, `load-test.yml`, `promote.yml` —
templates desses callers em `spring-pipeline-lab/examples/workflows/`). Este repo só
define os gatilhos e passa inputs/secrets; nenhuma lógica de pipeline mora
aqui. Os callers fazem checkout do pipeline/charts via inputs. O repositório
do pipeline é **sempre** `AugustoSavi/spring-pipeline-lab` (hardcode nos
callers); a `pipeline_ref` segue a branch do caller (push/dispatch:
`github.ref_name`; PR: branch base), então crie a branch correspondente no
repo do pipeline ou defina a variable `PIPELINE_REF` para forçar outra ref.
As demais variables abaixo também têm defaults embutidos — nenhuma precisa
ser criada no GitHub. Se você criar uma variable de mesmo nome em
*Settings → Secrets and variables → Actions → Variables*, ela **sobrescreve**
o default (override), útil para trocar ref/namespace sem editar o YAML:

| Variable (default no workflow) | Exemplo | Uso |
| --- | --- | --- |
| `PIPELINE_REF` | branch do caller (push/dispatch: `ref_name`; PR: base) | ref dos scripts do pipeline; crie a branch homônima no pipeline ou sobrescreva com esta variable. `PIPELINE_REPO` é hardcode (`AugustoSavi/spring-pipeline-lab`). |
| `PIPELINE_SUBPATH` | vazio (repo pipeline na raiz) | subpasta do pipeline, só p/ monorepo legado. |
| `CHART_REPO` | `AugustoSavi/spring-charts-lab` | repositório com os charts. |
| `CHART_REF` | `main` (fixe uma tag após o 1º release) | ref dos charts. |
| `CHART_APP_PATH` | `spring-app` | caminho do chart genérico neste repo de charts. |
| `CHART_ROUTER_PATH` | `spring-router` | caminho do router neste repo de charts. |
| `IMAGE_REPO` | `localhost:5000/spring-app` | imagem no Zot. |
| `APP_NAMESPACE` | `apps` | namespace do deploy. |

Secrets:

| Secret | Uso |
| --- | --- |
| `REPO_TOKEN` | PAT de leitura para clonar os repos privados de pipeline/chart (opcional se públicos). |
| `TS_OAUTH_CLIENT_ID` / `TS_OAUTH_SECRET` | runner efêmero na Tailnet. |
| `PHONE_HOST` | host/IP Tailscale do Galaxy. |
| `PHONE_SSH_PORT` | `8022`. |
| `PHONE_SSH_USER` | `u0_a260`. |
| `PHONE_SSH_PRIVATE_KEY` | chave dedicada do CI. |
| `PHONE_SSH_KNOWN_HOSTS` | linha conferida do `known_hosts`. |

Comportamento (cada job/etapa só roda se o anterior tiver sucesso):

- **`build.yml`** — release da imagem. Jobs encadeados
  `test → build → scan → publish` (cada `needs` o anterior; a imagem é
  passada entre jobs como artefato):
  - `pull_request`: testa, constrói ARM64 e escaneia; **não publica**.
  - `push` em **qualquer branch** (paths do `build.yml`): testa, constrói e
    escaneia; **só o push em `main`** publica no Zot (tag = SHA do commit).
  - `workflow_dispatch` (qualquer branch) com `publish=true`: mesmo fluxo de
    release, manual.
- **`deploy.yml`** — *manual, só `workflow_dispatch`*. Rode **depois** que o
  build termina com sucesso. Implanta a imagem **já publicada** na trilha
  escolhida (`track`, default `green`); `image_tag` vazio usa o SHA do commit
  selecionado no dispatch (o mesmo tag do build). Não mexe no router.
- **`promote.yml`** — *manual, só `workflow_dispatch`*. Rode **depois** do
  deploy. Aponta o `spring-router` para a trilha escolhida sem reimplantar a
  app (`pipeline.sh --promote-only`).
- **`hpa.yml`** — *manual, só `workflow_dispatch`*. Altera o **número mínimo
  de pods** (`minReplicas`) da trilha já implantada, sem reimplantar a app
  (`pipeline.sh --hpa-only`, `helm upgrade --reuse-values` — imagem e values
  atuais preservados). Inputs: `track`, `min_replicas` (default 1),
  `max_replicas` e `target_cpu` (0 = manter o atual; se o max atual for menor
  que o novo mínimo, o max é ajustado para o mínimo). Cuidado no A50: o
  mínimo vale **por trilha** — mais de 1 só faz sentido na trilha ativa.

- **`load-test.yml`** — *manual, só `workflow_dispatch`*. Roda k6 contra a
  app implantada (tailnet) coletando snapshots do cluster e publica o
  **relatório de escala** (`scale-report.md`: p95/p99, réplicas observadas,
  tempo até o scale-out, pico de CPU) como artefato da run. Não implanta
  nem altera o HPA — para provocar escala com `minReplicas=1`, rode com
  taxa/duração suficientes (ex.: 30 req/s por 60s na trilha ativa).

Deploy, promote, HPA e load-test compartilham o mesmo `concurrency.group`, então nunca
rodam ao mesmo tempo na mesma ref — um espera o outro. O build usa cache do
Maven (`actions/cache`) e mirror do Maven Central (`maven-settings.xml` +
retry com backoff no `01-test.sh`) para não falhar com HTTP 429.
