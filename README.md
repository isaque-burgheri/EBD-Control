# EBD Controle — App Android

Sistema de gestão da Escola Bíblica Dominical: **classes, membros (com aniversários),
chamada/presença, pontuação e ranking dos alunos, relatórios com gráficos e ajuda de custo
dos professores**, com alerta de faltas seguidas, WhatsApp para visitantes e aniversariantes,
lembrete de domingo e ranking em imagem.
Funciona **offline** guardando os dados no próprio celular, com **backup local**
(arquivo `.json`) e **sincronização em nuvem** opcional via Google Sheets + Apps Script.

> App próprio. Não usa marca, textos ou código de terceiros.

---

## Capturas de tela

Ainda não há capturas **reais** nesta documentação. As imagens de `docs/screenshots/` são
mockups antigos, de antes da identidade atual (preto quente, verde-limão e papel), e não foram
usadas aqui de propósito. Para incluir capturas reais, tire-as no aparelho **com dados
fictícios** (nunca nomes ou telefones de membros) e salve-as em `docs/screenshots/`.

---

## 1. Pré-requisitos
- **Android Studio** (versão recente — ex.: Ladybug/Meerkat ou mais novo).
- **JDK 17** (já vem embutido no Android Studio).
- Internet **na primeira abertura** (o Gradle baixa as dependências).

## 2. Abrir o projeto
1. Descompacte o `EBDControle.zip`.
2. No Android Studio: **File → Open** e selecione a pasta `EBDControle`.
3. Aguarde o **Gradle Sync** terminar (alguns minutos na primeira vez).
4. Se aparecer um aviso para **atualizar o AGP/Gradle**, pode aceitar pelo
   **AGP Upgrade Assistant** — o projeto é padrão e atualiza sem problemas.

> **Sobre o `gradle-wrapper.jar`:** não incluído como binário. O Android Studio
> **gera ele sozinho** ao abrir/sincronizar. (Se for compilar por linha de comando
> e ele faltar, rode `gradle wrapper --gradle-version 8.11.1` ou apenas abra no
> Android Studio.)

## 3. Gerar o APK

### Automaticamente pelo GitHub Actions

O fluxo [Gerar APK](../../actions/workflows/gerar-apk.yml) roda ao alterar o app,
o Gradle ou o próprio fluxo na branch `master`. Também pode ser iniciado em
**Actions → Gerar APK → Run workflow**. O ZIP com o APK fica em **Artifacts** por 14 dias.
Mudanças apenas na documentação não disparam a compilação.

Gera o **release** (`com.ebd.controle`) assinado com a chave fixa do repositório
(`app/assinatura/ebd-publica.jks`); cada versão instala por cima da anterior.

Para gerar o **release que atualiza o app principal**, cadastre em
**Settings → Secrets and variables → Actions** estes quatro secrets:

| Secret | Conteúdo |
|---|---|
| `EBD_KEYSTORE_BASE64` | Arquivo `.jks` original convertido para Base64, em uma única linha |
| `EBD_STORE_PASSWORD` | Senha do arquivo da chave |
| `EBD_KEY_ALIAS` | Alias da chave (ex.: `ebd`) |
| `EBD_KEY_PASSWORD` | Senha da chave |

Use a mesma chave dos APKs já instalados. Não crie outra para substituir a original.
Não publique o `.jks` nem suas senhas no repositório. Se apenas parte dos secrets estiver
configurada, a compilação para com uma mensagem de assinatura incompleta.
Depois de configurar os quatro, execute o fluxo manualmente para obter o release.


### Para distribuir
O `assembleRelease` só gera um APK **instalável** se houver uma chave de assinatura. Sem
`keystore.properties` ele sai **sem assinatura** (`app-release-unsigned.apk`), que o Android
recusa instalar.

**Estado atual do projeto:** o release usa a chave fixa e pública `app/assinatura/ebd-publica.jks`
(senha `ebd-controle`, alias `ebd`), então `./gradlew :app:assembleRelease` já gera um APK
instalável e atualizável em qualquer computador. **Não troque nem apague essa chave.**
O que vale abaixo é para quem não tiver esse arquivo:

- Um APK de **debug** (`assembleDebug`) instala, mas é assinado com a chave de debug **daquele
  computador**. Outro computador (ou o mesmo, depois de formatar) gera outra chave, e o Android
  recusa a atualização por cima com "conflito com um pacote já existente". A única saída é
  desinstalar, **perdendo os dados locais de quem não tinha sincronizado**.
- Antes de qualquer reinstalação: **sincronize os celulares** e exporte uma cópia pela tela
  **Backup**.
- Se um dia for criada uma chave: `keytool -genkeypair -v -keystore ebd-release.jks -alias ebd
  -keyalg RSA -keysize 2048 -validity 10000`, copie `keystore.properties.exemplo` para
  `keystore.properties` e preencha. Guarde o `.jks` e a senha **fora** deste computador; perdê-los
  é o mesmo problema de não ter chave. Nenhum dos dois entra no git.

### Só para testar
`./gradlew :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
Serve para rodar no seu aparelho; não passe adiante.

### A versão
Uma linha só, em `app/build.gradle.kts`:

```kotlin
val versao = "3.8"
```

O `versionCode` é calculado a partir dela (`3*100 + 8 = 308`) e precisa sempre crescer,
senão o Android recusa a instalação como downgrade. **Não edite o `versionCode` à mão.**

## 4. Instalar nos celulares
1. Envie o arquivo `.apk` (WhatsApp, Drive, cabo etc.).
2. No celular, toque no arquivo e permita **"instalar de fontes desconhecidas"**.
3. Pronto. Cada celular terá seus próprios dados (ou compartilhados, se ativar a nuvem).

## 5. Dados, backup e sincronização

### Backup local (arquivo `.json`)
Tela **Início → Backup e dados**:
- **Exportar** gera um `.json` com TODOS os dados — as 9 tabelas: classes, membros,
  chamadas, presenças, visitantes, situação das revistas por trimestre, critérios de
  pontuação, pontos lançados e contribuições dos professores.
- **Restaurar** lê um `.json` e **substitui** os dados atuais pelos do arquivo
  (pede confirmação antes). Use para recuperar uma cópia ou migrar para outro celular.

> O arquivo guarda também a identidade de sincronização de cada registro (`uid` e
> `updatedAt`). É o que permite restaurar num aparelho que usa a nuvem sem duplicar
> a planilha inteira. Formato na **versão 3**; o app recusa arquivo de versão mais
> nova que a que ele entende, e recusa também um despejo da sincronização escolhido
> por engano — a restauração apaga o banco, então tudo o que dá para conferir é
> conferido antes.

### Sincronização em nuvem (Google Sheets)
Permite que **vários celulares** usem os mesmos dados, compartilhando uma planilha:

1. Crie uma planilha no Google e abra **Extensões → Apps Script**.
2. Cole o código do backend ([`appscript/Code.gs`](appscript/Code.gs)) e salve.
3. **Implantar → Nova implantação → App da Web**:
   - Executar como: *Eu*
   - Quem tem acesso: *Qualquer pessoa*
   As abas, com os cabeçalhos certos, são criadas pelo próprio app na primeira sincronização.
4. A URL `/exec` é um **segredo**: quem a tem lê e grava a planilha inteira. Não a publique.
5. Copie a URL `/exec` e cole em **Configurações → Nuvem e Backup → URL do
   Google Apps Script** dentro do app.
6. Toque em **Sincronizar com Google Sheets**.

> **Como funciona:** o app envia o que tem; o servidor mescla por `uid` com a regra
> "última alteração vence" (`updatedAt`) e devolve o estado completo. Nomes de classe
> e aluno aparecem em colunas de apoio ao lado dos IDs, sem afetar a sincronização.

> **Abas da planilha:** `classes`, `alunos`, `chamadas`, `presencas`,
> `revistasAlunos`, `criterios`, `pontos`, `contribuicoes` e `visitantes`.

> **Em celular novo:** cole a URL e toque em **Sincronizar agora**. Como toda
> sincronização é de mão dupla — envia o que mudou e aplica o que volta — isso já traz
> a planilha inteira; o antigo "Baixar da nuvem" deixou de ser necessário e saiu.
> Instalação limpa nasce sem classes e sem membros; os critérios de pontuação padrão,
> esses sim, já vêm.

#### Cuidados com a planilha

- As abas são lidas por **posição de coluna**. Antes de ler ou gravar, o script confere os
  títulos; se algo estiver fora do lugar ele **recusa** e avisa, em vez de gravar desalinhado.
  Por isso, não insira, apague nem reordene colunas na mão.
- **Só uma implantação** do script deve estar em uso, e a URL colada nos celulares tem de ser a
  dela. Duas implantações com versões diferentes do código foi o que desalinhou a planilha.
- Publicou uma mudança no `Code.gs`? Cole o código e crie uma **nova versão** da mesma
  implantação (a URL não muda). Os testes do script rodam com `node --test "appscript/testes/*.test.js"`.
- `appscript/Diagnostico.gs` (`DIAGNOSTICAR_PLANILHA`) só **lê** e conta linhas, colunas
  deslocadas e datas inválidas, sem mostrar dados pessoais. `appscript/Reparo.gs` conserta uma
  planilha no desenho antigo: rode primeiro `SIMULAR_REPARO_PLANILHA`; ele guarda uma cópia de
  cada aba (`... (antes do reparo)`) antes de mexer.
- Faça uma cópia da planilha antes de qualquer reparo.

> **Fuso horário da planilha:** confira em **Arquivo → Configurações** que está em
> `(GMT-03:00) São Paulo`. Fuso divergente desloca datas em um dia no ida-e-volta.

## 6. Pontuação e ranking dos alunos

Tela **Início → Pontuação e ranking dos alunos** (também acessível pelo atalho 🏆
no Dashboard). Feita para marcar pontos **rápido** durante a aula e acompanhar a
disputa por trimestre.

### Aba "Marcar pontos"
- Escolha a **classe** e a **data**; cada aluno aparece com botões de toque rápido.
- Critérios de **toque único** (presença, pontualidade, participação, visitante):
  um toque marca/desmarca.
- Critérios **por quantidade** (alimentos por unidade/peso): botão **− / +** para
  contar unidades; os pontos são multiplicados automaticamente.
- O **total do aluno no dia** atualiza na hora, já contando o que você acabou de marcar.
- Marque à vontade: **nada é gravado até o botão "Salvar pontuação"** no fim da lista,
  igual à tela de Chamada. O aviso no topo mostra quantas marcações estão pendentes, e
  trocar de classe ou de data com marcações abertas pede confirmação.
- Alunos marcados como **especiais (inclusão)** veem automaticamente o grupo de
  metas adaptadas.

### Aba "Ranking"
- **Pódio do trimestre** (ouro/prata/bronze), com filtro por classe.
- **Desempate por menos faltas** (contadas a partir das chamadas registradas).

### Critérios (o que vale ponto)
- Botão **Critérios** abre o catálogo editável — crie, edite valores e exclua.
- Organizados em grupos: **Regulares**, **Especiais (inclusão)**,
  **Alimento p/ o café** (pontuação fixa) e **Cesta básica** (tabelada por item).
- O app já vem com um conjunto padrão de critérios; tudo é ajustável pela tela e
  sincroniza pela nuvem (abas `criterios` e `pontos`).

> **Aluno especial:** marque no cadastro em **Membros → editar aluno →
> "Aluno especial (inclusão)"**. Isso troca o grupo de critérios exibido para ele
> na marcação.

## 7. Contribuições dos professores

Tela **Início → Contribuições dos professores**. O trabalho na EBD é voluntário e a
oferta de domingo raramente cobre o café — a diferença saía do bolso de quem coordena.
Os professores passaram a contribuir com um valor mensal, e esta tela existe para dar
transparência ao que entrou e ao que foi repassado ao diretor.

- **Por trimestre**, com os três meses lado a lado e uma linha por professor.
- Toque num mês para registrar: **valor**, **forma** (dinheiro ou pix), **data** e uma
  observação. O valor vem preenchido com o combinado, mas é livre — quem der mais ou
  menos é registrado como deu.
- O resumo no topo mostra o **total do trimestre**, quantos contribuíram, a quebra
  **por mês** e **por forma de pagamento**.
- Mês sem lançamento aparece com um traço, não com "R$ 0,00": a contribuição é
  voluntária, e a tela mostra o que entrou — nunca o que "falta" alguém pagar.

> **Quem aparece aqui:** quem estiver marcado em **Membros → editar membro →
> "É professor"**. Desmarcar tira a pessoa da lista sem apagar o que ela já
> contribuiu — o histórico volta se ela for marcada de novo.

## 8. Aparência (tema claro e escuro)
- Toggle em **Configurações → Aparência → Tema Escuro**.
- **Tema claro — _branco editorial_**: fundo branco quente sobre fundo de
  **papel (#F6F2EA)**, cards de borda fina e cantos arredondados, **preto quente (#1A1615)**
  como cor de ação e o **verde-limão** da marca como acento de destaque — usado com
  parcimônia, sempre como preenchimento (pílula da navegação, FAB, "marca-texto").
- **Tema escuro**: fundo preto quente, superfícies carvão e o verde-limão da marca como
  acento; texto em tom de papel e metadados em areia. Sem azul, sem violeta, sem gradientes.
- **Tipografia editorial** em todo o app: manchetes em **Playfair Display**
  (serifa, com itálico realçando uma palavra-chave) e corpo, dados, labels e
  *kickers* em **Geist**.
- Fontes embarcadas no APK (`res/font/`), sob a SIL Open Font License.

## 9. Personalização rápida
- Nome do app: `app/src/main/res/values/strings.xml`.
- Cores e tipografia: `app/src/main/java/com/ebd/controle/ui/theme/Theme.kt`.
- Componentes visuais (cards, gráfico): `ui/components/Components.kt`.
- Layout da tela inicial: `ui/screens/DashboardScreen.kt`.
- Pacote/ID do app: `com.ebd.controle` (em `app/build.gradle.kts`).

## 10. Estrutura do projeto
```
├── app/src/main/
│   ├── java/com/ebd/controle/
│   │   ├── MainActivity.kt
│   │   ├── EBDApp.kt
│   │   ├── data/                  # Room (banco local), backup, sincronização
│   │   │   ├── Entities.kt, Daos.kt, AppDatabase.kt
│   │   │   ├── Repository.kt, Backup.kt, Util.kt
│   │   │   ├── Faltas.kt, WhatsApp.kt   # regras puras, com testes
│   │   │   └── network/SyncEngine.kt
│   │   ├── lembrete/              # aviso de domingo às 10h20
│   │   └── ui/
│   │       ├── *ViewModel.kt      # um arquivo por tela (Chamada, Pontuação, Relatórios...)
│   │       ├── theme/Theme.kt     # paletas e tipografia
│   │       ├── components/        # StatCard, BarChart, Dropdown, DateField
│   │       ├── nav/Navigation.kt  # barra inferior + roteamento
│   │       └── screens/           # 11 telas (Dashboard, Chamada, Pontuação, etc.)
│   └── (CLAUDE.md na raiz reúne as decisões de projeto, para quem for mexer)
│   └── res/
│       ├── font/                  # Geist + Playfair Display
│       └── values/                # strings.xml, themes.xml, colors.xml
├── appscript/Code.gs              # backend da sincronização (Google Apps Script)
├── keystore.properties.exemplo    # modelo da config de assinatura (o real fica fora do git)
├── CLAUDE.md                      # decisões de projeto e armadilhas conhecidas
└── docs/ANALISE.md                # diagnóstico técnico e ordem de trabalho
```

> **Banco de dados (Room):** versão atual **10**. As migrações rodam sozinhas na
> primeira abertura após a atualização, sem apagar dados — a 8→9 enxugou o esquema
> (saíram finanças e as tabelas antigas de revista) e a 9→10 acrescentou a coluna
> `professor` em `alunos` e a tabela `contribuicoes_professores`.
> Em instalação limpa **não há migração**: o esquema nasce na versão atual e um
> `onCreate` semeia os critérios padrão. Por isso, o que precisa existir num banco
> novo tem de estar no `onCreate` também, e não só dentro da migração.

> **Estado do código:** [`docs/ANALISE.md`](docs/ANALISE.md) documenta os defeitos de
> integridade de dados encontrados em agosto/2026, o que já foi corrigido e o que
> continua em aberto. Vale a leitura antes de mexer na camada de sincronização.

## 11. Se o Gradle Sync falhar por versão
- Aceite as sugestões de atualização do Android Studio (AGP Upgrade Assistant).
- Versões usadas: Gradle 8.11.1, AGP 8.9.3, Kotlin 2.1.21, Compose BOM 2024.10.01,
  Room 2.6.1, KSP 2.1.21-2.0.1. O AGP 8.9 pede um Android Studio recente (Meerkat ou mais novo).
- Caso o Room reclame do KSP, confirme a linha `ksp.useKSP2=false` em
  `gradle.properties` (já incluída), ou atualize o Room para a versão estável
  mais recente da série 2.x.
- **`minSdk` é 26** (Android 8.0+), exigido pelas fontes variáveis do tema.

## 12. Créditos
- **Geist** — Vercel, sob a SIL Open Font License 1.1.
- **Playfair Display** — Claus Eggers Sørensen, sob a SIL Open Font License 1.1.
- Ícones no estilo Material Symbols (Google), sob a Apache License 2.0.
