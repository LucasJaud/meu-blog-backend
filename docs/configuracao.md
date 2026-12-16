# Configuração

## Variáveis de ambiente

| Variável | Obrigatória | Default | Descrição |
|---|---|---|---|
| `JWT_SECRET` | sim | — | Chave Base64 com pelo menos 32 bytes |
| `JWT_EXPIRATION_MS` | não | `3600000` | Duração do access token (1h) |
| `JWT_REFRESH_EXPIRATION_MS` | não | `604800000` | Duração do refresh token (7 dias) |
| `AUTH_REFRESH_GRACE_MS` | não | `20000` | Janela de graça para reuso de token rotacionado |
| `AUTH_REFRESH_COOKIE_SAME_SITE` | não | `None` (prod) / `Lax` (dev) | `SameSite` do cookie de refresh |
| `AUTH_CSRF_COOKIE_SAME_SITE` | não | `None` (prod) / `Lax` (dev) | `SameSite` do cookie CSRF |
| `AUTH_CSRF_COOKIE_HTTP_ONLY` | não | `true` | `HttpOnly` do cookie `XSRF-TOKEN` |
| `FRONT_URL` | sim | `http://localhost:4200` | Origem do front (CORS e redirect OAuth) |
| `GOOGLE_ID` / `GOOGLE_SECRET` | para OAuth | — | Credenciais do OAuth2 Google |
| `DATABASE_URL` / `DATABASE_USERNAME` / `DATABASE_PASSWORD` / `DATABASE_NAME` | em prod | — | Conexão com o banco |
| `SPRING_FLYWAY_URL` | em prod | `DATABASE_URL` | URL usada pelo Flyway |
| `PORT` | não | `8080` | Porta HTTP |
| `SPRING_PROFILES_ACTIVE` | em prod | `dev` | Perfil do Spring |
| `OWNER_BOOTSTRAP_ENABLED` | não | `true` | Habilita a criação do usuário `OWNER` no startup |
| `OWNER_USERNAME` / `OWNER_NAME` / `OWNER_PASSWORD` | com bootstrap habilitado | — | Credenciais iniciais do usuário `OWNER` |

## `.env` local

Crie um `.env` na raiz (ignorado pelo Git):

```properties
JWT_SECRET=<chave-base64-com-pelo-menos-32-bytes>
JWT_EXPIRATION_MS=3600000
JWT_REFRESH_EXPIRATION_MS=604800000
FRONT_URL=http://localhost:4200
GOOGLE_ID=<client-id-do-google>
GOOGLE_SECRET=<client-secret-do-google>
OWNER_USERNAME=<email-ou-username-do-owner>
OWNER_NAME=<nome-do-owner>
OWNER_PASSWORD=<senha-forte-com-pelo-menos-12-caracteres>
```

Gere a chave JWT com:

```bash
openssl rand -base64 32
```

> Nunca commite o `.env` nem segredos reais.

No perfil `dev`, o banco local é fixo em `localhost:5432`, com banco/usuário/senha
`blog`/`postgres`/`postgres` (ver `docker-compose.yml`).

### Bootstrap do usuário `OWNER`

Ao subir com `OWNER_BOOTSTRAP_ENABLED=true` (padrão), a aplicação cria o usuário
`OWNER` a partir de `OWNER_USERNAME`, `OWNER_NAME` e `OWNER_PASSWORD` caso ainda
não exista. A senha é armazenada com hash BCrypt, e o processo é idempotente:
em boots seguintes o usuário existente não é alterado.

Em produção:

1. Cadastre `OWNER_USERNAME`, `OWNER_NAME` e `OWNER_PASSWORD` como **secret** no
   painel do Render (no `render.yaml` estão com `sync: false`). Use uma senha
   forte e diferente da usada em desenvolvimento.
2. Suba a aplicação uma vez para criar o `OWNER`.
3. Depois de confirmar o login, você pode definir
   `OWNER_BOOTSTRAP_ENABLED=false` e remover as variáveis `OWNER_*`: a aplicação
   continua subindo sem elas e o usuário permanece no banco.

Se o `OWNER_USERNAME` já existir com outro papel (ex.: `VISITOR`), o startup falha
com erro explícito em vez de silenciosamente não criar o `OWNER`. Alterar
`OWNER_PASSWORD` depois não rotaciona a senha do usuário já existente.

## Perfis

| Perfil | Uso | Cookie de refresh / CSRF |
|---|---|---|
| `dev` | desenvolvimento local | `Secure=false`, `SameSite=Lax`, `HttpOnly=true` (CSRF) |
| `prod` | deploy | `Secure=true`, `SameSite=None` por padrão, `HttpOnly=true` (CSRF) |

Os cookies de refresh e CSRF têm propriedades separadas (`app.auth.refresh-cookie.*` e
`app.auth.csrf-cookie.*`). Se front e API estiverem no **mesmo site** em produção, defina
`AUTH_REFRESH_COOKIE_SAME_SITE=Lax` e `AUTH_CSRF_COOKIE_SAME_SITE=Lax`. Ao usar `None`,
mantenha a proteção CSRF do front alinhada.

## Banco de dados

As migrações são aplicadas automaticamente pelo Flyway no startup:

| Migração | Conteúdo |
|---|---|
| `V1__Create_User.sql` | tabela `tb_users` |
| `V2__Create_Oauth_identity.sql` | vínculo entre usuário e provedor OAuth |
| `V3__Create_Refresh_Token.sql` | refresh tokens (hash, expiração e revogação) |

## Deploy

O `render.yaml` descreve o deploy no Render via Docker, com health check em
`/actuator/health` e perfil `prod`. Configure as variáveis de ambiente no painel do Render.

Build e execução local da imagem:

```bash
docker build -t blog-api .
docker run --env-file .env -p 8080:8080 blog-api
```

## Autenticação

O comportamento dos tokens, do cookie e do OAuth está em
[autenticacao.md](autenticacao.md).
