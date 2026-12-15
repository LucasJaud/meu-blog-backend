# Rotas da API

Base local: `http://localhost:8080`. As rotas de negócio ficam sob `/api/v1`.

> Requisições `POST` de autenticação sem `Authorization: Bearer` exigem o token CSRF no
> header `X-XSRF-TOKEN` (o cookie `XSRF-TOKEN` é emitido pelo servidor).

## Resumo

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/auth/csrf` | pública | Emite o cookie `XSRF-TOKEN` e devolve o token para o SPA |
| `POST` | `/api/v1/auth/register` | pública | Cadastra um usuário (`VISITOR`) |
| `POST` | `/api/v1/auth/login` | pública | Login com usuário/senha e `Set-Cookie` do refresh |
| `POST` | `/api/v1/auth/refresh` | cookie | Renova o access token e rotaciona o cookie |
| `POST` | `/api/v1/auth/logout` | cookie | Revoga o refresh e limpa o cookie |
| `GET` | `/oauth2/authorization/google` | pública | Inicia o login com Google |
| `GET` | `/login/oauth2/code/google` | pública | Callback do Google (uso interno) |
| `GET` | `/actuator/health` | pública | Health check |

> O detalhamento dos fluxos de autenticação (tokens, rotação, cookie e OAuth) está em
> [autenticacao.md](autenticacao.md).

## Token CSRF

```http
GET /api/v1/auth/csrf
```

Resposta `200` (com `Cache-Control: no-store`):

```json
{
  "headerName": "X-XSRF-TOKEN",
  "token": "6f1c2f1e-6e2b-4d7a-9d3a-1c2b3a4d5e6f"
}
```

- Emite/atualiza o cookie `XSRF-TOKEN` (`HttpOnly=true` por padrão) e devolve em JSON o
  mesmo valor, para o SPA enviar no header `X-XSRF-TOKEN`.
- O SPA deve chamar esta rota antes da primeira requisição mutável (ou após um `403` de
  CSRF) e reutilizar o token enquanto a sessão durar.

Exemplo:

```http
POST /api/v1/auth/login
Content-Type: application/json
X-XSRF-TOKEN: 6f1c2f1e-6e2b-4d7a-9d3a-1c2b3a4d5e6f

{ "username": "reader", "password": "uma-senha-longa" }
```

## Cadastro

```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "name": "Reader",
  "username": "reader",
  "password": "uma-senha-longa"
}
```

Resposta `201 Created`:

```json
{
  "id": 1,
  "username": "reader",
  "name": "Reader",
  "role": "VISITOR"
}
```

Erros: `400` para dados inválidos e `409` se o `username` já existir.

## Login

```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "username": "reader",
  "password": "uma-senha-longa"
}
```

Resposta `200 OK` (o refresh token **não** aparece no corpo):

```json
{
  "accessToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600
}
```

A resposta também traz:

```http
Set-Cookie: refresh_token=<opaco>; HttpOnly; Secure; Path=/api/v1/auth; Max-Age=604800; SameSite=...
Cache-Control: no-store
```

Erros: `400` para corpo inválido e `401` para credenciais incorretas.

## Renovação

```http
POST /api/v1/auth/refresh
Cookie: refresh_token=<opaco>
```

Sem corpo. Resposta `200 OK` com o mesmo formato do login e um novo `Set-Cookie`.

Erros: `401` quando o cookie está ausente, o token é inválido, expirou ou foi revogado.

## Logout

```http
POST /api/v1/auth/logout
Cookie: refresh_token=<opaco>
```

Sem corpo. Resposta `204 No Content`, revogando o token apresentado e limpando o cookie
(`Max-Age=0`). É idempotente: sem cookie ou com token já revogado continua `204`.

## Health check

```http
GET /actuator/health
```

Usado pelo deploy para verificar se a aplicação está no ar.
