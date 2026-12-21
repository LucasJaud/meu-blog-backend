# Rotas da API

Base local: `http://localhost:8080`. As rotas de negócio ficam sob `/api/v1`.

> Requisições `POST` de autenticação sem `Authorization: Bearer` exigem o token CSRF no
> header `X-XSRF-TOKEN` (o cookie `XSRF-TOKEN` é emitido pelo servidor).

## Resumo

### Autenticação

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/auth/csrf` | pública | Emite o cookie `XSRF-TOKEN` e devolve o token para o SPA |
| `POST` | `/api/v1/auth/register` | pública | Cadastra um usuário (`VISITOR`) |
| `POST` | `/api/v1/auth/login` | pública | Login com usuário/senha e `Set-Cookie` do refresh |
| `POST` | `/api/v1/auth/refresh` | cookie | Renova o access token e rotaciona o cookie |
| `POST` | `/api/v1/auth/logout` | cookie | Revoga o refresh e limpa o cookie |

### Posts

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/posts` | pública | Lista posts; aceita filtros e paginação |
| `GET` | `/api/v1/posts/{slug}` | pública | Busca um post pelo slug |
| `POST` | `/api/v1/posts` | `OWNER` ou `ADMIN` | Cria um post |

### Categorias

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
| `GET` | `/api/v1/category` | pública | Lista categorias |
| `POST` | `/api/v1/category` | `OWNER` ou `ADMIN` | Cria uma categoria |
| `DELETE` | `/api/v1/category/{id}` | `OWNER` ou `ADMIN` | Exclui uma categoria |

### OAuth e infraestrutura

| Método | Rota | Autenticação | Descrição |
|---|---|---|---|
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

## Posts

### Listar posts

```http
GET /api/v1/posts?category=Tecnologia&tag=java&postType=DRAFT&page=0&size=10
```

Os filtros `category`, `tag` e `postType` são opcionais. A listagem é pública e paginada.

`postType` aceita:

| Valor | Resultado | Quem pode usar |
|---|---|---|
| `NORMAL` (padrão quando ausente ou inválido) | Apenas posts publicados | Todos |
| `DRAFT` | Apenas rascunhos (`draft=true`) | `OWNER` ou `ADMIN` |
| `ALL` | Publicados e rascunhos | `OWNER` ou `ADMIN` |

Regras de visibilidade:

- Requisições anônimas ou de usuários `VISITOR` recebem sempre apenas posts publicados;
  o parâmetro `postType` é ignorado (inclusive `DRAFT` e `ALL`).
- Para usar `DRAFT` ou `ALL`, envie o access token de `OWNER` ou `ADMIN` no header
  `Authorization: Bearer <access-token>`.
- Valores desconhecidos em `postType` são tratados como `NORMAL`.
- Cada item retornado inclui o campo `draft` (`true` para rascunho, `false` para publicado).

### Buscar post pelo slug

```http
GET /api/v1/posts/meu-primeiro-post
```

Resposta `200 OK`:

```json
{
  "id": 1,
  "slug": "meu-primeiro-post",
  "title": "Meu primeiro post",
  "content": "Conteúdo do post",
  "category": {
    "id": 1,
    "name": "Tecnologia"
  },
  "createdAt": "2026-12-17T12:00:00Z",
  "updatedAt": "2026-12-17T12:00:00Z",
  "draft": false
}
```

- Posts publicados são acessíveis publicamente.
- Posts com `draft=true` exigem access token de `OWNER` ou `ADMIN`
  (`Authorization: Bearer <access-token>`); sem essa permissão a resposta é `403 Forbidden`.
- Retorna `404` se não houver post com esse slug.

### Criar post

Requer access token de usuário com autoridade `OWNER` ou `ADMIN`.

```http
POST /api/v1/posts
Authorization: Bearer <access-token>
Content-Type: application/json

{
  "title": "Meu primeiro post",
  "content": "Conteúdo do post",
  "category": "Tecnologia",
  "draft": false
}
```

O campo `draft` é opcional; quando ausente ou `null`, o post é criado como publicado.
Resposta `201 Created`, com os dados do post incluindo o `slug` gerado a partir do
título e o campo `draft`. Use esse valor na rota de busca por slug.

## Categorias

### Listar categorias

```http
GET /api/v1/category
```

Rota pública; retorna a lista de categorias.

### Criar categoria

Requer access token de usuário com autoridade `OWNER` ou `ADMIN`.

```http
POST /api/v1/category
Authorization: Bearer <access-token>
Content-Type: application/json

{
  "category": "Tecnologia"
}
```

Resposta `201 Created`, sem corpo.

### Excluir categoria

Requer access token de usuário com autoridade `OWNER` ou `ADMIN`.

```http
DELETE /api/v1/category/1
Authorization: Bearer <access-token>
```

Resposta `204 No Content`.

## Rate limit

As requisições são limitadas por IP do cliente, em dois grupos:

- **Autenticação**: rotas sob `/api/v1/auth/**`.
- **Aplicação**: demais rotas.

Os limites são configuráveis por ambiente:

| Ambiente | Propriedade | Padrão |
|---|---|---|
| `dev` | `app.ratelimit.auth.capacity` / `app.ratelimit.auth.duration-refill` | `5` req a cada `1` min |
| `dev` | `app.ratelimit.application.capacity` / `app.ratelimit.application.duration-refill` | `10` req a cada `1` min |
| `prod` | `RATE_LIMIT_AUTH_CAPACITY` / `RATE_LIMIT_AUTH_REFILL_MINUTES` | `10` req a cada `1` min |
| `prod` | `RATE_LIMIT_APP_CAPACITY` / `RATE_LIMIT_APP_REFILL_MINUTES` | `30` req a cada `1` min |

O limite é reposto intervaladamente (a cota inteira volta após o período configurado).
Requisições `OPTIONS` (preflight CORS) e `GET /actuator/health` não são contabilizadas.

Ao exceder o limite, a API responde `429 Too Many Requests` com o header `Retry-After`
(em segundos, exposto via CORS para o frontend):

```http
HTTP/1.1 429 Too Many Requests
Content-Type: application/json;charset=UTF-8
Retry-After: 42

{"message":"Limite de requisições excedido!"}
```

## Health check

```http
GET /actuator/health
```

Usado pelo deploy para verificar se a aplicação está no ar.
