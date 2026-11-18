# Chaves e endereços opcionais

Algumas funções precisam de chaves ou endereços que **não vão para o Git**. Elas ficam no arquivo
`chaves.properties`, na raiz do projeto (ao lado de `keystore.properties`), já listado no `.gitignore`.
Sem o arquivo, ou sem uma linha dele, o app compila e funciona normalmente; só a função que depende
daquela chave fica desligada.

Formato: uma linha `NOME=valor` por chave, por exemplo:

```properties
LOJA_CATALOGO_URL=https://exemplo.org/caderno/catalogo.json
```

Depois de mudar o arquivo, gere o APK de novo (`gradlew.bat assembleDebug`).

## Loja: catálogo online (`LOJA_CATALOGO_URL`)

- **Para quê:** mostra, na Loja (Perfil → Loja), a seção "Catálogo online" com pacotes de modelos,
  capas e adesivos para baixar. Os pacotes que vêm com o app funcionam sem isso.
- **Valor:** o endereço `https://` de um `catalogo.json` no formato descrito em `docs/LOJA.md`.
  Endereços que não começam com `https://` são ignorados.
- **Sem a chave:** a seção "Catálogo online" não aparece.
- **Custo/limite:** nenhum por parte do app; é só um arquivo estático na hospedagem que você escolher.
