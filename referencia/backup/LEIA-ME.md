# Código de referência: backup local e Google Drive

Escrito e testado no Samsung Notes modificado (Java puro, só APIs do Android). Funcionou no aparelho:
vincular conta Google, backup manual/automático no Drive, restaurar com junção.

Use como **referência de lógica**, reescrevendo em Kotlin no app novo:
- `DriveSync.java` — conta via AccountManager, token OAuth (`drive.file`), pasta no Drive, upload resumable, download.
  No app novo prefira a API Google Identity (AuthorizationClient), mantendo a mesma lógica REST.
- `BackupCore.java` — zip/unzip dos dados, pasta temporária própria, trava contra backups simultâneos.
- `LocalBackup.java` — cópia em `Documentos/.../backup`, mantém as 5 mais recentes.
- `BackupJobService.java` — backups automáticos diários (no app novo, use WorkManager).
- `Merge.java` — junção de bancos por UUID/lastModifiedAt. A regra vale para o app novo:
  só no backup → adiciona; só no aparelho → mantém; nos dois → fica a versão mais recente.
- `BackupActivity.java` — tela no estilo StarNote (menu lateral, cartões). No app novo, refazer em Compose.

Lições aprendidas:
- Nunca use a pasta de cache para o zip temporário (o sistema/app pode limpar no meio).
- Peça a permissão do Google **antes** de montar o zip.
- O erro `UnregisteredOnApiConsole` = falta o ID do cliente OAuth Android com pacote + SHA-1 corretos.
