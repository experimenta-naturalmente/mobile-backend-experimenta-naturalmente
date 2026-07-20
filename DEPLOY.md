# Deploy - Turismo Rural (VPS + GitHub Actions)

Infra para subir MinIO + API (Spring Boot) + Web no mesmo VPS que já hospeda outro produto, usando a reverse proxy existente.

## Arquivos de CI/CD deste repositório

| Arquivo | O que faz |
| --- | --- |
| `Dockerfile` | Build multi-stage Maven (Java 17) -> imagem com JRE rodando o `.jar` na porta 8080 |
| `.github/workflows/ci.yml` | `./mvnw -B verify` em push/PR (build + testes) |
| `.github/workflows/deploy.yml` | Builda/publica a imagem no GHCR e faz deploy SSH no VPS (`docker compose pull && up -d`) |
| `docker-compose.yml` | Stack de produção: MinIO + API + Web (escutando em `127.0.0.1`) |
| `deploy.env.example` | Modelo do `.env` que fica no VPS |

## 1. DNS (registro.br)

Domínio `experimentasaochico.com.br`. Registros **A** apontando para o IP do VPS:

| Subdomínio | Uso |
| --- | --- |
| `@` / `www` | Web (app Flutter) |
| `api` | API REST (`api.experimentasaochico.com.br`) |
| `minio` | Imagens (S3/MinIO público) |
| `console.minio` (opcional) | Painel do MinIO |

## 2. Reverse proxy (host)

Os containers só escutam em `127.0.0.1`. Crie os proxy hosts com TLS (Let's Encrypt) apontando para as portas locais:

| Host | Encaminhar para |
| --- | --- |
| `experimentasaochico.com.br` | `127.0.0.1:8082` |
| `api.experimentasaochico.com.br` | `127.0.0.1:8080` |
| `minio.experimentasaochico.com.br` | `127.0.0.1:9000` |
| `console.minio.experimentasaochico.com.br` (opcional) | `127.0.0.1:9001` |

No proxy do MinIO aumente o limite de upload (ex.: `client_max_body_size 20m;`).

## 3. Secrets do GitHub Actions (repo do backend)

| Secret | Descrição |
| --- | --- |
| `VPS_HOST` | IP/host do VPS |
| `VPS_USER` | usuário SSH |
| `VPS_SSH_KEY` | chave privada SSH |
| `VPS_APP_DIR` | diretório no VPS (ex.: `/opt/experimenta`) |

`GITHUB_TOKEN` (automático) publica a imagem no GHCR.

## 4. No VPS

```bash
mkdir -p /opt/experimenta && cd /opt/experimenta
# copie o deploy.env.example para cá como .env e preencha
cp deploy.env.example .env && nano .env
```

Deixe os pacotes `experimenta-saochico-api` e `experimenta-saochico-web` **públicos** no GHCR, ou faça `docker login ghcr.io` no VPS com um PAT `read:packages`.

O `docker-compose.yml` é enviado automaticamente pelo `deploy.yml` para `VPS_APP_DIR`.

## 5. Fluxo

1. Push na `main` do repo mobile -> imagem `experimenta-saochico-web:latest` no GHCR.
2. Push na `main` deste repo -> imagem `experimenta-saochico-api:latest` no GHCR + deploy SSH.
3. A reverse proxy serve os subdomínios com TLS.
