'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { carregarScript } = require('./planilha-falsa');

/** Carrega o Code.gs e também o Diagnostico.gs no mesmo contexto, como no projeto real. */
function carregar() {
  const r = carregarScript();
  vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'Diagnostico.gs'), 'utf8'), r.ctx, { filename: 'Diagnostico.gs' });
  r.ctx.Logger = { log() {} };
  return r;
}

const aluno = (extras = {}) => JSON.stringify(Object.assign({
  uid: 'a1', classeUid: 'c1', nome: 'Pessoa Teste', telefone: '000', cargo: '', ativo: 1, especial: 0,
  professor: 0, updatedAt: 100, deleted: 0, dataNascimento: null,
}, extras));

test('planilha saudável: títulos ok e nenhum alerta', () => {
  const { ctx } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}, ${aluno({ uid: 'a2', dataNascimento: -600000000000 })}])`, ctx);
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.match(texto, /\[alunos\]\n  títulos: ok \(11 colunas\)/);
  assert.match(texto, /linhas: 2 \(excluídas: 0, sem uid: 0, uid repetido: 0\)/);
  assert.match(texto, /"dataNascimento": vazias 1, anteriores a 1970 1, com texto 0/);
  assert.doesNotMatch(texto, /ATENÇÃO|FORA DO LUGAR/);
});

test('o relatório nunca contém nome, telefone nem a data em si', () => {
  const { ctx } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno({ nome: 'Fulano Secreto', telefone: '99999-0000' })}])`, ctx);
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.doesNotMatch(texto, /Fulano|Secreto|99999/);
});

test('coluna inserida no lugar errado é apontada com os títulos esperados', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}])`, ctx);
  // Simula a coluna "Professor" que faltou: o título e o dado na posição 9 viram "Atualizado em".
  abas.alunos.linhas.forEach((l) => l.splice(8, 1));
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.match(texto, /TÍTULOS FORA DO LUGAR/);
  assert.match(texto, /coluna 9: esperava "Professor", achei "Atualizado em"/);
});

test('data lida numa coluna que não é de data é denunciada (corrupção do "Especial")', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}])`, ctx);
  const iEspecial = vm.runInContext(`SCHEMA.alunos.campos.indexOf('especial')`, ctx);
  abas.alunos.linhas[1][iEspecial] = vm.runInContext('new Date(0)', ctx);
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.match(texto, /ATENÇÃO "especial": 1 célula\(s\) lidas como DATA/);
});

test('valor fora de 0 e 1, uid repetido e aba ausente são relatados', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}, ${aluno({ uid: 'a2' })}])`, ctx);
  const iAtivo = vm.runInContext(`SCHEMA.alunos.campos.indexOf('ativo')`, ctx);
  abas.alunos.linhas[1][iAtivo] = 7;
  abas.alunos.linhas[2][0] = 'a1';           // repete o uid da primeira linha
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.match(texto, /ATENÇÃO "ativo": 1 valor\(es\) diferentes de 0 e 1/);
  assert.match(texto, /uid repetido: 1/);
  assert.match(texto, /\[chamadas\]\n  ABA AUSENTE/);
});

test('dados deslocados com título correto são contados (o caso real da planilha)', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}, ${aluno({ uid: 'a2' })}])`, ctx);
  // Título correto, mas a primeira linha de dados no desenho antigo, sem a coluna Professor.
  abas.alunos.linhas[1].splice(8, 1);
  abas.alunos.linhas[1][10] = 'CLASSE TESTE';   // o nome da classe cai sob o título "Excluído"
  const texto = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.match(texto, /títulos: ok/);
  assert.match(texto, /LINHAS COM COLUNAS DESLOCADAS: 1 de 2/);
});

test('planilha saudável não acusa linhas deslocadas', () => {
  const { ctx } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}])`, ctx);
  assert.doesNotMatch(vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx), /DESLOCADAS/);
});

test('o diagnóstico não altera a planilha', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`upsertAba_('alunos', [${aluno()}])`, ctx);
  const antes = JSON.stringify(abas.alunos.linhas);
  vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.equal(JSON.stringify(abas.alunos.linhas), antes);
});
