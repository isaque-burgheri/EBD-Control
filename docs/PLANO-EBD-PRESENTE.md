# EBD Presente — Planejamento funcional do aplicativo

**Status:** planejamento aprovado para orientar a implementação  
**Repositório:** EBD-Control  
**Branch de trabalho:** feature/ebd-presente

## Estado da implementação (branch feature/ebd-presente)

Já implementado nesta branch:
- Room 10 → 11 com criação não destrutiva da tabela `lancamentos_fundo`.
- Receitas e despesas em centavos, cálculo de saldo, estorno lógico e extrato.
- Backup versão 5, mantendo leitura de backups versão 4.
- Payload e merge por UID para sincronização; aba `lancamentosFundo` adicionada ao fim do esquema do Apps Script.
- Proteção para identificar Apps Script antigo e não informar sincronização bem-sucedida sem suporte ao Fundo EBD.
- Tela de Fundo EBD, filtros por tipo e compartilhamento da prestação de contas.
- Cálculo trimestral de 80% para Revista Presente, professores sempre elegíveis e tela de controle de entrega.
- Indicadores de frequência, novos alunos (primeira presença registrada), permanência (presença em trimestres consecutivos) e cobertura da gratuidade entre alunos.
- Prestação de contas compartilhável com totais e resumo por categoria, com filtros mensais e trimestrais.
- Controle persistente de pedidos de revistas por trimestre/faixa etária, com status planejado, pedido e recebido (Room 12, backup v6 e sincronização).
- Pontuação fora da navegação, com tabelas antigas mantidas.

Próximas entregas:
- Rodar CI e corrigir eventuais falhas de compilação/testes.
- Implementar metas de expansão por trimestre e controle de pedido/recebimento de revistas.
- Completar relatórios de crescimento, permanência e sustentabilidade do fundo.
- Validar a migração em banco real de versão 10 e a atualização do Apps Script em cópia da planilha antes da distribuição do APK.

## 1. Visão do produto

O aplicativo deixa de ser centrado em pontuação e passa a apoiar a administração da Escola Bíblica Dominical (EBD), a distribuição gratuita de revistas, o Fundo de Apoio à EBD e o acompanhamento do crescimento.

**Mensagem central:** “Uma igreja que aprende a Palavra é uma igreja que cresce!”

O app deve ajudar a Superintendência a:
- organizar alunos, professores e classes;
- registrar a frequência semanal;
- identificar, de forma privada, os alunos elegíveis à Revista Presente;
- garantir revista gratuita a todos os professores;
- administrar o Fundo EBD com transparência;
- acompanhar matrículas, frequência, crescimento, permanência e sustentabilidade;
- prestar contas à tesouraria e à liderança.

O aplicativo é ferramenta administrativa. Aprovações financeiras e decisões institucionais continuam sob responsabilidade da liderança da igreja.

## 2. Decisões do responsável pelo produto

Estas decisões prevalecem sobre sugestões diferentes que aparecem no documento de referência:

| Tema | Decisão |
|---|---|
| Pontuação antiga | Arquivar e retirar as telas operacionais; preservar os registros e permitir consulta administrativa futura. |
| Faltas justificadas | Não haverá justificativa no cálculo. Toda ausência contará como ausência. |
| Financeiro | Módulo completo: receitas, despesas, categorias, saldo, extrato e prestação de contas. |

**Importante:** o documento-base sugere aceitar justificativas em situações excepcionais. A decisão definida para este aplicativo é não oferecer essa exceção no cálculo de frequência.

## 3. Princípios inegociáveis

1. Nenhum aluno será impedido de estudar por não poder pagar uma revista.
2. Nenhum professor deverá pagar pela revista que utiliza para ensinar.
3. A gratuidade para alunos começa por critérios de assiduidade e cresce progressivamente até alcançar todos.
4. O reconhecimento deve incentivar, nunca constranger.
5. Não haverá ranking público ou exposição dos alunos que não alcançarem a frequência mínima.
6. Visitantes e novos alunos serão acolhidos; não devem ser tratados como inelegíveis por não possuírem histórico suficiente.
7. Dados existentes não serão apagados durante a mudança de produto.
8. O app deve continuar utilizável sem internet e sincronizar quando a conexão voltar.

## 4. Estrutura de navegação proposta

### 4.1 Início
Painel com:
- total de alunos matriculados e ativos;
- quantidade de classes e professores;
- frequência geral do trimestre;
- alunos elegíveis à próxima Revista Presente (visível somente a usuários autorizados);
- saldo atual do Fundo EBD;
- receitas e despesas do período;
- revistas previstas, reservadas e entregues;
- avisos de fechamento trimestral e pendências.

O painel não deve exibir ranking individual.

### 4.2 Pessoas e classes
Reaproveitar os cadastros atuais:
- alunos, faixa etária, classe e situação;
- professores e classe(s) sob responsabilidade;
- visitantes e integração posterior como aluno;
- histórico de movimentação entre classes, quando já suportado pelo modelo.

Não duplicar cadastros existentes nem recriar dados que já estão no banco.

### 4.3 Chamada
Fluxo esperado:
1. selecionar classe;
2. selecionar ou criar a aula/data;
3. marcar presença dos alunos;
4. salvar mesmo offline;
5. revisar e confirmar a chamada;
6. sincronizar posteriormente.

A chamada confirmada alimenta os indicadores e a apuração trimestral. Edições posteriores devem atualizar os cálculos sem duplicar aulas.

### 4.4 Revista Presente
Área para administrar o programa:
- selecionar ano e trimestre;
- visualizar aulas válidas e frequência individual;
- apurar quem atingiu o critério;
- visualizar lista privada de alunos contemplados;
- registrar quantidade necessária por faixa etária/categoria;
- reservar primeiro as revistas dos professores;
- registrar pedido, recebimento e entrega;
- acompanhar cobertura e expansão da gratuidade.

A tela de elegibilidade deve ser restrita à equipe autorizada. Não criar quadro público de “melhores alunos”.

### 4.5 Fundo EBD
Módulo financeiro completo, com:
- resumo de saldo;
- receitas;
- despesas;
- categorias;
- extrato;
- filtros por período, categoria e forma de pagamento;
- origem/destinação;
- anexação ou referência de comprovante, se a arquitetura atual suportar arquivos;
- fechamento por mês e trimestre;
- prestação de contas exportável/compartilhável;
- trilha de alterações e estornos.

Fontes de receita previstas no projeto:
- mantenedores mensais voluntários;
- ofertas destinadas especificamente à EBD;
- doações para patrocínio de classe;
- contribuições de famílias e empresários;
- campanhas especiais trimestrais.

Despesas previstas: aquisição de revistas e materiais didáticos para alunos e professores, conforme a finalidade aprovada do fundo.

A oferta anotada em uma chamada não pode entrar automaticamente como receita do Fundo EBD. Deve existir confirmação/lançamento explícito para evitar duplicidade.

As contribuições históricas de professores existentes no app não devem ser misturadas com o caixa do Fundo EBD.

### 4.6 Relatórios
Relatórios para acompanhamento da Superintendência e prestação de contas:
- alunos matriculados;
- frequência por classe e período;
- novos alunos;
- permanência;
- alunos contemplados com revista;
- professores atendidos;
- revistas previstas, recebidas e entregues;
- receitas, despesas e saldo;
- custo por trimestre e cobertura financeira.

Os indicadores devem apoiar decisões, não produzir competição entre alunos.

### 4.7 Configurações e administração
- ano/trimestre letivo;
- meta de frequência aprovada pela liderança;
- categorias financeiras;
- permissões;
- sincronização;
- backup e restauração;
- parâmetros de expansão da gratuidade.

## 5. Regras de negócio

### 5.1 Frequência e elegibilidade

O documento-base sugere frequência mínima de **80%** e exemplifica um trimestre com 13 encontros exigindo pelo menos 11 presenças. A meta inicial do planejamento será 80%, configurável conforme aprovação da Superintendência.

Fórmula:
- frequência = presenças ÷ aulas válidas em que o aluno estava matriculado/elegível;
- elegível = frequência maior ou igual à meta;
- quantidade mínima de presenças = arredondamento para cima de (aulas válidas × meta).

Exemplo: 13 aulas × 80% = 10,4; portanto, são necessárias 11 presenças.

Conforme decisão do responsável:
- toda falta conta no denominador e não gera crédito;
- não haverá campo de falta justificada para alterar o resultado;
- chamadas canceladas ou aulas que não ocorreram não devem contar como ausência;
- aluno recém-matriculado não deve ser penalizado por aulas anteriores à matrícula;
- visitante não deve ser incluído automaticamente na apuração de aluno matriculado;
- o resultado deve ser recalculado se uma chamada for corrigida.

A elegibilidade concede a próxima revista gratuita no estágio inicial do programa. O sistema deve permitir ampliar a cobertura nos trimestres seguintes até chegar à gratuidade para todos os alunos regulares.

### 5.2 Professores

- Todos os professores recebem a revista gratuitamente, independentemente de frequência ou quantidade de alunos da classe.
- A quantidade de revistas dos professores deve ser reservada antes da distribuição aos alunos.
- O relatório deve distinguir revistas de professores e de alunos.

### 5.3 Expansão progressiva

O documento propõe esta evolução:
- 1º trimestre: alunos que atingirem a frequência mínima;
- 2º trimestre: ampliar o número de contemplados;
- 3º trimestre: buscar contemplar a maioria;
- 4º trimestre: buscar revistas gratuitas para todos.

O app deve mostrar a cobertura atual e permitir que a Superintendência registre a meta aprovada para cada trimestre. Não deve prometer distribuição que o orçamento disponível não consegue custear.

### 5.4 Financeiro

Cada lançamento deverá conter, no mínimo:
- identificador sincronizável;
- tipo: receita ou despesa;
- descrição;
- categoria;
- valor;
- data;
- forma de pagamento;
- origem/destinação;
- observação;
- situação (ativo/estornado ou excluído logicamente);
- usuário responsável e datas de criação/alteração, conforme suporte da arquitetura.

Saldo = receitas confirmadas − despesas confirmadas.

Não apagar fisicamente lançamentos financeiros sincronizados. Correções devem preservar histórico por atualização auditável ou estorno seguido de novo lançamento.

O fechamento de período deve permitir conferir:
- saldo inicial;
- total de receitas;
- total de despesas;
- saldo final;
- detalhamento por categoria;
- pendências e observações.

## 6. Perfis e permissões sugeridos

As permissões finais devem ser adaptadas ao mecanismo de acesso já existente no aplicativo.

| Perfil | Acesso principal |
|---|---|
| Superintendência | Gestão de classes, chamadas, Revista Presente, relatórios e operação do fundo conforme autorização. |
| Secretaria/apoio | Cadastros, chamadas e distribuição, conforme autorização. |
| Tesouraria | Consulta financeira, conferência, fechamento e prestação de contas. |
| Liderança pastoral | Visão geral, relatórios e acompanhamento/aprovação institucional. |
| Professor | Informações da própria classe e chamada, se o modelo atual permitir esse acesso. |

Não presumir que o app já possui autenticação ou controle granular de permissões. Isso precisa ser verificado no código antes da implementação.

## 7. Modelo de dados conceitual

Reaproveitar entidades atuais de classes, alunos, chamadas, presenças, visitantes e revistas.

Novas estruturas prováveis:
- **LancamentoFundo**: receita/despesa, valor, categoria, datas, origem, forma, observação, estado e campos de sincronização.
- **CategoriaFinanceira**: nome, tipo permitido e estado.
- **PeriodoEbd**: ano, trimestre, datas e estado de fechamento, caso o modelo atual não represente adequadamente o período.
- **PedidoRevistas**: período, categoria/faixa, quantidades, fornecedor, custo e situação.
- **EntregaRevista**: aluno/professor, período, tipo de revista, data e situação da entrega.
- **MetaExpansao**: período, objetivo de cobertura e quantidade planejada, se necessário.

A implementação deve primeiro conferir se tabelas e campos equivalentes já existem. Não criar estruturas duplicadas por conveniência.

Para dinheiro, preferir armazenamento em centavos (inteiro) ou tipo decimal adequado, evitando erros de ponto flutuante.

Toda entidade sincronizada deve seguir o padrão atual de UID, updatedAt e exclusão lógica, e ser incluída no backup/restauração e no Apps Script.

## 8. Plano de implementação técnica

### Fase 0 — Auditoria e proteção
- mapear telas, navegação, ViewModels, entidades Room, DAOs e Repository;
- mapear formato de backup/restauração;
- mapear esquema e conflitos de sincronização com Google Sheets/Apps Script;
- localizar testes existentes;
- identificar todas as referências às telas e tabelas de pontuação;
- registrar o estado atual e validar backup antes de alterações.

**Critério de saída:** mapa técnico e plano de migração sem perda de dados.

### Fase 1 — Base financeira
- definir modelo de lançamentos e categorias;
- criar migração Room não destrutiva;
- integrar DAOs e Repository;
- integrar backup e restauração;
- estender sincronização e Apps Script sem quebrar versões anteriores;
- criar testes de saldo, estorno, UID, conflito e exclusão lógica.

**Critério de saída:** lançamentos persistem, são recuperados do backup e sincronizam entre dispositivos.

### Fase 2 — Telas do Fundo EBD
- resumo financeiro;
- extrato;
- cadastro de receita/despesa;
- categorias e filtros;
- fechamento mensal/trimestral;
- prestação de contas.

**Critério de saída:** tesouraria consegue conferir entradas, saídas e saldo de um período.

### Fase 3 — Revista Presente
- cálculo trimestral de frequência;
- regra de 80% configurável;
- lista privada de elegibilidade;
- reserva de revistas de professores;
- pedidos, recebimento e entrega;
- metas e indicadores de expansão.

**Critério de saída:** Superintendência consegue apurar, planejar, registrar e acompanhar a entrega.

### Fase 4 — Painel e relatórios
- novo início do EBD Presente;
- indicadores de matrícula, frequência, crescimento e permanência;
- sustentabilidade do fundo;
- relatórios por período e classe;
- indicadores de cobertura de revistas.

**Critério de saída:** painel apresenta visão coerente dos cinco indicadores do projeto.

### Fase 5 — Arquivamento da pontuação e acabamento
- remover telas e atalhos de pontuação da navegação;
- preservar tabelas e dados antigos;
- manter caminho administrativo/documentado para consulta histórica, se necessário;
- atualizar nome, textos, ícones e identidade visual;
- revisar acessibilidade e uso em telas pequenas.

**Critério de saída:** usuário comum não encontra mais pontuação/ranking, mas os dados antigos continuam preservados.

## 9. Plano operacional de 90 dias

O documento-base sugere uma implantação em três etapas. O app deve apoiar esse cronograma:

**Dias 1–15 — Organização**
- aprovação pastoral;
- constituição do Fundo EBD e definição de responsáveis;
- levantamento de alunos, professores e classes;
- cotação de revistas de todas as faixas etárias.

**Dias 16–30 — Mobilização**
- lançamento oficial;
- campanha de mantenedores;
- divulgação à igreja;
- início do controle regular de frequência.

**Dias 31–90 — Execução e avaliação**
- acompanhamento de frequência;
- convites pessoais a membros ausentes;
- controle financeiro;
- apuração dos contemplados;
- prestação de contas e primeira entrega de revistas.

O cronograma é uma referência de implantação do projeto, não uma promessa de prazo de desenvolvimento do software.

## 10. Indicadores de sucesso

A cada trimestre, acompanhar os cinco indicadores definidos no documento:
1. Matrículas — quantos alunos estão inscritos?
2. Frequência — quantos realmente participam?
3. Crescimento — quantos novos alunos chegaram?
4. Permanência — quantos continuam frequentando?
5. Sustentabilidade — o fundo consegue custear as revistas?

Indicadores operacionais adicionais:
- professores com revista reservada/entregue;
- alunos elegíveis e contemplados;
- percentual de cobertura de revistas;
- saldo e execução orçamentária do fundo.

O sucesso não será medido apenas pelo número de revistas distribuídas, mas também pela participação, crescimento e formação bíblica.

## 11. Riscos e cuidados técnicos

- **Perda de dados:** nenhuma migração destrutiva; backup testado antes e depois.
- **Sincronização incompatível:** atualizar cliente e Apps Script de forma compatível; testar aparelhos em versões diferentes.
- **Duplicidade financeira:** não importar automaticamente ofertas de chamadas; exigir lançamento/associação explícita.
- **Saldo incorreto:** usar valores monetários precisos, estornos e testes de fechamento.
- **Cálculo injusto de frequência:** considerar apenas aulas válidas após matrícula e recalcular após correções.
- **Constrangimento:** restringir elegibilidade e não expor ranking individual.
- **Expansão sem orçamento:** mostrar custo estimado e cobertura possível antes de confirmar distribuição.
- **Remoção prematura da pontuação:** ocultar telas somente depois de validar preservação dos dados antigos no banco, backup e sincronização.

## 12. Critérios gerais de aceite

A implementação só será considerada pronta quando:
- cadastros e chamadas antigos continuarem funcionando;
- banco atualizado migrar sem perder dados;
- backup antigo continuar restaurável ou possuir migração de formato testada;
- sincronização funcionar com os novos registros sem duplicar dados;
- receitas, despesas, estornos e saldo forem consistentes;
- prestação de contas puder ser gerada por período;
- frequência trimestral respeitar as regras aprovadas;
- professores forem contemplados independentemente da frequência;
- distribuição progressiva puder ser acompanhada;
- pontuação antiga não aparecer na operação normal, mas seus registros estiverem preservados;
- relatórios exibirem os cinco indicadores do projeto.

## 13. Referência funcional

Planejamento baseado no documento **PROJETO EBD PRESENTE**, de Pr. Francisco Barbosa / Mentoria RHEMA, especialmente os cinco pilares:
1. Fundo de Apoio à EBD;
2. Programa Revista Presente;
3. Expansão progressiva;
4. Valorização e reconhecimento;
5. Campanha permanente de crescimento.

As regras de produto explicitamente decididas pelo responsável pelo aplicativo foram aplicadas mesmo quando diferem de sugestões do documento-base.
