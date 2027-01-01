## Criação do openApi

Foi criado através de um único prompt(vibe coding)

Para validar o openApi gerado pela AI, foi usado o spectral, com instalação através do node
O spectral é um linter para validação de arquivos yaml ou json

https://github.com/stoplightio/spectral

```
npm install -g @stoplight/spectral-cli
```

Execução:
```
spectral lint users-api.yaml --ruleset @stoplight/spectral-oas
```
oas -> open api specification

Caso tenha criado o arquivo .spectral.json, o comando seria esse aqui:
```
spectral lint users-api.yaml
```

## Mockando API através do openApi
Foi usado a lib prism para mockar uma api através do openApi criado

```
npm install -g @stoplight/prism-cli

prism mock users-api.yaml
```

### Testando mock

Sucesso:
```bash
curl -X POST http://127.0.0.1:4010/users \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "password": "SecurePass123"
  }'
```

Response:
```json
{"id":"a3bb189e-8bf9-3888-9912-ace4e6543002","firstName":"Jane","lastName":"Doe"
,"email":"jane.doe@example.com","createdAt":"2024-06-01T12:00:00+00:00"}
```

Erro:
```bash
curl -X POST http://127.0.0.1:4010/users \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "John",
    "lastName": "Doe"
  }'
```

Response:
```json
{"code":"VALIDATION_ERROR","message":"Request validation failed.","errors":[{"field":"email","message":"Must be a valid email a
ddress."},{"field":"password","message":"Must be between 8 and 16 characters."}]}
```

## Criação da spec de requirements
Através do modo spec do Kiro, o arquivo requirements foi criado através de um prompt (docs\prompt-to-create-requirements-document.txt) e com o arquivo openApi (users-api.yaml) como contexto

Requirements: Qual será o comportamento da aplicação

## Criação da spec de technical design
Criado seguindo o mesmo padrão do requirements, através do Harness Kiro e prompt (docs\prompt-to-create-design-document.txt)

Technical Design: Como a aplicação será construída