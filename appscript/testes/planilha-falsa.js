'use strict';
/*
 * Planilha de mentira, em memória, só com o que o Code.gs usa. Serve para rodar o código
 * REAL do script (upsertAba_, lerAba_, as migrações) sem o Google. Nada aqui fala com a
 * internet, e todos os nomes usados nos testes são fictícios.
 */
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

class AbaFalsa {
  constructor(nome, registro) { this.nome = nome; this.linhas = []; this.formatos = {}; this.registro = registro; }
  getLastRow() { return this.linhas.length; }
  getLastColumn() { return this.linhas.reduce((m, l) => Math.max(m, l.length), 0); }
  getRange(l, c, nl = 1, nc = 1) {
    const aba = this;
    const celula = (i, j) => (aba.linhas[l - 1 + i] || [])[c - 1 + j];
    return {
      getValues() {
        const out = [];
        for (let i = 0; i < nl; i++) {
          const linha = [];
          for (let j = 0; j < nc; j++) { const v = celula(i, j); linha.push(v === undefined ? '' : v); }
          out.push(linha);
        }
        return out;
      },
      setValues(m) {
        for (let i = 0; i < m.length; i++) {
          while (aba.linhas.length <= l - 1 + i) aba.linhas.push([]);
          for (let j = 0; j < m[i].length; j++) aba.linhas[l - 1 + i][c - 1 + j] = m[i][j];
        }
        return this;
      },
      setValue(v) { return this.setValues(Array.from({ length: nl }, () => Array(nc).fill(v))); },
      clearContent() { return this.setValues(Array.from({ length: nl }, () => Array(nc).fill(''))); },
      setNumberFormat(f) { aba.formatos[c + ':' + (c + nc - 1)] = f; return this; },
      getValue() { return this.getValues()[0][0]; },
      setFontWeight() { return this; }, setBackground() { return this; }, setFontColor() { return this; },
    };
  }
  setFrozenRows() {}
  setName(n) { delete this.registro[this.nome]; this.nome = n; this.registro[n] = this; return this; }
  copyTo(ss) { const nova = ss.insertSheet('Cópia de ' + this.nome); nova.linhas = this.linhas.map((l) => l.slice()); return nova; }
  insertColumnBefore() { throw new Error('insertColumnBefore não é usado nos testes'); }
}

/** Carrega appscript/Code.gs num contexto isolado, com uma planilha falsa. */
function carregarScript() {
  const abas = {};
  const planilha = {
    getSheetByName: (n) => abas[n] || null,
    insertSheet: (n) => (abas[n] = new AbaFalsa(n, abas)),
    deleteSheet() {}, toast() {},
  };
  const contexto = {
    SpreadsheetApp: { getActiveSpreadsheet: () => planilha },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    ContentService: { MimeType: { JSON: 'json' }, createTextOutput: (t) => ({ texto: t, setMimeType() { return this; } }) },
    console,
  };
  vm.createContext(contexto);
  const codigo = fs.readFileSync(path.join(__dirname, '..', 'Code.gs'), 'utf8');
  vm.runInContext(codigo, contexto, { filename: 'Code.gs' });
  return { ctx: contexto, abas };
}

module.exports = { carregarScript };
