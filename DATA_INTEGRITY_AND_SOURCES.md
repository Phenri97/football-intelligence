# Dados reais, proveniência e integridade

## Regra do produto

O jogo deve distinguir visualmente três classes de informação:

1. **Dado oficial verificado** — nome, clube, posição, idade, estádio, treinador, árbitro ou estatística confirmados em fonte primária ou fornecedor autorizado. Guardar a fonte e a data de atualização.
2. **Dado de fornecedor / comunitário** — informação recebida de API ou projeto aberto. Exibir fornecedor, temporada e data; não chamar de oficial sem confirmação.
3. **Estimativa ou simulação do jogo** — força, overall, potencial, valor, orçamento e eventos calculados pelo motor. Exibir selo "SIMULADO" ou "ESTIMADO". Nunca misturar silenciosamente com dados reais.

## Fontes avaliadas

- **CBF e federações estaduais**: prioridade para registros, competições, súmulas, árbitros e informações oficiais brasileiras. Integrar apenas endpoints/documentos públicos cujo uso e redistribuição sejam permitidos.
- **Sites oficiais de clubes e competições**: prioridade para treinador, estádio, elenco anunciado e informações institucionais. Guardar URL e data da consulta.
- **API Dados Futebol (apidadosfutebol.com)**: o plano BASIC anuncia 100 chamadas/dia e inclui competições, partidas, times, elencos, cadastro de jogadores e estádios. O detalhe da partida inclui o árbitro designado quando publicado. O cadastro básico de jogador contém nome, data de nascimento, nacionalidade, posição e número; ratings, xG e métricas detalhadas são recursos de planos superiores. A API declara uso em aplicativos próprios, mas proíbe redistribuir os dados brutos como outra API/base. A integração requer chave RapidAPI fornecida pelo usuário e cache local com proveniência. Treinadores não estão documentados como recurso do fornecedor; serão verificados em fonte oficial de clube/competição.
- **football-data.org**: o plano gratuito anuncia 12 competições, calendário, resultados e tabelas, com limite de 10 chamadas/minuto. Não assumir que o plano gratuito fornece elenco individual completo; detalhes adicionais dependem de plano/acesso.
- **OpenFootball**: usar para calendários e resultados comunitários conforme a licença e os arquivos disponíveis; não é fonte suficiente para atributos individuais, treinadores ou designações de arbitragem.
- **FIFA Professional Football Landscape**: útil para dados agregados de clubes/ligas, mas não fornece cadastro individual de jogadores.

## Regras de cache e offline

- O jogo continua jogável sem internet.
- Toda importação guarda fornecedor, URL/identificador, temporada e timestamp.
- Cache local é a base da carreira offline; sincronização nunca sobrescreve edição local sem confirmação.
- Dados vencidos permanecem disponíveis com aviso de atualização pendente.
- Se não houver confirmação, o campo fica "Não informado"; não preencher por suposição.
- Overall, potencial e força do clube são atributos de gameplay, não estatísticas oficiais. Devem ser calculados com metodologia publicada e identificados como estimativas.
- Fotos, escudos, nomes e marcas exigem respeito às licenças e direitos aplicáveis.

## Situação atual da Beta

A carreira inicial ainda usa clubes demonstrativos, escalações com atletas gerados, força estimada e orçamento inicial de jogo. A capacidade do estádio atualmente cadastrada também precisa de verificação por fonte antes de ser apresentada como dado oficial. A interface passou a marcar atletas gerados como **SIMULADO**. Não anunciar a base atual como elenco real.

## Próxima integração de dados

1. Escolher fornecedor e confirmar termos de uso, cache e redistribuição.
2. Implementar tela de fonte/credencial com armazenamento seguro, sem chave embutida no APK.
3. Importar clubes, atletas, posições, datas de nascimento, estádios e designações de árbitros com IDs estáveis; treinadores exigem fonte oficial complementar.
4. Registrar fonte e atualização por campo.
5. Gerar ratings de jogo a partir de estatísticas verificáveis e metodologia transparente; no BASIC, posição/idade/nome são dados reais, mas overall será estimado. Ratings estatísticos do fornecedor dependem de plano superior; manter potencial como projeção de carreira, não como fato.
6. Permitir seleção da temporada/competição e atualização manual, mantendo o jogo offline-first.


## Catálogo nacional brasileiro 2027 — atualização de 22/12/2026

### Clubes e divisões
- Série A: 20 clubes, relação e tabela básica divulgadas pela CBF em 19/12/2026.
- Série B: 20 participantes definidos após a temporada 2026; lista cruzada com GE em 02/12/2026.
- Série C: 24 participantes; expansão confirmada pela CBF e lista cruzada com GE em novembro/dezembro de 2026.
- Série D: 96 participantes; lista nominal de dezembro/2026 cruzada com a planilha de auditoria v17 do projeto. O regulamento específico da Série D 2027 ainda não foi tratado como confirmado; grupos e fases não podem ser rotulados como oficiais.
- Total cadastrado: 160 clubes (20/20/24/96). Força, orçamento e rating usados pelo motor são estimativas de gameplay e não estatísticas oficiais.

### Copa do Brasil 2027
- CBF divulgou 128 clubes classificados por federação em 07/12/2026, com fases de entrada diferentes.
- O catálogo CopaDoBrasil2027.kt guarda nome, UF e fase inicial conforme o PDF da CBF; a própria CBF condiciona a participação à confirmação dos clubes e demais requisitos.
- O catálogo é informativo. A simulação atual de copa por carreira continua identificada como copa paralela simulada e não pode ser confundida com o chaveamento oficial de 128 clubes.

### Calendário e competições regionais
- Calendário CBF 2027: Copa do Brasil (06/01–05/12), Supercopa Rei (24/01), Série A (27/01–01/12), Série B (20/03–27/11), copas regionais (24/03–13/06), Série C (04/04–31/10) e Série D (04/04–12/09).
- Copa do Nordeste, Copa Verde e Copa Sul-Sudeste aparecem no catálogo com regulamento/participantes pendentes até confirmação documental. Não gerar participantes ou fases como oficiais sem REC.

### Fontes consultadas
- CBF — Série A 2027, tabela básica e participantes (19/12/2026): https://www.cbf.com.br/futebol-brasileiro/noticias/campeonato-brasileiro/serie-a/cbf-divulga-tabela-do-campeonato-brasileiro-serie-a-2027
- CBF — Copa do Brasil 2027 e PDF de 128 classificados (07/12/2026): https://www.cbf.com.br/futebol-brasileiro/noticias/copa-brasil/a/copa-do-brasil-2027-tera-128-clubes-confira-os-participantes
- CBF — calendário profissional masculino 2027: https://www.cbf.com.br/futebol-brasileiro/noticias/noticias/campeonato-brasileiro/cbf-oficializa-calendario-do-futebol-profissional-masculino-de-2027
- CBF — expansão da Série C para 24 clubes em 2027: https://www.cbf.com.br/futebol-brasileiro/noticias/campeonato-brasileiro-serie-c/a/titulo-do-maringa-encerra-ultima-serie-c-com-20-clubes
- GE — participantes das quatro divisões em 2027 (03/12/2026): https://ge.globo.com/sp/campinas-e-regiao/futebol/noticia/2026/12/03/brasileirao-tera-160-clubes-nas-series-a-b-c-e-d-em-2027-veja-times-e-calendario.ghtml
- GE — Série B 2027 (02/12/2026): https://ge.globo.com/pe/futebol/brasileirao-serie-b/noticia/2026/12/02/serie-b-de-2027-tem-todos-os-seus-20-clubes-participantes-definidos-veja-lista.ghtml

### Limites da atualização
- A base comunitária Brasfoot Next v26 tem cobertura global e nomes de atletas, mas sua temporada/atualização não equivale automaticamente a registro oficial atual de 2027. Elencos importados dessa fonte devem ser marcados como comunitários e sujeitos a conferência.
- Onde não existe vínculo confiável entre clube e elenco, o motor gera nomes originais, atributos e ratings estimados, todos marcados como SIMULADO. Não reutiliza nomes/recursos do APK comercial Brasfoot.
- Estádios, técnicos, árbitros, datas de jogos e escalações não são preenchidos com palpites. Campos ausentes ficam pendentes ou são simulados com etiqueta explícita.


## Atualização da base v27 — corte 22/12/2026

A base manual v27 acrescenta metadados de divisão nacional para clubes brasileiros reconhecidos no catálogo 2027 e dados do Ranking Nacional de Clubes CBF 2027. A versão mantém a fonte comunitária Brasfoot Next como origem dos elencos; não deve ser descrita como um feed oficial de inscrições ou contratos.

### Regras de reconciliação de transferências
- Só mover um jogador quando nome, idade e posição permitem conciliar o registro existente com a notícia.
- Não mover homônimos quando o clube de origem diverge do cadastro; registrar em movimentações pendentes.
- Não aplicar acordos reportados sem anúncio/registro confirmado no corte.
- Quando um atleta confirmado não existe na base, permitir uma inclusão de identidade/posição/idade com atributos neutros provisórios, documentando explicitamente que overall/potencial/traços não são dados oficiais.

### Atualizações aplicadas
- Eduardo (37), Carlos Eduardo (30) e Neto Moura (30): Mirassol para Novorizontino.
- André Luis (32): Mirassol para Vila Nova.
- Lucas Rian (26): São Bernardo para Náutico.
- Enzo Bizzotto (23, meio-campista) incluído no Náutico e Emerson Vagalume (27, meio-campista) incluído no Guarani com atributos neutros provisórios.
- Sávio já estava no Santa Cruz na v26 e não foi duplicado.
- Fernandinho, Thiaguinho, Marco Antônio e Lucas Barbosa permanecem pendentes por divergência de identidade/origem ou ausência de oficialização no corte.

### Ranking e divisões brasileiras
- CBF RNC 2027: guardar posição e pontos como indicador de desempenho histórico do clube. Não converter automaticamente pontos RNC em overall de jogador ou força de elenco.
- A/B/C/D 2027: usar o catálogo nacional do projeto para a divisão; não inferir a divisão brasileira pelo campo level do pack global.
- Para países com arquivo de liga, vincular club.level à divisão correspondente. Quando não existir mapeamento, apresentar nível simulado e não afirmar que é divisão oficial.
- Formatos com grupos/playoffs são sinalizados como simplificados enquanto a fase de grupos, chaveamento e acesso/rebaixamento automático não estiverem implementados no motor.

### Fontes primárias e de confirmação
- CBF RNC 2027 (anúncio e PDF): https://www.cbf.com.br/futebol-brasileiro/noticias/noticias/a/cbf-divulga-o-ranking-nacional-de-clubes-e-federacoes-de-2027-confira-a-posicao-do-seu-clube
- PDF oficial RNC 2027: https://stcbfsiteprdimgbrs.blob.core.windows.net/img-site/cdn/RNC_2027_Masculino_Ranking_Nacional_dos_Clubes_4f2949c72a.pdf
- CBF — novidades e regras do Brasileirão 2027 (18/12/2026): https://www.cbf.com.br/futebol-brasileiro/noticias/campeonato-brasileiro-serie-a/a/conselho-tecnico-cbf-apresenta-novidades-do-brasileirao-de-2027
- Transferências conciliadas e pendentes têm URL, data e nível de confiança em research/transferencias_aplicadas_v27.csv e research/movimentacoes_pendentes_v27.csv dentro do ZIP.
