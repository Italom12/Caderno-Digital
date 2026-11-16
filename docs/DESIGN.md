# Caderno Digital — Direção de design

Referências estudadas em 16/11/2026 (inspora.design). Servem de **inspiração de linguagem visual**:
nada de copiar telas, imagens ou marcas. Cada ideia abaixo é reinterpretada com componentes e ícones próprios.

## Princípios
1. **Ícone + rótulo curto** em toda a navegação; rótulos somem quando falta espaço, ícones ficam.
2. **Superfícies escuras calmas** (cinza-grafite, não preto puro, exceto no OLED) com **um cartão de destaque pastel** por tela.
3. **Cantos bem arredondados** (cartões 20–24 dp, botões em pílula) e bordas sutis de 1 dp.
4. **Microinterações com propósito**: brilho, partículas e molas só para confirmar ações importantes.
5. **Funções avançadas escondidas** até serem usadas (regra do produto).

## O que veio de cada referência

| Referência | O que vamos usar | Onde no app |
|---|---|---|
| admin dashboard | Barra lateral escura com seções (título pequeno em maiúsculas), ícone + rótulo + contador; caminho (breadcrumb) no topo; busca em pílula; filtros em chips; botão primário claro em pílula; cartão "uso de armazenamento" no rodapé da barra lateral; cartões de estatística (um grande pastel + pequenos escuros); alternar Tabela/Cartões | Tela inicial (tablet), explorador, rodapé com "Último backup" |
| folders UI | Pastas grandes e "dimensionais" (com volume), cor por pasta; árvore de pastas/subpastas na barra lateral com cor; lista de arquivos abaixo das pastas | Explorador de pastas |
| interactive folder cards | Cartões de pasta translúcidos com prévia das notas; ao abrir, as miniaturas se **abrem em leque**; botões "+" e "⋯" compactos no cartão | Grade de pastas, animação de abrir pasta |
| playful bottom nav | Barra inferior **flutuante em pílula escura**; o ícone ativo se expande num rótulo colorido, com faíscas sutis | Navegação no celular (Início, Pastas, Rápidas, Foco, Ajustes) |
| dark/light mode toggle | Interruptor quadrado arredondado com sol/lua, brilho quente no claro e frio no escuro, sombra de profundidade | Aparência: Seguir aparelho · Claro · Escuro · OLED |
| pixel-art farm ("A changing sky") | Painel translúcido flutuante com seletor ‹ Noite › e interruptores "seguir horário" | **Modo leitura** (Mais escuro / Amarelado + intensidade + automático à noite) |
| galaxy brain effort slider | Controle deslizante escuro com trilha preenchida em degradê, ícone brilhante no polegar, rótulos nas pontas e marca "Recomendado" | Estabilização do traço (Mais rápido ↔ Mais suave), intensidade do modo leitura, espessura |
| color text in notes | Paleta flutuante de bolinhas coloridas sobre a seleção; o resto do texto esmaece durante a formatação | Cor/grifo do texto digitado, cor de traços selecionados com o laço |
| storage scanner | Blocos de "partículas" coloridos por categoria mostrando espaço usado; contador animado; esvaziar se dissolve | Tela de Armazenamento e Backup (PDFs, imagens, áudio, notas, cache) |
| thanos snap ticket | Efeito de **desintegração em partículas** | Excluir nota/esvaziar lixeira (sempre depois da confirmação) |
| pro membership card | Cartão holográfico com faixas pastel em movimento sobre um modal escuro | Boas-vindas (primeira abertura) e tela "Sobre"; opção de capa holográfica |
| plasma app | Cartão de metal escovado; botões de ação arredondados em par (um escuro, um claro) | Capas de caderno com textura metálica; pares de ação "Criar nota / Importar PDF" |

## Tokens
- Raios: pequeno 10 dp · médio 16 dp · grande 24 dp · pílula 999 dp.
- Espaçamento base 4 dp (8 / 12 / 16 / 24).
- Cores: Material You quando ligado; senão cor de destaque escolhida. Cartão de destaque = tom pastel do destaque
  (claro no tema escuro, como no dashboard de referência).
- Movimento: entrada 220 ms (ease-out), mola suave para cartões/pastas; partículas ≤ 600 ms; respeitar
  "Remover animações" do Android.

## Modo leitura
- Filtro por cima de **todo o app** (interface, página e PDF): **Mais escuro** (cinza neutro) ou **Amarelado** (luz quente).
- Intensidade ajustável; atalho rápido na barra/bolinha; opção automática à noite (fase seguinte).
- Não altera os arquivos nem a exportação: é só a tela.
