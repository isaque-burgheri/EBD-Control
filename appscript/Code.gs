/**
 * EBD Controle — Backend de sincronização (Google Apps Script)
 * --------------------------------------------------------------
 * Uma aba por "tabela". Sincronização por 'uid' com regra
 * "última alteração vence" (updatedAt). Exclusões viram deleted = 1.
 *
 * Abas: classes, alunos, chamadas, presencas, revistasAlunos,
 *       criterios, pontos, visitantes, contribuicoes, lancamentosFundo, pedidosRevistas.
 *
 * doGet:
 *   - devolve TODAS as tabelas. A URL /exec é secreta.
 *
 * PARA APLICAR MUDANÇAS (siga nesta ordem):
 * 0) Faça uma cópia da planilha (Arquivo -> Fazer uma cópia). Rede de segurança.
 * 1) Cole este código no editor e salve.
 * 2) Implantar -> Gerenciar implantações -> Editar (lápis) em CADA implantação ativa ->
 *    Versão "Nova versão" -> Implantar. A URL /exec continua a mesma; não mexer no app.
 *    Uma implantação esquecida numa versão antiga continua escrevendo no desenho antigo.
 * 3) Rode DIAGNOSTICAR_PLANILHA (Diagnostico.gs): só lê e confere se títulos e dados batem.
 *
 * As antigas MIGRAR_PARA_Vn e RESETAR_E_CONFIGURAR foram REMOVIDAS: reescreviam títulos sem
 * mover os dados e apagavam abas inteiras sem confirmar. Se um dia o esquema mudar, a
 * migração deve ser escrita junto, testada em appscript/testes/ e ensaiada numa cópia.
 *
 * A cada requisição o script confere se os títulos de cada aba estão nas posições esperadas.
 * Se não estiverem, RECUSA a requisição com uma mensagem: o app lê e grava por posição de
 * coluna, e seguir adiante desalinharia carimbos e exclusões em silêncio.
 *
 * ---------------------------------------------------------------------------
 * MUDANÇAS DA V2 (correções de perda de dados) — ver docs/ANALISE.md
 *
 * 1. `updatedAt` deixou de ser célula de DATA e passou a ser NÚMERO puro.
 *    Como célula de data, o valor virava um serial decimal do Sheets e perdia
 *    precisão de milissegundos no ida-e-volta. Como o app só aceita registro
 *    remoto quando `remoto > local` (estritamente), um timestamp que voltava
 *    arredondado para baixo fazia o app **descartar a atualização** — e em
 *    seguida reenviar a própria versão antiga por cima da planilha.
 *    Esse é o motivo de dado editado num celular "sumir" ou voltar atrás.
 *
 * 2. `incoming >= atual` virou `incoming > atual`, igualando o critério do app.
 *    Com `>=`, empate de timestamp era resolvido a favor de quem sincronizou
 *    por último — mesmo que essa versão fosse a mais pobre. O app usa `>`.
 *    Dois critérios diferentes para a mesma regra nunca convergem.
 *
 * 3. `financeiro`, `revistasPrecos` e `revistasEntregas` saíram do esquema, e
 *    `revistasAlunos` entrou no lugar — só "tem revista" e "pagou" por trimestre.
 *    A coluna `dizimos` de `chamadas` também saiu: o app não gerencia dízimo.
 *    As abas que saíram são renomeadas, não apagadas.
 * ---------------------------------------------------------------------------
 */

/* ===================== ESQUEMA DAS ABAS ===================== */
/**
 * `datas` lista SOMENTE campos que representam uma data para o usuário ler.
 * `updatedAt` ficou deliberadamente de fora: é um carimbo de precisão em
 * milissegundos e precisa continuar número. Ver MUDANÇAS DA V2, item 1.
 */
var SCHEMA = {
  classes: {
    campos:  ['uid','nome','faixaEtaria','professores','updatedAt','deleted'],
    titulos: ['ID','Nome da Classe','Faixa Etária','Professores','Atualizado em','Excluído'],
    datas:   {},
    apoio:   []
  },
  alunos: {
    campos:  ['uid','classeUid','nome','dataNascimento','telefone','cargo','ativo','especial','professor','updatedAt','deleted'],
    titulos: ['ID','ID da Classe','Nome','Data de Nascimento','Telefone','Cargo','Ativo','Especial','Professor','Atualizado em','Excluído'],
    datas:   { dataNascimento: true },
    apoio:   [
      { titulo: 'Classe', lookupCol: 'classeUid', lookupAba: 'classes', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  chamadas: {
    campos:  ['uid','classeUid','data','licao','oferta','visitantes','updatedAt','deleted'],
    titulos: ['ID','ID da Classe','Data da Aula','Lição','Oferta (R$)','Visitantes','Atualizado em','Excluído'],
    datas:   { data: true },
    apoio:   [
      { titulo: 'Classe', lookupCol: 'classeUid', lookupAba: 'classes', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  presencas: {
    campos:  ['uid','chamadaUid','alunoUid','presente','biblia','revista','updatedAt','deleted'],
    titulos: ['ID','ID da Chamada','ID do Aluno','Presente','Bíblia','Revista','Atualizado em','Excluído'],
    datas:   {},
    apoio:   [
      { titulo: 'Aluno', lookupCol: 'alunoUid', lookupAba: 'alunos', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  revistasAlunos: {
    campos:  ['uid','alunoUid','ano','trimestre','temRevista','pago','updatedAt','deleted'],
    titulos: ['ID','ID do Aluno','Ano','Trimestre','Tem Revista','Pago','Atualizado em','Excluído'],
    datas:   {},
    apoio:   [
      { titulo: 'Aluno', lookupCol: 'alunoUid', lookupAba: 'alunos', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  criterios: {
    campos:  ['uid','nome','pontos','grupo','porQuantidade','ordem','ativo','updatedAt','deleted'],
    titulos: ['ID','Nome','Pontos','Grupo','Por Quantidade','Ordem','Ativo','Atualizado em','Excluído'],
    datas:   {},
    apoio:   []
  },
  pontos: {
    campos:  ['uid','alunoUid','criterioUid','data','pontos','quantidade','updatedAt','deleted'],
    titulos: ['ID','ID do Aluno','ID do Critério','Data','Pontos','Quantidade','Atualizado em','Excluído'],
    datas:   { data: true },
    apoio:   [
      { titulo: 'Aluno',    lookupCol: 'alunoUid',    lookupAba: 'alunos',    lookupChave: 'uid', lookupValor: 'nome' },
      { titulo: 'Critério', lookupCol: 'criterioUid', lookupAba: 'criterios', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  contribuicoes: {
    campos:  ['uid','alunoUid','ano','mes','valor','forma','data','observacao','updatedAt','deleted'],
    titulos: ['ID','ID do Aluno','Ano','Mês','Valor (R$)','Forma','Data da Entrega','Observação','Atualizado em','Excluído'],
    datas:   { data: true },
    apoio:   [
      { titulo: 'Professor', lookupCol: 'alunoUid', lookupAba: 'alunos', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  visitantes: {
    campos:  ['uid','nome','telefone','data','classeUid','observacao','convertido','updatedAt','deleted'],
    titulos: ['ID','Nome','Telefone','Data da Visita','ID da Classe','Observação','Convertido','Atualizado em','Excluído'],
    datas:   { data: true },
    apoio:   [
      { titulo: 'Classe', lookupCol: 'classeUid', lookupAba: 'classes', lookupChave: 'uid', lookupValor: 'nome' }
    ]
  },
  // Nova aba, adicionada ao final para não alterar a posição das colunas existentes.
  lancamentosFundo: {
    campos:  ['uid','tipo','categoria','descricao','valorCentavos','dataCompetencia','dataLancamento','forma','origem','observacao','updatedAt','deleted'],
    titulos: ['ID','Tipo','Categoria','Descrição','Valor (centavos)','Data de competência','Data do lançamento','Forma','Origem','Observação','Atualizado em','Excluído'],
    datas:   { dataCompetencia: true, dataLancamento: true },
    apoio:   []
  },
  pedidosRevistas: {
    campos:  ['uid','ano','trimestre','faixaEtaria','quantidade','valorUnitarioCentavos','fornecedor','status','dataPedido','dataRecebimento','observacao','updatedAt','deleted'],
    titulos: ['ID','Ano','Trimestre','Faixa etária','Quantidade','Valor unitário (centavos)','Fornecedor','Status','Data do pedido','Data do recebimento','Observação','Atualizado em','Excluído'],
    datas:   { dataPedido: true, dataRecebimento: true },
    apoio:   []
  }
};

var FORMATO_SO_DATA = 'dd/mm/yyyy';
var FORMATO_CARIMBO = '0';         // updatedAt: inteiro cru, sem separador de milhar
var FORMATO_TEXTO   = 'General';   // o resto: sem formatação, para 0/1 continuar 0/1

/* ===================== ENDPOINTS ===================== */

function doGet() {
  try {
    verificarCabecalhos_();
    // Devolve tudo, para o app.
    return json_(lerTudo_());
  } catch (err) {
    return json_({ ok: false, erro: String(err && err.message ? err.message : err) });
  }
}

function doPost(e) {
  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(30000);
  } catch (errLock) {
    // Outra sincronização (ou um reparo) está gravando. O app mostra esta mensagem e tenta de novo.
    return json_({ ok: false, erro: 'A planilha está ocupada com outra sincronização. Tente de novo em instantes.' });
  }
  try {
    CACHE_LOOKUP_ = {}; // zera cache de lookups para esta execução
    verificarCabecalhos_();
    var body = JSON.parse(e.postData.contents);
    Object.keys(SCHEMA).forEach(function (name) {
      if (body && Array.isArray(body[name])) upsertAba_(name, body[name]);
    });
    return json_({ ok: true, dados: lerTudo_() });
  } catch (err) {
    return json_({ ok: false, erro: String(err && err.message ? err.message : err) });
  } finally {
    lock.releaseLock();
  }
}

/** Compara títulos sem se importar com espaço sobrando, caixa ou acento decomposto. */
function normalizarTitulo_(t) {
  var s = String(t === undefined || t === null ? '' : t).replace(/\s+/g, ' ').trim().toLowerCase();
  return s.normalize ? s.normalize('NFC') : s;
}

/**
 * Confere, ANTES de ler ou gravar, se os títulos de cada aba existente estão onde o app espera.
 * Lança um erro em português, que o app mostra, sem tocar em nada.
 */
function verificarCabecalhos_() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var problemas = [];
  Object.keys(SCHEMA).forEach(function (name) {
    var sh = ss.getSheetByName(name);
    if (!sh || sh.getLastRow() < 1) return;               // aba nova: o script cria o cabeçalho
    var def = SCHEMA[name];
    var cab = sh.getRange(1, 1, 1, def.titulos.length).getValues()[0];
    for (var i = 0; i < def.titulos.length; i++) {
      if (normalizarTitulo_(cab[i]) !== normalizarTitulo_(def.titulos[i])) {
        problemas.push('aba "' + name + '", coluna ' + (i + 1) + ': esperava "' + def.titulos[i] + '"');
        break;
      }
    }
  });
  if (problemas.length) {
    throw new Error('Planilha com colunas fora do lugar (' + problemas.join('; ') + '). Nada foi lido nem gravado. Avise quem cuida do sistema.');
  }
}

/* ===================== LEITURA ===================== */

function lerTudo_() {
  var out = {};
  Object.keys(SCHEMA).forEach(function (name) { out[name] = lerAba_(name); });
  return out;
}

function lerAba_(name) {
  var sh = aba_(name);
  var cols = SCHEMA[name].campos;
  var lastRow = sh.getLastRow();
  if (lastRow < 2) return [];

  var valores = sh.getRange(2, 1, lastRow - 1, cols.length).getValues();
  var out = [];
  valores.forEach(function (r) {
    if (r[0] === '' || r[0] == null) return;
    var o = {};
    cols.forEach(function (c, i) {
      var v = r[i];
      // Linhas gravadas pela v1 ainda trazem updatedAt como Date; converte na leitura
      // para que a migração possa ser feita sem parar a sincronização.
      if (v instanceof Date) v = v.getTime();
      o[c] = v;
    });
    out.push(o);
  });
  return out;
}

/* ===================== GRAVAÇÃO ===================== */

function upsertAba_(name, registros) {
  var sh = aba_(name);
  var def = SCHEMA[name];
  var cols = def.campos;
  var idxUpd = cols.indexOf('updatedAt');
  var lastRow = sh.getLastRow();

  // 1) Lê a aba inteira UMA vez para a memória.
  var matriz = [];
  var mapa = {}; // uid -> índice na matriz
  if (lastRow >= 2) {
    matriz = sh.getRange(2, 1, lastRow - 1, cols.length).getValues();
    matriz.forEach(function (r, i) {
      if (r[0]) mapa[r[0]] = i;
    });
  }

  // 2) Aplica todos os registros recebidos em memória (sem tocar na planilha).
  var mudou = false;
  registros.forEach(function (reg) {
    if (!reg.uid) return;
    var linhaArr = cols.map(function (c) {
      var v = reg[c];
      if (v === undefined || v === null) return '';
      if (typeof v === 'boolean') return v ? 1 : 0;
      if (def.datas.hasOwnProperty(c)) return paraCelulaData_(v);
      return v;
    });
    var incoming = Number(reg.updatedAt) || 0;
    if (mapa.hasOwnProperty(reg.uid)) {
      var idx = mapa[reg.uid];
      var atualU = matriz[idx][idxUpd];
      if (atualU instanceof Date) atualU = atualU.getTime();
      // Estritamente maior, igual ao critério do app. Ver MUDANÇAS DA V2, item 2.
      if (incoming > (Number(atualU) || 0)) {
        // Campo AUSENTE no que o aparelho mandou (aparelho em versão antiga, por exemplo) é
        // falta de informação, não "apague isto": a célula que já está na planilha é mantida.
        // Valor nulo explícito continua esvaziando a célula de propósito.
        cols.forEach(function (c, k) {
          if (reg[c] === undefined) linhaArr[k] = matriz[idx][k];
        });
        matriz[idx] = linhaArr; mudou = true;
      }
    } else {
      mapa[reg.uid] = matriz.length;
      matriz.push(linhaArr);
      mudou = true;
    }
  });

  // 3) Se nada mudou, não escreve nem reprocessa apoio/formatos (economia enorme).
  if (!mudou) return;

  // 4) Grava a matriz inteira de uma só vez.
  if (matriz.length) {
    sh.getRange(2, 1, matriz.length, cols.length).setValues(matriz);
  }

  // Invalida o cache de lookups desta aba (os nomes podem ter mudado).
  if (CACHE_LOOKUP_) {
    Object.keys(CACHE_LOOKUP_).forEach(function (k) {
      if (k.indexOf(name + '|') === 0) delete CACHE_LOOKUP_[k];
    });
  }

  aplicarFormatoData_(sh, name);
  preencherApoio_(sh, name);
}

/* ===================== DATAS ===================== */

/** 1900-01-01 em ms: antes disso o Sheets não representa a data de forma confiável. */
var DATA_MINIMA_ = -2208988800000;

/**
 * Milissegundos (como o app envia) -> o que vai na célula de data: um Date, ou '' se não há data.
 *
 * Aceita valores NEGATIVOS: quem nasceu antes de 1970 tem a data em ms abaixo de zero, e o teste
 * antigo `n > 0` a apagava da planilha. Só são "sem data": vazio, zero (como no app), texto que
 * não é número e datas anteriores a 1900.
 */
function paraCelulaData_(v) {
  if (v === '' || v === null || v === undefined) return '';
  var n = Number(v);
  if (!isFinite(n) || n === 0 || n < DATA_MINIMA_) return '';
  return new Date(n);
}

/* ===================== ABA + CABEÇALHO ===================== */

function aba_(name) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var sh = ss.getSheetByName(name);
  if (!sh) sh = ss.insertSheet(name);
  if (sh.getLastRow() === 0) escreverCabecalho_(sh, name);
  return sh;
}

function escreverCabecalho_(sh, name) {
  var def = SCHEMA[name];
  var titulos = def.titulos.slice();
  (def.apoio || []).forEach(function (a) { titulos.push(a.titulo); });

  sh.getRange(1, 1, 1, titulos.length).setValues([titulos]);
  sh.getRange(1, 1, 1, titulos.length)
    .setFontWeight('bold')
    .setBackground('#1e6b41')
    .setFontColor('#ffffff');
  sh.setFrozenRows(1);
}

/* ===================== FORMATO DE DATA ===================== */

/**
 * Formata as colunas — e, tão importante quanto, DESformata as que não são data.
 *
 * Uma coluna formatada como data faz o `getValues()` devolver um objeto Date mesmo
 * quando a célula guarda 0 ou 1. Foi o que aconteceu com `especial`: ela herdou a
 * formatação de data de quando o esquema mudou e as colunas se deslocaram, e desde
 * então o app recebia um carimbo de 1899 no lugar do booleano — a marcação de aluno
 * especial simplesmente não voltava da nuvem.
 *
 * Por isso o padrão é reposto em TODA coluna a cada gravação: formatação errada aqui
 * não é cosmética, é corrupção de tipo.
 */
function aplicarFormatoData_(sh, name) {
  var def = SCHEMA[name];
  var lastRow = sh.getLastRow();
  if (lastRow < 2) return;

  var nLinhas = lastRow - 1;
  sh.getRange(2, 1, nLinhas, def.campos.length).setNumberFormat(FORMATO_TEXTO);

  Object.keys(def.datas).forEach(function (campo) {
    var col = def.campos.indexOf(campo) + 1;
    if (col < 1) return;
    sh.getRange(2, col, nLinhas, 1).setNumberFormat(FORMATO_SO_DATA);
  });

  var colUpd = def.campos.indexOf('updatedAt') + 1;
  if (colUpd > 0) sh.getRange(2, colUpd, nLinhas, 1).setNumberFormat(FORMATO_CARIMBO);
}

/* ===================== COLUNAS DE APOIO (lookup por VALOR) ===================== */

/**
 * Monta um mapa { chave -> valor } lendo a aba de destino.
 * Ex.: mapaLookup_('classes', 'uid', 'nome') => { "<uid-da-classe>": "JOVENS", ... }
 */
function mapaLookup_(abaNome, campoChave, campoValor) {
  // Cache por execução: evita reler a mesma aba de lookup várias vezes
  // (ex.: 'alunos' é consultada por presencas, revistasEntregas e pontos).
  var chaveCache = abaNome + '|' + campoChave + '|' + campoValor;
  if (!CACHE_LOOKUP_) CACHE_LOOKUP_ = {};
  if (CACHE_LOOKUP_.hasOwnProperty(chaveCache)) return CACHE_LOOKUP_[chaveCache];

  var sh = aba_(abaNome);
  var cols = SCHEMA[abaNome].campos;
  var iChave = cols.indexOf(campoChave);
  var iValor = cols.indexOf(campoValor);
  var mapa = {};
  if (iChave < 0 || iValor < 0) { CACHE_LOOKUP_[chaveCache] = mapa; return mapa; }

  var lastRow = sh.getLastRow();
  if (lastRow < 2) { CACHE_LOOKUP_[chaveCache] = mapa; return mapa; }

  var valores = sh.getRange(2, 1, lastRow - 1, cols.length).getValues();
  valores.forEach(function (r) {
    var k = r[iChave];
    if (k === '' || k == null) return;
    mapa[k] = r[iValor];
  });
  CACHE_LOOKUP_[chaveCache] = mapa;
  return mapa;
}
var CACHE_LOOKUP_ = null;

/**
 * Preenche cada coluna de apoio ("Classe" / "Aluno" / "Critério") com TEXTO
 * resolvido em JavaScript — nada de fórmula. Assim o problema de vírgula x
 * ponto-e-vírgula (#ERROR!) deixa de existir, e a correção não "volta" na
 * próxima sincronização. Os nomes são recalculados a cada gravação, então
 * continuam sempre atualizados.
 */
function preencherApoio_(sh, name) {
  var def = SCHEMA[name];
  if (!def.apoio || !def.apoio.length) return;

  var base = def.campos.length; // nº de colunas que o app usa nativamente
  var lastRow = sh.getLastRow();

  def.apoio.forEach(function (a, i) {
    var colApoio = base + i + 1;
    var iChaveLocal = def.campos.indexOf(a.lookupCol);

    // Sempre limpa a coluna de apoio: remove fórmulas antigas (inclusive as que
    // davam #ERROR!) e qualquer valor velho.
    if (lastRow >= 2) {
      sh.getRange(2, colApoio, lastRow - 1, 1).clearContent();
    }
    if (lastRow < 2 || iChaveLocal < 0) return;

    // Mapa chave -> nome, lido da aba de destino (ex.: uid da classe -> nome).
    var mapa = mapaLookup_(a.lookupAba, a.lookupChave, a.lookupValor);

    // Lê a coluna-chave local e resolve cada nome.
    var chaves = sh.getRange(2, iChaveLocal + 1, lastRow - 1, 1).getValues();
    var saida = chaves.map(function (r) {
      var k = r[0];
      if (k === '' || k == null) return [''];
      var v = mapa[k];
      return [v == null ? '' : v];
    });

    sh.getRange(2, colApoio, saida.length, 1).setValues(saida);
  });
}

/* ===================== UTIL ===================== */

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
