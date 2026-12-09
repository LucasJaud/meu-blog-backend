# Blog API

API REST para um blog, construída com **Spring Boot**, **PostgreSQL**, **Flyway** e **Spring Security**.

O projeto fornece autenticação com e-mail/senha e login via **Google OAuth2**, emitindo um
**access token JWT** de curta duração e um **refresh token** persistido de longa duração.

## Stack

- Java 21 / Spring Boot 4.1.3
- Spring Web MVC, Spring Data JPA, Spring Security
- OAuth2 Client (Google)
- Flyway (migrações do banco)
- PostgreSQL 18
- JJWT (JWT)
- Testcontainers + JUnit 5 + Mockito (testes)
- Docker / Render (deploy)

## Como rodar localmente

### Pré-requisitos

- Java 21+
- Docker (para o Postgres e para os testes de integração)

### 1. Banco de dados

```bash
docker compose up -d
```

Sobe o PostgreSQL em `localhost:5432` com banco/usuário/senha `blog`/`postgres`/`postgres`.

### 2. Variáveis de ambiente

Crie um arquivo `.env` na raiz (ele é ignorado pelo Git) com:

```properties
JWT_SECRET=<chave-base64-com-pelo-menos-32-bytes>
JWT_EXPIRATION_MS=3600000
JWT_REFRESH_EXPIRATION_MS=604800000
FRONT_URL=http://localhost:5173
GOOGLE_ID=<client-id-do-google>
GOOGLE_SECRET=<client-secret-do-google>
```

Gere uma chave JWT com:

```bash
openssl rand -base64 32
```

> Nunca commite o `.env` nem segredos reais.

### 3. Subir a aplicação

```bash
./mvnw spring-boot:run
```

A API fica em `http://localhost:8080`.

### Testes

```bash
./mvnw test
```

Os testes de repositório usam Testcontainers, então o Docker precisa estar rodando.

### Docker

```bash
docker build -t blog-api .
docker run --env-file .env -p 8080:8080 blog-api
```

## Variáveis de ambiente

| Variável | Obrigatória | Default | Descrição |
|---|---|---|---|
| `JWT_SECRET` | sim | — | Chave Base64 com pelo menos 32 bytes |
| `JWT_EXPIRATION_MS` | não | `3600000` | Duração do access token (1h) |
| `JWT_REFRESH_EXPIRATION_MS` | não | `604800000` | Duração do refresh token (7 dias) |
| `FRONT_URL` | sim | `http://localhost:4200` | Origem do front (CORS e redirect OAuth) |
| `GOOGLE_ID` / `GOOGLE_SECRET` | para OAuth | — | Credenciais do OAuth2 Google |
| `DATABASE_URL` / `DATABASE_USERNAME` / `DATABASE_PASSWORD` / `DATABASE_NAME` | em prod | — | Conexão com o banco |
| `SPRING_FLYWAY_URL` | em prod | `DATABASE_URL` | URL usada pelo Flyway |
| `PORT` | não | `8080` | Porta HTTP |
| `SPRING_PROFILES_ACTIVE` | em prod | `dev` | Perfil do Spring |

## Endpoints

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `POST` | `/api/v1/auth/register` | pública | Cadastra um usuário (`VISITOR`) |
| `POST` | `/api/v1/auth/login` | pública | Login com usuário/senha |
| `POST` | `/api/v1/auth/refresh` | pública | Renova access + refresh token |
| `POST` | `/api/v1/auth/logout` | pública | Revoga o refresh token apresentado |
| `GET` | `/api/v1/auth/user` | Bearer | Retorna o usuário autenticado |
| `GET` | `/oauth2/authorization/google` | pública | Inicia o login com Google |
| `GET` | `/actuator/health` | pública | Health check |

## Autenticação

O projeto usa dois tokens com papéis diferentes:

| Token | Formato | Duração | Armazenamento |
|---|---|---|---|
| **Access token** | JWT assinado | 1h | Cliente, enviado via `Authorization: Bearer` |
| **Refresh token** | String opaca aleatória | 7 dias | Banco (somente hash SHA-256) |

O access token é **stateless**: o `JwtAuthenticationFilter` valida a assinatura e a expiração,
sem consultar o banco. O refresh token é **stateful**, para permitir rotação e revogação.

### Login com usuário e senha

```http
POST /api/v1/auth/login
Content-Type: application/json

{ "username": "reader", "password": "uma-senha-longa" }
```

```json
{
  "accessToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600,
  "refreshToken": "abc123...",
  "refreshExpiresInSeconds": 604800
}
```

O refresh token cru é devolvido ao cliente uma única vez. No banco fica apenas o hash.

### Renovação

```http
POST /api/v1/auth/refresh
Content-Type: application/json

{ "refreshToken": "abc123..." }
```

O servidor:

1. Calcula o hash do token recebido e procura no banco.
2. Rejeita com `401` se o token não existir, estiver expirado ou já revogado.
3. Em caso de **reuso de token revogado**, revoga todos os refresh tokens ativos do usuário.
4. Revoga o token atual e emite um novo par (access + refresh) — **rotação**.

### Logout

```http
POST /api/v1/auth/logout
Content-Type: application/json

{ "refreshToken": "abc123..." }
```

Revoga o refresh token e responde `204`. É idempotente: tokens inexistentes ou já revogados
não geram erro. O access token continua válido até expirar, pois é stateless.

### Login com Google (OAuth2)

1. O front redireciona para `GET /oauth2/authorization/google`.
2. O Google autentica e retorna para `/login/oauth2/code/google`.
3. `OAuthUserService` localiza ou cria o usuário e o vínculo em `tb_oauth_identity`.
4. `OAuthSucessHandler` emite access + refresh token e redireciona para:

```
<FRONT_URL>/oauth/callback#token=<accessToken>&refreshToken=<refreshToken>
```

Em caso de falha, o redirect leva `?error=username_already_exists`, `?error=invalid_email`
ou `?error=oauth_failed`.

### Uso do access token

```http
GET /api/v1/auth/user
Authorization: Bearer eyJ...
```

## Banco de dados

As migrações são aplicadas automaticamente pelo Flyway:

- `V1__Create_User.sql` — tabela `tb_users`
- `V2__Create_Oauth_identity.sql` — vínculo entre usuário e provedor OAuth
- `V3__Create_Refresh_Token.sql` — refresh tokens (hash, expiração e revogação)

## Deploy

O `render.yaml` descreve o deploy no Render via Docker, com health check em
`/actuator/health` e perfil `prod`. Configure as variáveis de ambiente no painel do Render.

## Segurança

- Senhas com BCrypt (custo 12).
- Refresh tokens nunca são armazenados em texto puro.
- Rotação de refresh token e detecção de reuso.
- CORS restrito a `FRONT_URL`.
- CSRF habilitado via cookie para o fluxo do front, isento para endpoints JWT/OAuth.
- Segredos somente via variáveis de ambiente.
