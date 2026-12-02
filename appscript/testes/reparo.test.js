'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { carregarScript } = require('./planilha-falsa');

function carregar() {
  const r = carregarScript();
  for (const arq of ['Reparo.gs']) {
    vm.runInContext(fs.readFileSync(path.join(__dirname, '..', arq), 'utf8'), r.ctx, { filename: arq });
  }
  r.ctx.Logger = { log() {} };
  // O Code.gs depende destes dois na gravação.
  return r;
}

const data = (ctx, ms) => vm.runInContext(`new Date(${ms})`, ctx);
const T1 = 1782250776135, T2 = 1782250776170;

/** Aba "alunos" com o título NOVO e linhas no desenho ANTIGO (sem a coluna Professor). */
function prepararAlunos(ctx, abas, linhasAntigas) {
  vm.runInContext(`aba_('alunos')`, ctx);                 // cria a aba com o cabeçalho certo
  abas.alunos.linhas.length = 1;
  // desenho antigo: uid, classe, nome, nasc, tel, cargo, ativo, especial, updatedAt, deleted, apoio, apoio
  linhasAntigas.forEach((l) => abas.alunos.linhas.push(l));
}

const alunoAntigo = (uid, ctx, extras = {}) => [uid, 'c1', 'Pessoa ' + uid, extras.nasc ?? '', '000', '', 1, 0, T1, extras.deleted ?? 0, 'CLASSE', 'CLASSE'];

test('SIMULAR conta as linhas e NÃO altera a planilha', () => {
  const { ctx, abas } = carregar();
  prepararAlunos(ctx, abas, [alunoAntigo('a1'), alunoAntigo('a2')]);
  const antes = JSON.stringify(abas.alunos.linhas);
  const texto = vm.runInContext('SIMULAR_REPARO_PLANILHA()', ctx);
  assert.match(texto, /\[alunos\][\s\S]*desenho ANTIGO \(serão reorganizadas\): 2/);
  assert.equal(JSON.stringify(abas.alunos.linhas), antes);
  assert.ok(!abas['alunos (antes do reparo)'], 'a simulação não pode criar cópia');
});

test('alunos: reorganiza para o desenho novo sem perder nem trocar nenhum valor', () => {
  const { ctx, abas } = carregar();
  const nasc = data(ctx, -600000000000);
  prepararAlunos(ctx, abas, [alunoAntigo('a1', ctx, { nasc }), alunoAntigo('a2', ctx, { deleted: 1 })]);
  vm.runInContext('REPARAR_PLANILHA()', ctx);

  const lidos = vm.runInContext(`lerAba_('alunos')`, ctx);
  assert.equal(lidos.length, 2);
  const a1 = lidos.find((x) => x.uid === 'a1'), a2 = lidos.find((x) => x.uid === 'a2');
  assert.equal(a1.nome, 'Pessoa a1');
  assert.equal(a1.telefone, '000');
  assert.equal(a1.ativo, 1);
  assert.equal(a1.especial, 0);
  assert.equal(a1.professor, '');              // desconhecido: o app preserva o que já sabe
  assert.equal(a1.updatedAt, T1);              // o carimbo ficou no lugar do carimbo
  assert.equal(a1.deleted, 0);
  assert.equal(a1.dataNascimento, -600000000000); // data antiga atravessa o reparo
  assert.equal(a2.deleted, 1);                 // a exclusão foi para a coluna de exclusão
});

test('alunos: cabeçalho sem títulos sobrando, coluna de apoio no lugar e cópia da aba criada', () => {
  const { ctx, abas } = carregar();
  prepararAlunos(ctx, abas, [alunoAntigo('a1')]);
  abas.alunos.linhas[0][12] = 'Classe';         // título duplicado que sobrou
  vm.runInContext('REPARAR_PLANILHA()', ctx);

  assert.equal(abas.alunos.linhas[0].filter((c) => c !== '' && c !== undefined).length, 12); // 11 + apoio
  assert.ok(abas['alunos (antes do reparo)'], 'cópia criada');
  assert.equal(abas['alunos (antes do reparo)'].linhas[1][2], 'Pessoa a1');
  assert.equal(abas['alunos (antes do reparo)'].linhas[1].length, 12);   // a cópia mantém o desenho antigo
});

test('é seguro rodar de novo: o que já está certo não muda', () => {
  const { ctx, abas } = carregar();
  prepararAlunos(ctx, abas, [alunoAntigo('a1'), alunoAntigo('a2')]);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const depois1 = JSON.stringify(abas.alunos.linhas);
  const texto = vm.runInContext('REPARAR_PLANILHA()', ctx);
  assert.equal(JSON.stringify(abas.alunos.linhas), depois1);
  assert.match(texto, /nada a reparar/);
  assert.equal(Object.keys(abas).filter((n) => n.startsWith('alunos (antes')).length, 1, 'sem cópia nova');
});

test('mistura de linhas novas e antigas: só as antigas mudam', () => {
  const { ctx, abas } = carregar();
  const nova = ['a9', 'c1', 'Pessoa a9', '', '111', '', 1, 0, 1, T2, 0, 'CLASSE'];   // desenho novo
  prepararAlunos(ctx, abas, [alunoAntigo('a1'), nova]);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const lidos = vm.runInContext(`lerAba_('alunos')`, ctx);
  const a9 = lidos.find((x) => x.uid === 'a9');
  assert.equal(a9.professor, 1);               // valor real da linha nova preservado
  assert.equal(a9.updatedAt, T2);
  assert.equal(lidos.find((x) => x.uid === 'a1').updatedAt, T1);
});

test('linha que não se encaixa em nenhum desenho: PARA e não grava nada', () => {
  const { ctx, abas } = carregar();
  const estranha = ['a7', 'c1', 'Pessoa a7', '', '', '', 1, 0, 'x', 'y', 'z', 'w'];
  prepararAlunos(ctx, abas, [alunoAntigo('a1'), estranha]);
  const antes = JSON.stringify(abas.alunos.linhas);
  assert.throws(() => vm.runInContext('REPARAR_PLANILHA()', ctx), /Reparo cancelado, nada foi gravado: 1 linha/);
  assert.equal(JSON.stringify(abas.alunos.linhas), antes);
  assert.ok(!abas['alunos (antes do reparo)']);
});

test('chamadas: tira a coluna Dízimos; valores com dízimo vão para uma aba de arquivo', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  const d = data(ctx, 1782000000000);
  // antigo: uid, classe, data, licao, oferta, DIZIMOS, visitantes, updatedAt, deleted, apoio, apoio
  abas.chamadas.linhas.push(['h1', 'c1', d, 12, 12, '', 1, T1, 0, 'CLASSE', 'CLASSE']);
  abas.chamadas.linhas.push(['h2', 'c1', d, 13, 105, 40, 0, T2, 0, 'CLASSE', 'CLASSE']);
  vm.runInContext('REPARAR_PLANILHA()', ctx);

  const l = vm.runInContext(`lerAba_('chamadas')`, ctx);
  const h1 = l.find((x) => x.uid === 'h1'), h2 = l.find((x) => x.uid === 'h2');
  assert.deepEqual([h1.licao, h1.oferta, h1.visitantes, h1.updatedAt, h1.deleted], [12, 12, 1, T1, 0]);
  assert.deepEqual([h2.licao, h2.oferta, h2.visitantes, h2.updatedAt, h2.deleted], [13, 105, 0, T2, 0]);
  const arq = abas['chamadas (dízimos arquivados)'];
  assert.ok(arq, 'aba de arquivo criada');
  assert.deepEqual(arq.linhas.slice(1), [['h2', 40]]);
  assert.equal(abas.chamadas.linhas[0].filter((c) => c !== '' && c !== undefined).length, 9);  // 8 + apoio
});

test('chamadas sem nenhum dízimo não criam aba de arquivo', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h1', 'c1', data(ctx, 1782000000000), 12, 12, '', 1, T1, 0, 'CLASSE', 'CLASSE']);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  assert.ok(!abas['chamadas (dízimos arquivados)']);
});

test('depois do reparo o diagnóstico não acusa linhas deslocadas', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(require('node:fs').readFileSync(require('node:path').join(__dirname, '..', 'Diagnostico.gs'), 'utf8'), ctx);
  prepararAlunos(ctx, abas, [alunoAntigo('a1'), alunoAntigo('a2')]);
  assert.match(vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx), /LINHAS COM COLUNAS DESLOCADAS: 2 de 2/);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const depois = vm.runInContext('DIAGNOSTICAR_PLANILHA()', ctx);
  assert.doesNotMatch(depois, /DESLOCADAS/);
  assert.match(depois, /\[alunos\]\n  títulos: ok \(11 colunas\)\n  linhas: 2/);
});

test('depois do reparo o app consegue gravar e ler a aba normalmente (doPost/doGet)', () => {
  const { ctx, abas } = carregar();
  prepararAlunos(ctx, abas, [alunoAntigo('a1')]);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  ctx.corpo = JSON.stringify({ alunos: [{ uid: 'a1', classeUid: 'c1', nome: 'Nome Novo', telefone: '000', cargo: '', ativo: 1, especial: 0, professor: 1, updatedAt: T1 + 5, deleted: 0, dataNascimento: null }] });
  const r = JSON.parse(vm.runInContext('doPost({ postData: { contents: corpo } })', ctx).texto);
  assert.equal(r.ok, true);
  const a = r.dados.alunos.find((x) => x.uid === 'a1');
  assert.equal(a.nome, 'Nome Novo');
  assert.equal(a.professor, 1);
});

test('chamada com carimbo 0 (antiga ou nova) é reconhecida, não cancela o reparo', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  const d = data(ctx, 1782000000000);
  abas.chamadas.linhas.push(['h1', 'c1', d, 12, 12, '', 0, 0, 0, 'CLASSE', 'CLASSE']);      // antiga, updatedAt 0
  abas.chamadas.linhas.push(['h2', 'c1', d, 13, 5, 2, 0, 0, 'CLASSE', '']);                 // nova, updatedAt 0
  const texto = vm.runInContext('SIMULAR_REPARO_PLANILHA()', ctx);
  assert.match(texto, /\[chamadas\][\s\S]*ANTIGO[^\n]*: 1/);
  assert.match(texto, /chamadas\][\s\S]*já no desenho novo[^\n]*: 1/);
  assert.match(texto, /não se encaixam em nenhum: 0/);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const l = vm.runInContext(`lerAba_('chamadas')`, ctx);
  assert.equal(JSON.stringify(l.map((x) => [x.uid, x.visitantes, x.updatedAt, x.deleted])), JSON.stringify([['h1', 0, 0, 0], ['h2', 2, 0, 0]]));
});

test('chamadas: linha estranha também faz o reparo parar sem gravar', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h1', 'c1', data(ctx, 1782000000000), 12, 12, '', 1, T1, 0, 'CLASSE', 'CLASSE']);
  abas.chamadas.linhas.push(['h9', 'c1', 'lixo', 1, 1, 'a', 'b', 'c', 'd', 'e', 'f']);
  const antes = JSON.stringify(abas.chamadas.linhas);
  assert.throws(() => vm.runInContext('REPARAR_PLANILHA()', ctx), /Reparo cancelado/);
  assert.equal(JSON.stringify(abas.chamadas.linhas), antes);
});

test('a gravação cobre toda a largura antiga: nenhuma sobra à direita que confunda uma 2ª execução', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h1', 'c1', data(ctx, 1782000000000), 12, 12, '', 1, T1, 0, 'CLASSE', 'CLASSE']);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const linha = abas.chamadas.linhas[1];
  assert.equal(linha[9] === '' || linha[9] === undefined, true, 'a coluna 10 (sobra) precisa estar vazia');
  assert.match(vm.runInContext('SIMULAR_REPARO_PLANILHA()', ctx), /chamadas\][\s\S]*ANTIGO[^\n]*: 0/);
});

test('rodar o reparo de novo não duplica os dízimos arquivados', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h2', 'c1', data(ctx, 1782000000000), 13, 105, 40, 0, T2, 0, 'CLASSE', 'CLASSE']);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  // Simula uma execução interrompida: a aba volta ao desenho antigo e o reparo roda outra vez.
  abas.chamadas.linhas[1] = ['h2', 'c1', data(ctx, 1782000000000), 13, 105, 40, 0, T2, 0, 'CLASSE', 'CLASSE'];
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  assert.deepEqual(abas['chamadas (dízimos arquivados)'].linhas.slice(1), [['h2', 40]]);
});

test('DESCREVER_LINHAS_AMBIGUAS mostra só tipos, nunca valores', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h9', 'c1', 'Texto Secreto', 1, 1, 'a', 'b', 'c', 'd', 'e', 'f']);
  const texto = vm.runInContext('DESCREVER_LINHAS_AMBIGUAS()', ctx);
  assert.match(texto, /\[chamadas\] ambíguas: 1/);
  assert.match(texto, /linhas 2:/);
  assert.match(texto, /texto \| 1 \| 1 \| texto/);
  assert.doesNotMatch(texto, /Secreto|h9/);
});

test('chamada antiga cuja exclusão virou nome de classe (o caso das 5 linhas reais): reconhecida, exclusão assumida 0', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  const d = data(ctx, 1782000000000);
  // uid, classe, data, licao, oferta, dizimos(vazio), visitantes, CARIMBO, NOME DA CLASSE (no lugar da exclusão), apoio
  abas.chamadas.linhas.push(['h5', 'c1', d, 12, 5, '', 1, T1, 'CLASSE', 'CLASSE']);
  abas.chamadas.linhas.push(['h6', 'c1', d, 13, 0, '', 0, T2, 'CLASSE', 'CLASSE']);
  const simulado = vm.runInContext('SIMULAR_REPARO_PLANILHA()', ctx);
  assert.match(simulado, /não se encaixam em nenhum: 0/);
  assert.match(simulado, /sem marca de exclusão legível, tratadas como NÃO excluídas: 2/);
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  const l = vm.runInContext(`lerAba_('chamadas')`, ctx);
  assert.equal(JSON.stringify(l.map((x) => [x.uid, x.licao, x.visitantes, x.updatedAt, x.deleted])),
    JSON.stringify([['h5', 12, 1, T1, 0], ['h6', 13, 0, T2, 0]]));
});

test('uma linha nova (exclusão 0/1 no lugar certo) nunca é confundida com "sem exclusão"', () => {
  const { ctx, abas } = carregar();
  vm.runInContext(`aba_('chamadas')`, ctx);
  abas.chamadas.linhas.length = 1;
  abas.chamadas.linhas.push(['h7', 'c1', data(ctx, 1782000000000), 12, 5, 2, T1, 1, 'CLASSE']);   // nova, excluída
  vm.runInContext('REPARAR_PLANILHA()', ctx);
  assert.equal(vm.runInContext(`lerAba_('chamadas')[0].deleted`, ctx), 1);
});
