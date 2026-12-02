/**
 * EBD Controle — Reparo das abas "alunos" e "chamadas" com os dados no desenho antigo
 * --------------------------------------------------------------
 * Cole como OUTRO arquivo no projeto do Apps Script (ao lado do Code.gs e do Diagnostico.gs:
 * usa o SCHEMA e as funções de lá).
 *
 * Contexto: uma implantação antiga do script continuou gravando as linhas no desenho
 * anterior (alunos sem a coluna "Professor"; chamadas com a coluna "Dízimos"), enquanto os
 * TÍTULOS já estavam no desenho novo. O app lê por posição de coluna, então via o carimbo e a
 * exclusão no lugar errado.
 *
 * Como usar:
 *   1. SIMULAR_REPARO_PLANILHA   -> só lê e conta. Não altera nada.
 *   2. REPARAR_PLANILHA          -> reorganiza as linhas. Antes, guarda uma cópia de cada aba
 *                                   ("alunos (antes do reparo)") e segura as sincronizações.
 *   3. DIAGNOSTICAR_PLANILHA     -> deve mostrar 0 linhas deslocadas.
 *
 * É SEGURO RODAR DE NOVO: linha que já está no desenho novo não é tocada. Linha que não se
 * encaixa em nenhum dos dois desenhos faz o reparo PARAR sem gravar nada.
 *
 * Ele nunca mostra nome, telefone nem data; só contagens.
 */

function SIMULAR_REPARO_PLANILHA() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var partes = ['SIMULAÇÃO DO REPARO — nada foi alterado'];
  ['alunos', 'chamadas'].forEach(function (nome) {
    var r = planejarReparo_(ss, nome);
    partes.push(descreverPlano_(nome, r));
  });
  var texto = partes.join('\n\n');
  Logger.log(texto);
  return texto;
}

function REPARAR_PLANILHA() {
  var lock = LockService.getScriptLock();
  lock.waitLock(60000);                      // segura as sincronizações enquanto grava
  try {
    CACHE_LOOKUP_ = {};
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var planos = {};
    var nomes = ['alunos', 'chamadas'];
    // Primeiro PLANEJA tudo: se algo não se encaixar, para antes de gravar qualquer aba.
    nomes.forEach(function (nome) {
      planos[nome] = planejarReparo_(ss, nome);
      if (planos[nome].ambiguas > 0) {
        throw new Error('Reparo cancelado, nada foi gravado: ' + planos[nome].ambiguas +
          ' linha(s) da aba "' + nome + '" não se encaixam no desenho antigo nem no novo.');
      }
    });
    var partes = ['REPARO'];
    nomes.forEach(function (nome) {
      var p = planos[nome];
      if (p.velhas === 0) { partes.push('[' + nome + ']\n  nada a reparar (' + p.novas + ' linhas já no desenho novo)'); return; }
      aplicarReparo_(ss, nome, p);
      partes.push(descreverPlano_(nome, p) + '\n  GRAVADO. Cópia da aba: "' + p.nomeCopia + '"');
    });
    var texto = partes.join('\n\n');
    Logger.log(texto);
    return texto;
  } finally {
    lock.releaseLock();
  }
}

/* ----------------------- classificação das linhas ----------------------- */

function ehCarimbo_(v) {
  if (v instanceof Date) return true;
  if (v === '' || v === null || v === undefined) return false;
  return Number(v) >= 100000000000;                  // ms desde 1970: bem acima de 1e11
}
function ehZeroUm_(v) {
  return !(v instanceof Date) && v !== '' && v !== null && v !== undefined && (Number(v) === 0 || Number(v) === 1);
}
function ehZeroUmOuVazio_(v) { return v === '' || v === null || v === undefined || ehZeroUm_(v); }
function ehCarimboOuZero_(v) { return ehCarimbo_(v) || (v !== '' && v !== null && v !== undefined && !(v instanceof Date) && Number(v) === 0); }

/**
 * Posição do carimbo ('updatedAt') e da exclusão ('deleted') em cada desenho.
 *  alunos   novo: ..., especial(7), professor(8), updatedAt(9), deleted(10)
 *           velho: ..., especial(7),               updatedAt(8), deleted(9)
 *  chamadas novo: ..., oferta(4), visitantes(5), updatedAt(6), deleted(7)
 *           velho: ..., oferta(4), dizimos(5), visitantes(6), updatedAt(7), deleted(8)
 */
function classificarLinha_(nome, r) {
  if (nome === 'alunos') {
    var velho = ehCarimboOuZero_(r[8]) && ehZeroUm_(r[9]) && !ehZeroUm_(r[10]);
    var novo = ehZeroUmOuVazio_(r[8]) && ehCarimboOuZero_(r[9]) && ehZeroUm_(r[10]);
    if (velho && !novo) return 'velha';
    if (novo && !velho) return 'nova';
    return 'ambigua';
  }
  var velhoC = ehCarimbo_(r[7]) && ehZeroUm_(r[8]) && !ehCarimbo_(r[6]);
  var novoC = ehCarimbo_(r[6]) && ehZeroUm_(r[7]);
  if (velhoC && !novoC) return 'velha';
  if (novoC && !velhoC) return 'nova';
  return 'ambigua';
}

/** Desenho antigo -> novo. As células vão para a posição certa; nada é recalculado. */
function converterLinha_(nome, r) {
  if (nome === 'alunos') {
    // insere "Professor" em branco (o app preserva o que já sabe quando a célula está vazia)
    return r.slice(0, 8).concat([''], [r[8], r[9]]);
  }
  // chamadas: tira "Dízimos" (posição 5)
  return r.slice(0, 5).concat([r[6], r[7], r[8]]);
}

function planejarReparo_(ss, nome) {
  var def = SCHEMA[nome];
  var sh = ss.getSheetByName(nome);
  var plano = { velhas: 0, novas: 0, ambiguas: 0, semUid: 0, dizimos: 0, linhas: [], dizimosUids: [], largura: 0, existe: !!sh };
  if (!sh || sh.getLastRow() < 2) return plano;
  var largura = Math.max(sh.getLastColumn(), def.campos.length + (def.apoio ? def.apoio.length : 0) + 2);
  plano.largura = largura;
  var valores = sh.getRange(2, 1, sh.getLastRow() - 1, largura).getValues();
  valores.forEach(function (r) {
    if (r[0] === '' || r[0] === null || r[0] === undefined) { plano.semUid++; plano.linhas.push(null); return; }
    var tipo = classificarLinha_(nome, r);
    if (tipo === 'velha') {
      plano.velhas++;
      if (nome === 'chamadas' && r[5] !== '' && r[5] !== null && r[5] !== undefined && Number(r[5]) !== 0) {
        plano.dizimos++;
        plano.dizimosUids.push([r[0], r[5]]);
      }
      plano.linhas.push(converterLinha_(nome, r));
    } else if (tipo === 'nova') {
      plano.novas++;
      plano.linhas.push(r.slice(0, def.campos.length));
    } else {
      plano.ambiguas++;
      plano.linhas.push(r.slice(0, def.campos.length));
    }
  });
  return plano;
}

function descreverPlano_(nome, p) {
  if (!p.existe) return '[' + nome + ']\n  aba ausente';
  var t = ['[' + nome + ']',
    '  linhas no desenho ANTIGO (serão reorganizadas): ' + p.velhas,
    '  linhas já no desenho novo (não serão tocadas): ' + p.novas,
    '  linhas que não se encaixam em nenhum: ' + p.ambiguas];
  if (p.semUid) t.push('  linhas sem uid (ignoradas): ' + p.semUid);
  if (nome === 'chamadas') t.push('  linhas com valor na coluna Dízimos (iriam para a aba de arquivo): ' + p.dizimos);
  return t.join('\n');
}

/* ----------------------------- gravação ----------------------------- */

function aplicarReparo_(ss, nome, plano) {
  var def = SCHEMA[nome];
  var sh = ss.getSheetByName(nome);
  var larguraNova = def.campos.length;
  var larguraTotal = larguraNova + (def.apoio ? def.apoio.length : 0);

  // 1) Cópia de segurança da aba, antes de qualquer gravação.
  var base = nome + ' (antes do reparo)';
  var nomeCopia = base, n = 2;
  while (ss.getSheetByName(nomeCopia)) nomeCopia = base + ' ' + (n++);
  sh.copyTo(ss).setName(nomeCopia);
  plano.nomeCopia = nomeCopia;

  // 2) Dízimos não vazios vão para uma aba de arquivo, não somem.
  if (plano.dizimosUids.length) {
    var arq = ss.getSheetByName('chamadas (dízimos arquivados)') || ss.insertSheet('chamadas (dízimos arquivados)');
    if (arq.getLastRow() === 0) arq.getRange(1, 1, 1, 2).setValues([['ID da chamada', 'Dízimos (R$)']]);
    arq.getRange(arq.getLastRow() + 1, 1, plano.dizimosUids.length, 2).setValues(plano.dizimosUids);
  }

  // 3) Linhas, na ordem original, sem as linhas sem uid.
  var valores = sh.getRange(2, 1, sh.getLastRow() - 1, plano.largura).getValues();
  var matriz = [];
  valores.forEach(function (r, i) {
    var nova = plano.linhas[i];
    if (nova === null) return;
    matriz.push(nova);
  });
  // limpa TUDO abaixo do cabeçalho (inclusive colunas de apoio antigas e sobras) e regrava
  sh.getRange(2, 1, sh.getLastRow() - 1, sh.getLastColumn()).clearContent();
  sh.getRange(2, 1, matriz.length, larguraNova).setValues(matriz);

  // 4) Cabeçalho certo, sem títulos sobrando à direita; formatos e colunas de apoio.
  sh.getRange(1, 1, 1, Math.max(sh.getLastColumn(), larguraTotal)).clearContent();
  escreverCabecalho_(sh, nome);
  aplicarFormatoData_(sh, nome);
  preencherApoio_(sh, nome);
}
