# EBD Controle — notas para quem for mexer

App Android (Kotlin + Compose) de gestão da Escola Bíblica Dominical: classes,
membros, chamada, Revista Presente, Fundo EBD e relatórios. Pontuação/ranking é legado arquivado.

Este arquivo guarda o que **não dá para deduzir lendo o código** — as decisões que já
foram tomadas e os erros que já custaram caro. O resto está nos comentários do código,
que são detalhados de propósito.

## O contexto que explica quase tudo

O app é usado por **três pessoas** (coordenador, diretor e o autor), numa igreja, com
os dados de ~63 membros. Isso define as prioridades:

- **Perder dado é o pior defeito possível.** Não há suporte, não há QA, e quem usa não
  vai saber diagnosticar. Vale escrever mais código para não perder nada.
- Funciona **offline**. A internet da igreja é ruim e a chamada acontece no domingo de
  manhã, com ou sem sinal.
- Ninguém vai "configurar" nada. O que precisar de configuração precisa de um padrão
  que já funcione sozinho.

## O "banco de dados" é uma planilha do Google

Room local + sincronização de mão dupla com uma planilha, via Apps Script
(`appscript/Code.gs`). A planilha é onde o coordenador olha os dados fora do app.

**Regras da sincronização** (mexer aqui sem entender já quebrou o app antes):

- Merge por `uid`, **última alteração vence** (`updatedAt`, comparação estritamente
  maior). Todas as tabelas têm `uid` / `updatedAt` / `deleted`.
- **Exclusão é lógica.** A linha nunca some, fica com `deleted = 1` — é assim que a
  exclusão se propaga para os outros celulares.
- **`uid` determinístico onde a linha é única por natureza**: presença é
  `"chamadaUid:alunoUid"`, chamada nova é `"chamada:classeUid:diaUtc"` (chamada antiga mantém o uid
  aleatório que já tem; a excluída do mesmo dia é reaproveitada), ponto é `"alunoUid:criterioUid:data"`, contribuição é
  `"contrib:alunoUid:ano:mes"`. É o que impede dois celulares de criarem linhas
  duplicadas para o mesmo fato.
- **Campo ausente é falta de informação, não exclusão.** Um aparelho numa versão
  anterior não envia os campos novos; sem guarda, o primeiro sync dele apaga o campo
  em todos os outros. Ver `temValor()` em `Repository.kt` — vale para célula vazia na
  planilha também.
- As abas da planilha são lidas **por posição de coluna**. Inserir uma coluna no lugar
  errado desalinha `updatedAt`/`deleted` silenciosamente. O script confere os títulos
  antes de ler/gravar e recusa se algo estiver fora do lugar. As antigas `MIGRAR_PARA_Vn`
  e o reset foram **removidos** (apagavam dado); mudança de schema agora é feita com uma
  função de reparo como `Reparo.gs` (simula, copia as abas, grava numa operação só) e testes
  em `appscript/testes/`. **Uma única implantação** do script: duas versões ao mesmo tempo
  foi o que desalinhou a planilha.
- A URL `/exec` é **secreta**: `doGet` sem parâmetro devolve a planilha inteira, com
  telefones e datas de nascimento. Não há recorte público: o mural na web foi
  descontinuado. O ranking existe só dentro do app.

Nada chama a sincronização diretamente. O `SyncManager` observa o `InvalidationTracker`
do Room e dispara ~2,5 s depois de qualquer gravação, no foreground e a cada 15 min.
**Consequência prática:** uma tela que grava a cada toque gera uma rajada de sincronizações,
e cada uma envia o banco inteiro. Por isso Chamada e Pontuação acumulam em memória e
gravam num botão só.

## Telas que acumulam antes de gravar

`ChamadaScreen` e a aba "Marcar pontos" de `PontuacaoScreen` seguem o mesmo padrão:
marca-se à vontade, nada toca o banco até o botão no fim da lista. Ao mexer nelas:

- O rascunho precisa **sobreviver à navegação**. O `ViewModel` de uma aba morre quando
  se troca de item na barra inferior (`popUpTo` com `saveState`). Chamada usa
  `rememberSaveable` com savers; Pontuação usa `SavedStateHandle`.
- **Classe e data andam junto do rascunho.** Um rascunho restaurado sobre outra classe
  ou outro domingo lança os pontos no lugar errado.
- **Grave só as diferenças.** Linha não tocada não deve ter o `updatedAt` mexido, senão
  volta a viajar para a planilha sem necessidade.
- Trocar de classe/data com marcações pendentes **pede confirmação**. Antes do
  salvamento em lote não havia nada a perder; agora há.

## Quem é "professor"

`Aluno.professor`, um booleano próprio — **não** o `cargo` e **não** a classe. Os dois
foram testados contra os dados reais e falharam: há professor lotado na classe que
ensina (Crianças), e `cargo` é texto livre onde só 3 de 10 professores tinham
"Professor". A tela de Contribuições lista quem tem essa marca e está ativo;
desmarcar tira a pessoa da lista sem apagar o histórico dela.

## Testes do script da planilha

`appscript/Code.gs` roda de verdade, numa planilha falsa em memória, com Node (sem internet):

```bash
node --test "appscript/testes/*.test.js"
```

Mexeu no `Code.gs`? Rode isto e acrescente um teste em `appscript/testes/`. Publicar a mudança
continua sendo manual: colar o código e criar uma **nova versão** da implantação.

## Versão

**Uma linha só**, em `app/build.gradle.kts`:

```kotlin
val versao = "3.11"
```

O `versionCode` é calculado (`3*100 + 11 = 311`). Nunca edite o `versionCode` à mão — foi
exatamente assim que ele ficou em `3` enquanto o nome já estava em `3.2`.

## Assinatura

O release é assinado com uma **chave fixa e pública** que está no repositório
(`app/assinatura/ebd-publica.jks`, senha `ebd-controle`, alias `ebd`) — decisão do autor: não
haverá chave secreta. Assim o APK tem a mesma assinatura em qualquer computador e no GitHub, e cada
versão instala por cima da anterior. **Nunca troque nem apague esse arquivo**: trocar a chave
obriga a desinstalar o app em todos os celulares (perde o que não sincronizou). Se existir
`keystore.properties` (ou os secrets `EBD_*` no GitHub), eles têm prioridade sobre a chave fixa.
O custo: quem tiver acesso ao código consegue assinar um APK falso com essa chave.

## Build

Precisa de JDK 17+ (o do Android Studio serve: `Android Studio/jbr`).

```bash
./gradlew :app:assembleRelease
```

Em algumas sessões o Gradle falha com `Unable to establish loopback connection`: é o
`TEMP` longo demais para os sockets AF_UNIX do daemon. Aponte `TMP`/`TEMP` para um
caminho curto (`C:\gtmp`) antes de buildar.

## Migrações do Room

Nunca ligue `fallbackToDestructiveMigration`: ele apaga o banco em silêncio. Rode
`./gradlew :app:testDebugUnitTest` ao mexer em dados.

Uma migração por versão, em `AppDatabase.kt`, e **atualize `VERSAO_ESQUEMA` junto** da
anotação `@Database` (a anotação não aceita referência ao companion, então os dois
espelham o mesmo número na mão).

O `minSdk` é 26 e o SQLite dele **não tem `ALTER TABLE DROP COLUMN`** — remover coluna
exige recriar a tabela (ver `MIGRATION_8_9`).

Instalação limpa **não roda migração nenhuma**: o que precisa existir num banco novo vai
no `addCallback(onCreate)`, não só dentro da migração. Foi assim que os critérios de
pontuação sumiram numa instalação do zero.

## Ao adicionar uma tabela ou um campo

Oito lugares, e esquecer um só aparece semanas depois:

1. `Entities.kt`
2. `Daos.kt`
3. `AppDatabase.kt` — entidade, `version`, `VERSAO_ESQUEMA` e a migração
4. `Repository.kt` — CRUD, `coletarParaBackup`, `restaurarDeBackup`, `limparTudo`,
   `montarPayloadSync`, `aplicarSync`
5. `Backup.kt` — `DadosBackup`, escrita e leitura do `.json`
6. `appscript/Code.gs` — `SCHEMA`, mais um reparo para planilhas já existentes (ver acima)
7. A UI
8. `SyncManager.TABELAS` (só tabela nova), senão a mudança não dispara a sincronização;
   `TabelasObservadasTest` acusa o esquecimento

## Idioma

Código, comentários e commits em **português**. Nomes de identificadores também
(`salvarChamada`, `marcasSalvas`, `recarregarMarcacao`). Mantenha.

## Outras regras que já custaram caro

- **Carimbo (`updatedAt`) estritamente crescente** no aparelho (`Repository.agora()`, semeado
  com o maior carimbo do banco ao abrir): relógio atrasado não pode fazer a edição nova perder.
- **Resposta da planilha só é sucesso se tiver as listas** `classes` e `alunos`
  (`SyncEngine.interpretar`); vazio ou `{}` é erro, nunca "Sincronizado".
- **Sem "janela de eco"** no `SyncManager`: ela descartava edições do usuário.
- **Chamada nova** usa o uid `chamada:classeUid:diaUtc`; a excluída do mesmo dia é reaproveitada.
- Regras puras com testes: `Faltas.kt` (5 faltas seguidas), `WhatsApp.kt` (formatos de telefone),
  `LembreteChamada` (10h20 de domingo), `RankingImagem.kt`.
- ViewModels: um arquivo por tela em `ui/`; `Comum.kt` guarda `repo()` e `stateInDefault`.


## Fundo EBD e Revista Presente (Room 12)
A tabela `lancamentos_fundo` é um caixa independente. Valores são armazenados em centavos
(`valorCentavos`, INTEGER), nunca em ponto flutuante. Receita e despesa são movimentos
separados; correção é estorno lógico (`deleted = 1`) e novo lançamento, sem apagar trilha.

A migração 10 -> 11 só cria a tabela. Não converte automaticamente ofertas de `chamadas`
nem contribuições de `contribuicoes_professores`: são registros de naturezas diferentes.
A nova aba `lancamentosFundo` foi adicionada ao FINAL do `SCHEMA` do Apps Script para não
mover nenhuma coluna das abas já existentes.

Ao alterar o Fundo, atualizar em conjunto:
- `FundoEbd.kt` (entidade/DAO);
- `AppDatabase.kt` (versão, migração e DAO);
- `Repository.kt` (carimbo, backup, payload e merge por uid);
- `Backup.kt` (versão 5);
- `appscript/Code.gs` e `SyncManager.TABELAS`;
- testes de saldo, estorno, backup, sync e `TabelasObservadasTest`.


## Pedidos e recebimento de revistas (Room 12)
A tabela `pedidos_revistas` registra planejamento, pedido e recebimento por ano/trimestre
e faixa etária. O fluxo usa `PLANEJADO`, `PEDIDO` e `RECEBIDO`; recebimento registra
`dataRecebimento`. Valores unitários ficam em centavos. A entidade precisa estar em backup
(versão 6), merge por UID, Apps Script (`pedidosRevistas`) e `SyncManager.TABELAS`.
A aba é acrescentada ao fim do esquema para não deslocar colunas antigas.
