# EBD Presente — App Android

Aplicativo de gestão da **Escola Bíblica Dominical**: classes, membros, chamada, Programa Revista Presente, Fundo EBD, relatórios, visitantes, aniversariantes e histórico legado de pontuação.

Funciona **offline** (os dados ficam no celular) e, se quiser, **sincroniza entre vários
celulares** por uma planilha do Google. Feito para três pessoas numa igreja, com cerca de 60
membros — por isso a prioridade é **nunca perder dado** e **funcionar sem sinal**.

> App próprio. Não usa marca, textos ou código de terceiros.

---

## O que ele faz

| | |
|---|---|
| **Chamada** | Marca presença por classe e domingo, com rodapé fixo (contador + Salvar), "marcar todos" e visitantes. Nada é gravado até você salvar; o rascunho sobrevive a trocar de aba. |
| **Faltantes** | Lista quem tem **5 faltas seguidas ou mais**, com botão de WhatsApp para chamar a pessoa (sem telefone cadastrado aparece "+ telefone", para digitar ali mesmo). O Início mostra só um aviso curto. |
| **Lembrete de domingo** | Aviso às **10h20** se alguma classe ainda não fez a chamada (liga/desliga em Configurações). |
| **Revista Presente** | Apuração trimestral de frequência, entrega gratuita e controle de pedidos/recebimento de revistas por faixa etária. |
| **Fundo EBD** | Receitas, despesas, saldo, extrato e prestação de contas, separado das ofertas de chamada e das contribuições históricas. |
| **Pontuação antiga** | Arquivada: dados preservados em banco, backup e nuvem; telas operacionais retiradas da navegação. |
| **Membros e classes** | Cadastro completo, aluno especial (inclusão), marca de professor, exclusão com confirmação. |
| **Aniversariantes e visitantes** | Próximos 30 dias e acompanhamento de visitantes. Os botões de WhatsApp já levam uma mensagem pronta em nome da EBD; sem telefone, "+ telefone" cadastra ali mesmo. |
| **Relatórios** | Relatório da aula (presença e oferta) e do trimestre, com gráficos. |
| **Contribuições dos professores** | Valor mensal por trimestre, por forma de pagamento. |
| **Backup e nuvem** | Exporta/restaura um `.json`; cópias automáticas diárias; sincronização opcional com Google Sheets. |
| **Tema claro e escuro** | Verde-floresta e sálvia sobre papel (claro) e preto quente (escuro). |

---

## Instalar e atualizar

1. Abra a aba **Actions** do repositório → fluxo **Gerar APK** → a execução mais recente na
   `master` → **Artifacts** → `EBD-Control-APK-release` (o ZIP guarda o `.apk` por 14 dias).
2. Envie o `.apk` ao celular (WhatsApp, Drive, cabo) e toque nele; permita instalar de fontes
   desconhecidas.
3. **Atualizar**: instale o APK novo por cima. Os dados ficam, porque toda versão sai com a
   **mesma assinatura** (ver [Assinatura](#assinatura)).
4. **Celular novo ou reinstalação**: em Configurações cole a URL da planilha e toque em
   **Sincronizar agora**; isso traz tudo de volta. Alternativa: tela **Backup → Restaurar** com
   um `.json` exportado antes.

> Antes de **desinstalar** o app, sincronize e exporte uma cópia pela tela Backup: o que só
> existe no celular se perde.

---

## Sincronização com Google Sheets (opcional)

Vários celulares compartilham os mesmos dados por uma planilha, via Google Apps Script
(código em [`appscript/Code.gs`](appscript/Code.gs)).

**Montar (uma vez):**

1. Crie uma planilha no Google e abra **Extensões → Apps Script**.
2. Cole o código do backend e salve.
3. **Implantar → Nova implantação → App da Web**: executar como *Eu*, acesso *Qualquer pessoa*.
4. Copie a URL `/exec` e cole em **Configurações → Nuvem e Backup → URL do Google Apps Script**
   em cada celular. As abas são criadas pelo próprio app na primeira sincronização.

> A URL `/exec` é um **segredo**: quem a tem lê e grava a planilha inteira (telefones e datas
> de nascimento incluídos). Não a publique.


**Atualização do EBD Presente:** antes de usar o Fundo EBD em vários celulares, atualize o
`appscript/Code.gs` com a versão deste repositório e publique uma **nova versão** da mesma implantação.
As abas `lancamentosFundo` e `pedidosRevistas` serão criadas automaticamente. O app identifica um script antigo e não marca
uma sincronização incompleta como sucesso.

**Como funciona:** o app envia o que tem; o script mescla por `uid` com a regra **"última
alteração vence"** (`updatedAt`) e devolve o estado completo. A exclusão é lógica (a linha fica
com `deleted = 1`), é assim que ela chega aos outros celulares. Sincroniza ao abrir o app, a cada
15 minutos e ~2,5 s depois de qualquer alteração.

**Cuidados com a planilha:**

- As abas são lidas **por posição de coluna**. O script confere os títulos e **recusa** se algo
  estiver fora do lugar. Não insira, apague nem reordene colunas na mão.
- Mantenha **uma única implantação** do script; a URL dos celulares é a dela.
- Fuso da planilha em `(GMT-03:00) São Paulo` (**Arquivo → Configurações**), senão as datas
  deslocam um dia.
- Abas: `classes`, `alunos`, `chamadas`, `presencas`, `revistasAlunos`, `criterios`, `pontos`,
  `contribuicoes`, `visitantes`, `lancamentosFundo`, `pedidosRevistas`.
- Faça uma cópia da planilha antes de qualquer reparo. `appscript/Diagnostico.gs` só lê e conta
  problemas; `appscript/Reparo.gs` conserta planilha no desenho antigo (simule antes).

**Publicar uma mudança do script sem colar:** com o `clasp` configurado, o comando
`.\publicar-script.cmd "o que mudou"` roda os testes, envia o código e atualiza a implantação sem
mudar a URL. Preparação em [`docs/PUBLICAR-SCRIPT.md`](docs/PUBLICAR-SCRIPT.md).

---

## Backup local

Tela **Início → Mais → Backup**:

- **Exportar** gera um `.json` com **todas** as tabelas.
- **Restaurar** lê um `.json` e **substitui** os dados atuais (pede confirmação).
- O app guarda cópias automáticas diárias (as últimas 14) e **nunca** apaga o banco sozinho.

O arquivo inclui a identidade de sincronização de cada registro (`uid` e `updatedAt`), o que
permite restaurar num aparelho com nuvem sem duplicar a planilha. O app recusa arquivo de versão
mais nova que a que entende e recusa um despejo da sincronização escolhido por engano.

---

## Para quem for mexer no código

[`CLAUDE.md`](CLAUDE.md) reúne as decisões de projeto e os erros que já custaram caro. Leia antes
de mexer em sincronização, banco ou nas telas de Chamada e Pontuação.
[`docs/ANALISE.md`](docs/ANALISE.md) é o diagnóstico técnico de agosto/2026.

### Compilar

- **JDK 17** e Android Studio recente (o AGP 8.9 pede Meerkat ou mais novo). Internet na primeira
  abertura, para o Gradle baixar as dependências.
- Abra a pasta no Android Studio, ou por linha de comando:

```bash
./gradlew :app:assembleRelease      # APK instalável (assinado com a chave fixa)
./gradlew :app:testDebugUnitTest    # testes do app (144)
node --test "appscript/testes/*.test.js"   # testes do script da planilha (45)
```

Se o Gradle falhar com `Unable to establish loopback connection`, aponte `TMP`/`TEMP` para um
caminho curto (`C:\gtmp`).

Versões: Gradle 8.11.1, AGP 8.9.3, Kotlin 2.1.21, Compose BOM 2024.10.01, Room 2.6.1, KSP
2.1.21-2.0.1. `minSdk` 26 (Android 8.0+).

### GitHub Actions

- **Gerar APK**: roda a cada mudança no app na `master` (ou manualmente em *Run workflow*).
- **Testes**: roda os testes do app e do script em cada PR e na `master`.

### Versão

Uma linha só, em `app/build.gradle.kts`:

```kotlin
val versao = "3.11"
```

O `versionCode` é calculado dela (`3*100 + 11 = 311`) e precisa sempre crescer. **Não o edite à
mão.** Suba a versão a cada APK que for distribuir, senão o Android pode recusar a atualização.

### Assinatura

O release é assinado com uma **chave fixa e pública** que está no repositório
([`app/assinatura/ebd-publica.jks`](app/assinatura/ebd-publica.jks), alias `ebd`). Assim o APK sai
com a mesma assinatura em qualquer computador e no GitHub, e cada versão instala por cima da
anterior.

- **Não troque nem apague essa chave**: trocar obriga a desinstalar o app em todos os celulares.
- O custo da escolha: quem tiver acesso ao código consegue assinar um APK falso com ela.
- Se existir `keystore.properties` (modelo em `keystore.properties.exemplo`) ou os secrets
  `EBD_KEYSTORE_BASE64`, `EBD_STORE_PASSWORD`, `EBD_KEY_ALIAS` e `EBD_KEY_PASSWORD` no GitHub,
  eles têm prioridade sobre a chave fixa. Com parte dos secrets, a compilação para avisando.
- O APK de **debug** (`assembleDebug`) é outro app (`com.ebd.controle.debug`), assinado com a
  chave do computador que o gerou. Serve só para testar.

### Estrutura

```
├── app/src/main/java/com/ebd/controle/
│   ├── MainActivity.kt, EBDApp.kt
│   ├── data/                   # Room, backup, sincronização
│   │   ├── Entities.kt, Daos.kt, FundoEbd.kt, AppDatabase.kt, Repository.kt, Backup.kt
│   │   ├── Faltas.kt, WhatsApp.kt    # regras puras, com testes
│   │   └── network/SyncEngine.kt
│   ├── lembrete/               # aviso de domingo às 10h20
│   └── ui/
│       ├── *ViewModel(s).kt    # um arquivo por tela
│       ├── theme/Theme.kt      # cores e tipografia
│       ├── components/         # peças reutilizáveis
│       ├── nav/Navigation.kt   # barra inferior e rotas
│       └── screens/            # 12 telas
├── app/assinatura/             # chave fixa de assinatura
├── appscript/                  # backend da planilha (Code.gs, Diagnostico.gs, Reparo.gs, testes/)
├── docs/                       # ANALISE.md, PUBLICAR-SCRIPT.md, marca/
├── publicar-script.cmd / .ps1  # publica o script da planilha por comando
└── CLAUDE.md                   # decisões de projeto e armadilhas
```

**Banco (Room):** versão **12**, com migração por versão, sem nunca apagar dados. Instalação
limpa não roda migração: o que precisa existir num banco novo (como os critérios de pontuação
padrão) vai no `onCreate`.

---

## Identidade visual

Verde-floresta (`#0F352B`) e sálvia (`#D9E4DC` no claro, `#A9C98A` no escuro) sobre papel
(`#F6F2EA`) e preto quente (`#1A1615`). Manchetes em **Playfair Display**; corpo e dados em
**Geist**, embarcadas no APK. Guia da marca e ícone em [`docs/marca/`](docs/marca/GUIA.md).

## Créditos

- **Geist** — Vercel, sob a SIL Open Font License 1.1.
- **Playfair Display** — Claus Eggers Sørensen, sob a SIL Open Font License 1.1.
- Ícones no estilo Material Symbols (Google), sob a Apache License 2.0.
