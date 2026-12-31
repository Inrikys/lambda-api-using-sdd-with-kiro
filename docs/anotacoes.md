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

