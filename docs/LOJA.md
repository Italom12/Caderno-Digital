# Loja de modelos, capas e adesivos

A loja fica em **Perfil → Loja** (e em **Inserir → Adesivos → Mais na loja**). Ela mostra:

1. **Pacotes incluídos no app** — feitos pelo próprio projeto (licença MIT), instalam na hora, sem internet.
   Ficam em `app/src/main/assets/loja/`:
   - `catalogo.json` — o catálogo embutido (mesmo formato do catálogo online, abaixo);
   - `modelos/*.xtemplate` — modelos de página e capas desenhados só com formas (formato xtemplate,
     ver `app/src/main/assets/templates/AI.md`);
   - os adesivos são **desenhados por código** (`platform/loja/AdesivosDesenhados.kt`), sem imagem de terceiros.
2. **Catálogo online (opcional)** — só aparece quando há um endereço em `LOJA_CATALOGO_URL`
   (arquivo `chaves.properties`, fora do Git; ver `docs/CHAVES.md`). Nada é baixado sem o usuário tocar
   em "Ver o catálogo online" e depois em "Instalar".
3. A aba **Editar modelos** (templates editáveis): escolher qualquer modelo da biblioteca, mudar nome, cores,
   espessura das linhas e os parâmetros dele (espaçamento, quantidades, cores próprias) com prévia,
   e salvar como **modelo novo** (o original não muda).

Instalar um pacote de **modelos** ou **capas** adiciona os modelos à biblioteca de modelos
(`platform/TemplateLibrary.kt`, vão para "Meus modelos" e sincronizam com a pasta das notas).
Instalar um pacote de **adesivos** adiciona os adesivos à biblioteca de adesivos, num pacote com o nome dele.
Reinstalar não duplica: modelos iguais são reconhecidos pelo conteúdo e adesivos do pacote pelo nome.

## Formato do catálogo (`formato: 1`)

```json
{
  "formato": 1,
  "pacotes": [
    {
      "id": "exemplo.planejadores",
      "nome": "Planejadores 2027",
      "descricao": "Anual, mensal e semanal com feriados.",
      "tipo": "modelos",
      "versao": 2,
      "autor": "Nome do criador",
      "licenca": "CC-BY-4.0",
      "itens": [
        { "id": "anual", "nome": "Anual", "tags": ["planejador"], "arquivo": "pacotes/anual.xtemplate" },
        { "id": "mensal", "nome": "Mensal", "arquivo": "https://cdn.exemplo.org/mensal.xtemplate" }
      ]
    },
    {
      "id": "exemplo.adesivos-flores",
      "nome": "Flores",
      "tipo": "adesivos",
      "versao": 1,
      "autor": "Nome do criador",
      "licenca": "CC0-1.0",
      "itens": [
        { "id": "margarida", "nome": "Margarida", "tags": ["flor"], "arquivo": "adesivos/margarida.png" }
      ]
    }
  ]
}
```

| Campo | Obrigatório | O que é |
|---|---|---|
| `formato` | sim | Versão do formato. Hoje, `1`. |
| `pacotes[].id` | sim | Identificador estável: letras minúsculas, números, `.`, `_`, `-` (até 80). É ele que diz se o pacote já foi instalado. |
| `pacotes[].nome` | sim | Nome mostrado (até 80 caracteres). |
| `pacotes[].tipo` | sim | `modelos`, `capas` ou `adesivos`. |
| `pacotes[].versao` | não | Inteiro (padrão 1). Se for maior que a instalada, o botão vira "Atualizar". |
| `pacotes[].descricao`, `autor`, `licenca` | não | Textos mostrados no cartão do pacote. Use licenças que permitam a redistribuição. |
| `itens[].id` | sim | Identificador do item dentro do pacote (mesmas regras do `id` do pacote). |
| `itens[].nome` | não | Nome mostrado (padrão: o `id`). |
| `itens[].tags` | não | Palavras para a busca de adesivos/modelos (até 20). |
| `itens[].arquivo` | sim | Onde está o arquivo, ver abaixo. |

**Arquivos**
- Modelos e capas: um `.xtemplate` (JSON ou pacote zip com imagens, até 16 MiB).
- Adesivos: PNG, WebP ou JPEG (até 8 MiB); PNG/WebP com transparência ficam melhores.
- No catálogo **online**, `arquivo` é um endereço `https://` absoluto ou relativo ao endereço do catálogo.
  `http://`, `file:`, `asset:` e `desenho:` são recusados; redirecionamento para fora do https também.
- No catálogo **embutido**, `arquivo` é `asset:caminho/dentro/de/assets` (sem `..`) ou
  `desenho:forma?cor=#rrggbb&texto=...` (formas que o app desenha: `estrela`, `coracao`, `check`,
  `exclamacao`, `interrogacao`, `seta`, `lampada`, `relogio`, `bandeira`, `alvo`, `sol`, `nuvem`, `chuva`,
  `lua`, `arcoiris`, `feliz`, `neutro`, `triste`, `etiqueta`).

Limites: catálogo até 1 MiB, até 200 pacotes e 300 itens por pacote. Pacotes ou itens inválidos são
pulados; o resto do catálogo continua valendo.

## Publicar um catálogo

Qualquer hospedagem estática com https serve (GitHub Pages, um bucket público etc.): suba o
`catalogo.json` e os arquivos, ponha o endereço do JSON em `chaves.properties` e gere o APK de novo.
Regra do projeto: só modelos/capas/adesivos **próprios** ou de criadores parceiros com licença clara;
nada copiado de outros apps.
