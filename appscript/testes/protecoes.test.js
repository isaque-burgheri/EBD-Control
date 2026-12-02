'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const { carregarScript } = require('./planilha-falsa');

const aluno = (extras = {}) => Object.assign({
  uid: 'a1', classeUid: 'c1', nome: 'Pessoa Teste', telefone: '000', cargo: '', ativo: 1, especial: 0,
  professor: 0, updatedAt: 100, deleted: 0, dataNascimento: null,
}, extras);

/** Chama o doPost real com um corpo JSON e devolve a resposta já interpretada. */
function enviar(ctx, corpo) {
  ctx.corpo = JSON.stringify(corpo);
  const saida = vm.runInContext('doPost({ postData: { contents: corpo } })', ctx);
  return JSON.parse(saida.texto);
}
const baixar = (ctx) => JSON.parse(vm.runInContext('doGet()', ctx).texto);

test('doPost normal grava e devolve os dados', () => {
  const { ctx } = carregarScript();
  const r = enviar(ctx, { alunos: [aluno()] });
  assert.equal(r.ok, true);
  assert.equal(r.dados.alunos.length, 1);
});

test('título fora do lugar: doPost RECUSA e não grava nada', () => {
  const { ctx, abas } = carregarScript();
  enviar(ctx, { alunos: [aluno()] });
  abas.alunos.linhas[0][8] = 'Atualizado em';          // título trocado na posição de "Professor"
  const antes = JSON.stringify(abas.alunos.linhas);
  const r = enviar(ctx, { alunos: [aluno({ uid: 'a2', updatedAt: 999 })] });
  assert.equal(r.ok, false);
  assert.match(r.erro, /aba "alunos", coluna 9/);
  assert.match(r.erro, /Nada foi lido nem gravado/);
  assert.equal(JSON.stringify(abas.alunos.linhas), antes);
});

test('título fora do lugar: doGet também recusa, em vez de entregar dados desalinhados', () => {
  const { ctx, abas } = carregarScript();
  enviar(ctx, { alunos: [aluno()] });
  abas.alunos.linhas[0][3] = 'Outra coisa';
  const r = baixar(ctx);
  assert.equal(r.ok, false);
  assert.match(r.erro, /coluna 4/);
});

test('aba que ainda não existe não bloqueia ninguém', () => {
  const { ctx } = carregarScript();
  assert.equal(baixar(ctx).alunos.length, 0);
});

test('campo AUSENTE no que o aparelho mandou preserva a célula da planilha', () => {
  const { ctx } = carregarScript();
  enviar(ctx, { alunos: [aluno({ professor: 1, dataNascimento: 500000000000 })] });
  // Aparelho em versão antiga: não sabe de "professor" nem manda "dataNascimento".
  const antigo = aluno({ nome: 'Nome Novo', updatedAt: 200 });
  delete antigo.professor; delete antigo.dataNascimento;
  enviar(ctx, { alunos: [antigo] });

  const r = baixar(ctx).alunos[0];
  assert.equal(r.nome, 'Nome Novo');            // o que veio, foi aplicado
  assert.equal(r.professor, 1);                 // o que não veio, foi mantido
  assert.equal(r.dataNascimento, 500000000000);
});

test('valor nulo EXPLÍCITO continua esvaziando a célula (decisão do usuário no aparelho)', () => {
  const { ctx } = carregarScript();
  enviar(ctx, { alunos: [aluno({ dataNascimento: 500000000000 })] });
  enviar(ctx, { alunos: [aluno({ dataNascimento: null, updatedAt: 200 })] });
  assert.equal(baixar(ctx).alunos[0].dataNascimento, '');
});

test('registro mais antigo ou empatado continua sem sobrescrever', () => {
  const { ctx } = carregarScript();
  enviar(ctx, { alunos: [aluno({ nome: 'Original', updatedAt: 200 })] });
  enviar(ctx, { alunos: [aluno({ nome: 'Antigo', updatedAt: 100 })] });
  enviar(ctx, { alunos: [aluno({ nome: 'Empate', updatedAt: 200 })] });
  assert.equal(baixar(ctx).alunos[0].nome, 'Original');
});

test('as migrações e o reset que apagavam dados não existem mais', () => {
  const { ctx } = carregarScript();
  for (const nome of ['RESETAR_E_CONFIGURAR', 'MIGRAR_PARA_V3', 'MIGRAR_PARA_V4']) {
    assert.equal(vm.runInContext(`typeof ${nome}`, ctx), 'undefined', nome);
  }
});

test('o modo ranking, que devolvia a planilha para a internet, não existe mais', () => {
  const { ctx } = carregarScript();
  assert.equal(vm.runInContext('typeof calcularRanking_', ctx), 'undefined');
  ctx.parametros = { parameter: { ranking: '1' } };
  const r = JSON.parse(vm.runInContext('doGet(parametros)', ctx).texto);
  assert.equal(r.linhas, undefined);
});

test('título com espaço sobrando, caixa ou acento decomposto NÃO bloqueia a sincronização', () => {
  const { ctx, abas } = carregarScript();
  enviar(ctx, { alunos: [aluno()] });
  abas.alunos.linhas[0][10] = 'Excluído  ';        // "Excluído" com acento decomposto e espaços
  abas.alunos.linhas[0][1] = 'ID DA CLASSE';
  assert.equal(enviar(ctx, { alunos: [aluno({ uid: 'a2', updatedAt: 300 })] }).ok, true);
});

test('planilha ocupada: devolve mensagem clara em vez de erro cru', () => {
  const { ctx } = carregarScript();
  ctx.LockService = { getScriptLock: () => ({ waitLock() { throw new Error('Timeout'); }, releaseLock() {} }) };
  const r = enviar(ctx, { alunos: [aluno()] });
  assert.equal(r.ok, false);
  assert.match(r.erro, /ocupada/);
});
