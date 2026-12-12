# Spring application repository

Aplicação Spring Boot mínima usada para validar o pipeline. Este repositório
é autocontido: pipeline e charts são repositórios separados, consumidos por
variáveis — nada aqui referencia caminho de pasta irmã.

```text
. (raiz deste repo)
├── Dockerfile              # build multi-stage (Maven -> JRE Alpine), UID 65532
├── pom.xml                 # Spring Boot 4.2.0, Java 21
├── src/main/java/...        # GET /ping -> pong; GET /whoami -> pong from <pod>
├── src/test/java/...        # integração de /ping e /whoami
├── deploy/                  # values do app para o chart spring-app
│   ├── values.yaml          # standalone (Service próprio)
│   ├── values-blue.yaml     # trilha blue (Service desligado)
│   └── values-green.yaml    # trilha green (Service desligado)
└── .github/workflows/       # pipeline (usa os repos pipeline e charts)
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

`.github/workflows/pipeline.yml` depende de dois repositórios externos. Os
valores abaixo já são os **defaults embutidos no bloco `env:` do workflow** —
nenhuma variable precisa ser criada no GitHub. Se você criar uma variable de
mesmo nome em *Settings → Secrets and variables → Actions → Variables*, ela
**sobrescreve** o default (override), útil para trocar ref/namespace sem
editar o YAML:

| Variable (default no workflow) | Exemplo | Uso |
| --- | --- | --- |
| `PIPELINE_REPO` | `AugustoSavi/spring-pipeline-lab` | repositório com `scripts/` na raiz. |
| `PIPELINE_REF` | `main` (fixe uma tag após o 1º release) | ref do pipeline. |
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

Comportamento:

- `pull_request`: testa, constrói ARM64 e escaneia; não publica nem faz deploy.
- `push` em `main`: testa, constrói, escaneia e publica no Zot; não faz deploy.
- `workflow_dispatch` com `deploy=true`: publica e faz deploy da trilha
  escolhida; `promote=true` aponta o `spring-router` para a trilha.
