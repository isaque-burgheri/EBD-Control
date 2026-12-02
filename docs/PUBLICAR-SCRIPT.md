# Publicar o script da planilha sem colar

Depois da preparação (uma vez só), publicar uma mudança do `Code.gs` é um comando:

```powershell
.\publicar-script.ps1 "o que mudou"
```

No Windows use `.\publicar-script.cmd` (o PowerShell deste PC bloqueia `.ps1` soltos). Ele roda os testes do script (e para se algum falhar), envia o código, cria uma versão e atualiza
a implantação que os celulares usam. **A URL não muda.**

## Preparação (uma vez)

1. Instalar o clasp: `npm i -g @google/clasp` (precisa do Node).
2. Ativar a API: abra <https://script.google.com/home/usersettings> e ligue
   **Google Apps Script API**.
3. Entrar: `clasp login` (abre o navegador; escolha a conta dona da planilha e permita).
4. Criar `.clasp.json` na raiz (fica fora do git):
   ```json
   { "scriptId": "ID_DO_PROJETO_DO_SCRIPT", "rootDir": "appscript/.publicar" }
   ```
   O ID está na URL do editor do Apps Script: `.../projects/<ID>/edit`.
5. O `appscript\appsscript.json` (configurações do projeto) já está no repositório. No Google o
   arquivo principal se chama `EBD-Sync`; o publicador monta uma pasta temporária
   (`appscript\.publicar`) com esse nome antes de enviar. Não use `clasp push` direto.
6. Criar `appscript\.implantacao` (fora do git) com uma linha: o ID da implantação em uso
   (`clasp deployments` lista; é o trecho `AKfycb...` da URL `/exec` dos celulares).

`.clasp.json` e `.implantacao` ficam no `.gitignore`: o ID da implantação faz parte da URL
secreta da planilha.
