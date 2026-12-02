'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const { carregarScript } = require('./planilha-falsa');

/** Grava um aluno pelo mesmo caminho do app (upsertAba_) e lê de volta (lerAba_). */
function idaEVolta(dataNascimento, extras = {}) {
  const { ctx } = carregarScript();
  vm.runInContext(`
    upsertAba_('alunos', [Object.assign({
      uid: 'a1', classeUid: 'c1', nome: 'Pessoa Teste', telefone: '', cargo: '',
      ativo: 1, especial: 0, professor: 0, updatedAt: 100, deleted: 0
    }, ${JSON.stringify({ dataNascimento, ...extras })})]);
  `, ctx);
  return vm.runInContext(`lerAba_('alunos')[0]`, ctx);
}

const ANO = (a, m = 0, d = 1) => new Date(a, m, d).getTime(); // meia-noite local, como o app envia

test('data de nascimento de hoje em diante do epoch faz ida e volta', () => {
  const v = ANO(1985, 5, 20);
  assert.equal(idaEVolta(v).dataNascimento, v);
});

test('nascimento ANTES de 1970 faz ida e volta (era apagado: n > 0)', () => {
  const v = ANO(1950, 2, 15);
  assert.ok(v < 0, 'o teste só vale se o valor for negativo');
  assert.equal(idaEVolta(v).dataNascimento, v);
});

test('nascimento no dia 1/1/1970 não é confundido com vazio', () => {
  const v = ANO(1970, 0, 2);
  assert.equal(idaEVolta(v).dataNascimento, v);
});

test('nascimento nulo ou ausente continua vazio', () => {
  assert.equal(idaEVolta(null).dataNascimento, '');
  assert.equal(idaEVolta(undefined).dataNascimento, '');
});

test('zero significa "sem data", como no app', () => {
  assert.equal(idaEVolta(0).dataNascimento, '');
});

test('valor que não é número vira vazio, sem derrubar a gravação', () => {
  assert.equal(idaEVolta('lixo').dataNascimento, '');
});

test('data de antes de 1900 é tratada como inválida', () => {
  assert.equal(idaEVolta(ANO(1850)).dataNascimento, '');
});

test('os outros campos da linha não são afetados', () => {
  const r = idaEVolta(ANO(1950), { telefone: '000', ativo: 1 });
  assert.equal(r.nome, 'Pessoa Teste');
  assert.equal(r.telefone, '000');
  assert.equal(r.updatedAt, 100);
});

test('data de chamada (outra coluna de data) segue funcionando', () => {
  const { ctx } = carregarScript();
  const d = ANO(2026, 10, 29);
  vm.runInContext(`upsertAba_('chamadas', [{uid:'h1', classeUid:'c1', data:${d}, licao:1, oferta:2.5, visitantes:0, updatedAt:100, deleted:0}])`, ctx);
  assert.equal(vm.runInContext(`lerAba_('chamadas')[0].data`, ctx), d);
});
