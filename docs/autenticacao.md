# Autenticação

A API usa dois tokens com papéis diferentes:

| Token | Formato | Duração padrão | Armazenamento |
|---|---|---|---|
| **Access token** | JWT assinado | 1h | Cliente (memória), enviado via `Authorization: Bearer` |
| **Refresh token** | String opaca aleatória | 7 dias | Cookie `HttpOnly` + hash SHA-256 no banco |

- O **access token** é *stateless*: o `JwtAuthenticationFilter` valida assinatura e expiração
  sem consultar o banco.
- O **refresh token** é *stateful*: fica no banco (somente o hash) para permitir rotação e
  revogação.
- O refresh token trafega **apenas** em cookie `HttpOnly` — nunca no corpo, query string ou
  hash da URL.

O contrato das rotas está em [rotas.md](rotas.md).

## Cookie de refresh

```http
Set-Cookie: refresh_token=<opaco>; HttpOnly; Secure; Path=/api/v1/auth; Max-Age=604800; SameSite=Lax
```

| Atributo | Valor |
|---|---|
| `HttpOnly` | sempre |
| `Secure` | `true` em prod, `false` em dev |
| `Path` | `/api/v1/auth` |
| `Max-Age` | `jwt.refresh-expiration-ms / 1000` |
| `SameSite` | `Lax` em dev; `None` em prod por padrão |

Regras:

- Em produção o padrão é `SameSite=None` + `Secure=true`, para front e API em sites
  diferentes. O backend recusa iniciar com `None` sem `Secure`.
- Em desenvolvimento o padrão é `SameSite=Lax` + `Secure=false`.
- O front precisa chamar a API com `credentials: "include"`.
- O access token continua acessível ao JavaScript; o refresh não.

## Login com usuário e senha

```http
POST /api/v1/auth/login
Content-Type: application/json

{ "username": "reader", "password": "uma-senha-longa" }
```

A resposta contém somente:

```json
{
  "accessToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600
}
```

O refresh token é enviado apenas no `Set-Cookie`. No banco fica somente o hash SHA-256.
Todas as respostas de autenticação usam `Cache-Control: no-store`.

## Renovação com rotação

```http
POST /api/v1/auth/refresh
Cookie: refresh_token=<opaco>
```

Sem corpo. O servidor:

1. Lê o cookie, calcula o hash e procura o token no banco.
2. Sem cookie, token inexistente, expirado ou revogado → `401`.
3. Revoga o token apresentado e emite um novo par (access + refresh) com novo `Set-Cookie`.
4. **Janela de graça** (`AUTH_REFRESH_GRACE_MS`, padrão 20s): reuso recente de um token
   rotacionado (abas concorrentes) responde `401` **sem** revogar as outras sessões.
5. Reuso **fora** da janela é tratado como roubo: revoga todos os refresh tokens ativos do
   usuário.

A janela deve ficar entre 10 e 30 segundos. O valor padrão é `20000` ms.

## Logout

```http
POST /api/v1/auth/logout
Cookie: refresh_token=<opaco>
```

Sem corpo. Revoga o token apresentado, limpa o cookie (`Max-Age=0`) e responde `204`.
É idempotente: sem cookie, token inexistente ou já revogado continua respondendo `204`.

O access token continua válido até expirar, pois é stateless.

## Login com Google (OAuth2)

1. O front redireciona para `GET /oauth2/authorization/google` (rotas sob `/oauth2/**` são públicas).
2. O Google autentica e retorna para `/login/oauth2/code/google`.
3. `OAuthUserService` localiza ou cria o usuário e o vínculo em `tb_oauth_identity`.
4. `OAuthSuccessHandler` emite o access token, grava o refresh token em cookie `HttpOnly`
   (`Set-Cookie`) e redireciona para:

```
<FRONT_URL>/oauth/callback#token=<accessToken>
```

O refresh token **não** vai na URL.

Em caso de falha, o redirect leva:

- `?error=username_already_exists`
- `?error=invalid_email`
- `?error=oauth_failed`

## Segurança

- Senhas com BCrypt (custo 12).
- Refresh tokens nunca são armazenados em texto puro.
- Rotação de refresh token, janela de graça e detecção de reuso.
- Respostas de login/refresh/logout com `Cache-Control: no-store`.
- CORS restrito a `FRONT_URL`.
- CSRF habilitado via cookie (`XSRF-TOKEN`, `HttpOnly=true` por padrão). Apenas requisições
  com `Authorization: Bearer` são isentas; login, cadastro, refresh e logout precisam enviar
  `X-XSRF-TOKEN`.
- `GET /api/v1/auth/csrf` é pública e devolve `{ headerName, token }` (com `Cache-Control:
  no-store`), materializando o cookie `XSRF-TOKEN`. É assim que o SPA obtém o token mesmo
  quando front e API estão em sites diferentes e o JavaScript não consegue ler o cookie.
- O cookie CSRF usa propriedades próprias: `app.auth.csrf-cookie.secure`,
  `app.auth.csrf-cookie.same-site` e `app.auth.csrf-cookie.http-only`; em produção
  (`SameSite=None; Secure`) o header enviado pelo SPA é o caminho suportado.
- Segredos somente via variáveis de ambiente.
