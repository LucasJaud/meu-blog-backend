# Blog API

API REST para um blog, construída com **Spring Boot**, **PostgreSQL** e **Flyway**.
Oferece autenticação por usuário/senha e **Google OAuth2**, com access token JWT de curta
duração e refresh token persistido e entregue em cookie `HttpOnly`.

## Stack

Java 21 · Spring Boot 4.1 · Spring Security · Spring Data JPA · OAuth2 Client (Google) ·
Flyway · PostgreSQL · JJWT · Testcontainers · Docker

## Começando

Pré-requisitos: **Java 21+** e **Docker**.

```bash
# 1. Banco de dados
docker compose up -d

# 2. Variáveis de ambiente: crie um .env na raiz
#    (modelo e variáveis em docs/configuracao.md)

# 3. Aplicação
./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`.

### Testes

```bash
./mvnw test
```

Os testes de integração usam Testcontainers, então o Docker precisa estar rodando.

### Docker

```bash
docker build -t blog-api .
docker run --env-file .env -p 8080:8080 blog-api
```

## Documentação

| Documento | Conteúdo |
|---|---|
| [Rotas](docs/rotas.md) | Endpoints, autenticação exigida e exemplos |
| [Autenticação](docs/autenticacao.md) | JWT, refresh token em cookie, rotação, logout e OAuth |
| [Configuração](docs/configuracao.md) | Variáveis de ambiente, perfis, banco e deploy |

## Licença

[MIT](LICENSE)
