# Plano de implementação — EBD Presente

## Decisões aprovadas
- A pontuação e o ranking deixam de ser funcionalidades operacionais. Os registros existentes permanecem no Room, no backup e na sincronização durante a transição; as telas serão retiradas da navegação e o histórico ficará arquivado.
- Toda ausência conta como ausência. Não haverá justificativa nem abatimento de faltas.
- O financeiro será completo: receitas, despesas, categorias, saldo, extrato e prestação de contas.

## Princípios obrigatórios
- Não apagar dados existentes nem usar migração destrutiva.
- Manter funcionamento offline e sincronização entre aparelhos.
- Preservar UID, updatedAt e exclusão lógica em toda tabela sincronizada.
- Toda alteração de esquema deve atualizar Room, migrações, backup, Repository, Apps Script e testes.
- Não divulgar ranking individual de frequência nem expor alunos que não atingirem a meta.
- Professores recebem revista gratuitamente, independentemente da frequência.
- Visitantes e novos alunos devem ser acolhidos sem constrangimento.

## Módulos do produto
1. **Início**: visão geral de alunos, frequência, saldo do Fundo EBD e próximos marcos.
2. **Chamada**: manter o fluxo offline atual; presença será a fonte do cálculo trimestral.
3. **Alunos e classes**: manter cadastros atuais.
4. **Revista Presente**: apuração trimestral de frequência (meta inicial de 80%), lista privada de contemplados, controle de revistas de alunos e professores e expansão progressiva.
5. **Fundo EBD**: lançamentos de receitas e despesas, categorias, origem, forma de pagamento, data, observação, saldo e relatórios por período.
6. **Relatórios**: matrículas, frequência, crescimento, permanência, sustentabilidade do fundo e prestação de contas.
7. **Configurações/backup**: manter compatibilidade e recuperação dos dados.

## Regra de frequência
- Percentual = presenças / chamadas válidas da classe no trimestre.
- Meta inicial: 80%, arredondando a quantidade mínima necessária para cima (13 aulas exigem 11 presenças).
- Toda ausência conta normalmente, conforme decisão do responsável pelo projeto.
- A apuração é individual e privada; não criar ranking público.
- A regra deve ser aplicada apenas aos alunos elegíveis no período, sem transformar visitantes em alunos automaticamente.

## Modelo financeiro proposto
Criar tabela própria de lançamentos do Fundo EBD, separada da oferta registrada na chamada e das antigas contribuições dos professores:
- uid, updatedAt, deleted;
- tipo (RECEITA/DESPESA);
- categoria;
- descrição;
- valor em centavos (inteiro, evitando erros de ponto flutuante);
- data de competência e data do lançamento;
- origem/destinatário ou referência opcional;
- forma de pagamento (DINHEIRO, PIX, TRANSFERENCIA, OUTRO);
- observação.
O saldo é calculado pela soma das receitas menos despesas. Lançamentos não são apagados fisicamente; correções geram atualização auditável ou estorno documentado.

## Sequência de entrega
### Fase 1 — Fundação segura
- Introduzir modelo e persistência do Fundo EBD.
- Migrar Room sem apagar dados.
- Integrar backup, restauração, sincronização e Apps Script.
- Testar migração, merge por UID, exclusão lógica e cálculo de saldo.

### Fase 2 — Financeiro
- Tela de resumo, extrato, novo lançamento e filtros por período/categoria.
- Relatório de prestação de contas.

### Fase 3 — Revista Presente
- Apuração trimestral de frequência.
- Controle de distribuição e elegibilidade.
- Reserva de revistas para professores.
- Indicadores de cobertura e expansão progressiva.

### Fase 4 — Navegação e identidade
- Retirar pontuação/ranking da navegação.
- Manter dados históricos arquivados e recuperáveis.
- Atualizar dashboard e textos para EBD Presente.

## Pontos de atenção
- A oferta da chamada não deve ser somada automaticamente ao Fundo EBD: só entra no caixa quando o responsável registrar/confirmar a destinação ao fundo, evitando duplicidade.
- A tabela atual de contribuições dos professores é histórica e não deve ser confundida com receitas do fundo.
- A retirada das telas de pontuação deve ocorrer somente depois de confirmar que backup e sincronização continuam preservando as tabelas antigas.
- O projeto prevê aprovação e acompanhamento da liderança/tesouraria; o app registra e presta contas, mas não substitui aprovação institucional.
