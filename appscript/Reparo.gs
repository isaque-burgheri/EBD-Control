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
 * Como distinguir os dois desenhos, olhando onde está a marca de exclusão (0 ou 1):
 *  alunos   novo: ..., especial(7), professor(8), updatedAt(9), deleted(10), apoio(11)
 *           velho: ..., especial(7),               updatedAt(8), deleted(9),  apoio(10)
 *  chamadas novo: ..., oferta(4), visitantes(5), updatedAt(6), deleted(7),  apoio(8)
 *           velho: ..., oferta(4), dizimos(5), visitantes(6), updatedAt(7), deleted(8), apoio(9)
 * A coluna de APOIO é texto (nome da classe) ou vazia, nunca 0/1. Então a exclusão estar numa
 * posição ou na outra decide o desenho, sem depender do valor do carimbo (que pode ser 0).
 */
function classificarLinha_(nome, r) {
  var iNovo = nome === 'alunos' ? 10 : 7;        // onde fica a exclusão no desenho novo
  var iVelho = nome === 'alunos' ? 9 : 8;        // e no desenho antigo
  var excluidoNoNovo = ehZeroUm_(r[iNovo]);
  var excluidoNoVelho = ehZeroUm_(r[iVelho]);
  if (nome === 'alunos') {
    if (excluidoNoNovo && ehCarimboOuZero_(r[9])) return 'nova';
    if (excluidoNoVelho && !excluidoNoNovo && ehCarimboOuZero_(r[8])) return 'velha';
    return 'ambigua';
  }
  if (excluidoNoNovo && !excluidoNoVelho && ehCarimboOuZero_(r[6])) return 'nova';
  if (excluidoNoVelho && ehCarimboOuZero_(r[7])) return 'velha';
  // Desenho antigo em que a coluna de exclusão foi SOBRESCRITA pelo nome da classe (a coluna de
  // apoio do script novo cai exatamente nela). O carimbo no lugar antigo prova que não é o novo.
  if (ehCarimbo_(r[7]) && !excluidoNoVelho && !excluidoNoNovo) return 'velha-sem-exclusao';
  return 'ambigua';
}

/** Desenho antigo -> novo. As células vão para a posição certa; nada é recalculado. */
function converterLinha_(nome, r, tipo) {
  if (nome === 'alunos') {
    // insere "Professor" em branco (o app preserva o que já sabe quando a célula está vazia)
    return r.slice(0, 8).concat([''], [r[8], r[9]]);
  }
  // chamadas: tira "Dízimos" (posição 5)
  // Sem marca de exclusão legível: vale "não excluída" (0).
  return r.slice(0, 5).concat([r[6], r[7], tipo === 'velha-sem-exclusao' ? 0 : r[8]]);
}

function planejarReparo_(ss, nome) {
  var def = SCHEMA[nome];
  var sh = ss.getSheetByName(nome);
  var plano = { velhas: 0, novas: 0, ambiguas: 0, semUid: 0, semExclusao: 0, dizimos: 0, linhas: [], brutas: [], dizimosUids: [], largura: 0, existe: !!sh };
  if (!sh || sh.getLastRow() < 2) return plano;
  var largura = Math.max(sh.getLastColumn(), def.campos.length + (def.apoio ? def.apoio.length : 0) + 2);
  plano.largura = largura;
  var valores = sh.getRange(2, 1, sh.getLastRow() - 1, largura).getValues();
  valores.forEach(function (r) {
    plano.brutas.push(r);
    if (r[0] === '' || r[0] === null || r[0] === undefined) { plano.semUid++; plano.linhas.push(null); return; }
    var tipo = classificarLinha_(nome, r);
    if (tipo === 'velha' || tipo === 'velha-sem-exclusao') {
      plano.velhas++;
      if (tipo === 'velha-sem-exclusao') plano.semExclusao++;
      if (nome === 'chamadas' && r[5] !== '' && r[5] !== null && r[5] !== undefined && Number(r[5]) !== 0) {
        plano.dizimos++;
        plano.dizimosUids.push([r[0], r[5]]);
      }
      plano.linhas.push(converterLinha_(nome, r, tipo));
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
  if (p.semExclusao) t.push('  linhas antigas sem marca de exclusão legível, tratadas como NÃO excluídas: ' + p.semExclusao);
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

  // 2) Dízimos não vazios vão para uma aba de arquivo, não somem. Rodar de novo não duplica.
  if (plano.dizimosUids.length) {
    var arq = ss.getSheetByName('chamadas (dízimos arquivados)') || ss.insertSheet('chamadas (dízimos arquivados)');
    if (arq.getLastRow() === 0) arq.getRange(1, 1, 1, 2).setValues([['ID da chamada', 'Dízimos (R$)']]);
    var jaArquivados = {};
    if (arq.getLastRow() >= 2) {
      arq.getRange(2, 1, arq.getLastRow() - 1, 1).getValues().forEach(function (x) { jaArquivados[x[0]] = true; });
    }
    var novos = plano.dizimosUids.filter(function (x) { return !jaArquivados[x[0]]; });
    if (novos.length) arq.getRange(arq.getLastRow() + 1, 1, novos.length, 2).setValues(novos);
  }

  // 3) UMA gravação só, cobrindo toda a largura antiga: as colunas que sobravam à direita são
  //    esvaziadas na mesma operação. Se a execução for interrompida, ou tudo foi gravado ou nada;
  //    nunca fica uma aba vazia nem com sobras que enganem uma segunda execução.
  var largura = plano.largura;
  var matriz = plano.linhas.map(function (nova, i) {
    var linha = nova === null ? plano.brutas[i].slice() : nova.slice();   // sem uid: fica como estava
    while (linha.length < largura) linha.push('');
    return linha.slice(0, largura);
  });
  sh.getRange(2, 1, matriz.length, largura).setValues(matriz);

  // 4) Cabeçalho certo, sem títulos sobrando à direita; formatos e colunas de apoio.
  escreverCabecalho_(sh, nome);
  if (largura > larguraTotal) sh.getRange(1, larguraTotal + 1, 1, largura - larguraTotal).clearContent();
  aplicarFormatoData_(sh, nome);
  preencherApoio_(sh, nome);
}

/**
 * Descreve, linha a linha, o FORMATO das linhas que não se encaixam (só o tipo de cada célula:
 * vazio, data, 0, 1, carimbo, número, texto). Não mostra nenhum valor.
 */
function DESCREVER_LINHAS_AMBIGUAS() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var partes = ['LINHAS AMBÍGUAS — só o tipo de cada célula, sem valores'];
  ['alunos', 'chamadas'].forEach(function (nome) {
    var p = planejarReparo_(ss, nome);
    var achou = 0, formatos = {};
    p.brutas.forEach(function (r, i) {
      if (p.linhas[i] === null) return;
      if (classificarLinha_(nome, r) !== 'ambigua') return;
      achou++;
      var sig = r.slice(0, SCHEMA[nome].campos.length + 3).map(tipoCelula_).join(' | ');
      var f = formatos[sig] || (formatos[sig] = []);
      f.push(i + 2);                                   // número da linha na planilha
    });
    partes.push('[' + nome + '] ambíguas: ' + achou);
    Object.keys(formatos).forEach(function (sig) {
      partes.push('  linhas ' + formatos[sig].join(', ') + ':\n    ' + sig);
    });
  });
  var texto = partes.join('\n');
  Logger.log(texto);
  return texto;
}

function tipoCelula_(v) {
  if (v === '' || v === null || v === undefined) return 'vazio';
  if (v instanceof Date) return 'data';
  if (typeof v === 'number') return v === 0 ? '0' : v === 1 ? '1' : (v >= 100000000000 ? 'carimbo' : 'num');
  return Number(v) === 0 && String(v).trim() !== '' ? '"0"' : (isFinite(Number(v)) && String(v).trim() !== '' ? 'num-texto' : 'texto');
}
