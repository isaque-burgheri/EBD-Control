/**
 * EBD Controle — Diagnóstico da planilha (SOMENTE LEITURA)
 * --------------------------------------------------------------
 * Cole este arquivo como um SEGUNDO arquivo no mesmo projeto do Apps Script (ao lado do
 * Code.gs: ele usa o SCHEMA de lá) e rode DIAGNOSTICAR_PLANILHA. O resultado aparece em
 * "Registro de execução" e NUNCA contém nomes, telefones nem datas: só títulos de coluna e
 * contagens. Pode copiar e me mandar.
 *
 * Não altera nada na planilha.
 *
 * O que confere, aba por aba:
 *  - se a aba existe e se os títulos estão nas posições que o app espera (o app lê por
 *    POSIÇÃO; coluna fora do lugar desalinha updatedAt e deleted sem avisar);
 *  - colunas a mais ou a menos;
 *  - linhas com os DADOS deslocados em relação ao título (a coluna "Excluído" com algo que não
 *    é 0 nem 1). É o que acontece quando o título foi reescrito mas os dados ficaram no
 *    desenho antigo: o app lê por posição e passa a ver o carimbo no lugar errado;
 *  - linhas, linhas excluídas, uid em branco ou repetido;
 *  - células de DATA em colunas que não são data (a corrupção que já afetou "Especial");
 *  - valores fora de 0/1 nas colunas de sim/não;
 *  - nas colunas de data: quantas vazias, quantas anteriores a 1970 e quantas com texto.
 */

function DIAGNOSTICAR_PLANILHA() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var partes = ['DIAGNÓSTICO DA PLANILHA — sem dados pessoais'];
  Object.keys(SCHEMA).forEach(function (nome) {
    partes.push(diagnosticarAba_(ss, nome));
  });
  var texto = partes.join('\n\n');
  Logger.log(texto);
  return texto;
}

var COLUNAS_SIM_NAO_ = ['ativo', 'especial', 'professor', 'presente', 'biblia', 'revista',
  'temRevista', 'pago', 'porQuantidade', 'convertido', 'deleted'];

function diagnosticarAba_(ss, nome) {
  var def = SCHEMA[nome];
  var sh = ss.getSheetByName(nome);
  var out = ['[' + nome + ']'];
  if (!sh) return out.concat('  ABA AUSENTE (o app a cria sozinho na primeira sincronização)').join('\n');

  var ultima = sh.getLastRow();
  var larguraEsperada = def.campos.length + (def.apoio ? def.apoio.length : 0);
  var largura = Math.max(sh.getLastColumn(), larguraEsperada);
  var tudo = ultima >= 1 ? sh.getRange(1, 1, ultima, largura).getValues() : [];

  // Títulos
  var cab = tudo[0] || [];
  var problemas = [];
  for (var i = 0; i < def.titulos.length; i++) {
    if (String(cab[i]) !== def.titulos[i]) {
      problemas.push('coluna ' + (i + 1) + ': esperava "' + def.titulos[i] + '", achei "' + (cab[i] === undefined || cab[i] === '' ? '(vazio)' : cab[i]) + '"');
    }
  }
  out.push(problemas.length ? '  TÍTULOS FORA DO LUGAR:' : '  títulos: ok (' + def.titulos.length + ' colunas)');
  problemas.forEach(function (p) { out.push('    - ' + p); });
  var extras = 0;
  for (var j = larguraEsperada; j < largura; j++) if (cab[j] !== undefined && cab[j] !== '') extras++;
  if (extras) out.push('  colunas a mais além das esperadas: ' + extras);

  // Linhas
  var linhas = tudo.slice(1).filter(function (r) { return r[0] !== '' && r[0] !== null && r[0] !== undefined; });
  var semUid = tudo.slice(1).length - linhas.length;
  var vistos = {}, repetidos = 0;
  linhas.forEach(function (r) { if (vistos[r[0]]) repetidos++; vistos[r[0]] = true; });
  var iDel = def.campos.indexOf('deleted');
  var excluidas = linhas.filter(function (r) { return Number(r[iDel]) === 1; }).length;
  out.push('  linhas: ' + linhas.length + ' (excluídas: ' + excluidas + ', sem uid: ' + semUid + ', uid repetido: ' + repetidos + ')');
  var deslocadas = linhas.filter(function (r) {
    var d = r[iDel];
    return !(d === '' || (!(d instanceof Date) && (Number(d) === 0 || Number(d) === 1)));
  }).length;
  if (deslocadas) out.push('  ATENÇÃO LINHAS COM COLUNAS DESLOCADAS: ' + deslocadas + ' de ' + linhas.length + ' (a coluna Excluído não tem 0 nem 1)');

  // Células de data fora das colunas de data, e sim/não fora de 0/1
  def.campos.forEach(function (campo, k) {
    var ehData = def.datas.hasOwnProperty(campo);
    var datasIndevidas = 0, foraDe01 = 0, vazias = 0, anteriores1970 = 0, texto = 0;
    linhas.forEach(function (r) {
      var v = r[k];
      if (ehData) {
        if (v === '' || v === null || v === undefined) vazias++;
        else if (v instanceof Date) { if (v.getTime() < 0) anteriores1970++; }
        else texto++;
      } else {
        if (v instanceof Date) datasIndevidas++;
        if (COLUNAS_SIM_NAO_.indexOf(campo) >= 0 && !(v instanceof Date) && v !== '' && Number(v) !== 0 && Number(v) !== 1) foraDe01++;
      }
    });
    if (ehData) {
      out.push('  coluna de data "' + campo + '": vazias ' + vazias + ', anteriores a 1970 ' + anteriores1970 + ', com texto ' + texto);
    } else {
      if (datasIndevidas) out.push('  ATENÇÃO "' + campo + '": ' + datasIndevidas + ' célula(s) lidas como DATA numa coluna que não é de data');
      if (foraDe01) out.push('  ATENÇÃO "' + campo + '": ' + foraDe01 + ' valor(es) diferentes de 0 e 1');
    }
  });
  return out.join('\n');
}
