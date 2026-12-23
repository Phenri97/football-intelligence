# Football Intelligence — Android Alpha 0.3

Jogo de gestão futebolística para Android, desenvolvido em Kotlin e Jetpack Compose.

## Projeto
- Aplicativo Android nativo.
- Motor de partidas e cálculo de classificação.
- Persistência local de carreira.
- Importação de dados comunitários OpenFootball.
- Workflow de GitHub Actions para gerar APK de debug.

## Dados
Calendários e resultados importados de fontes comunitárias abertas, conforme DATA_SOURCES.md. Jogadores demonstrativos são simulados e não devem ser confundidos com elencos reais.

## Compilação
Abra o projeto no Android Studio com JDK 17 e Android SDK configurado. O workflow em `.github/workflows/android-build.yml` executa a compilação no GitHub Actions.

## Estado
Versão alpha em desenvolvimento; sem backend ou serviços pagos obrigatórios.

## Sistemas conectados em desenvolvimento
- Partidas incrementais com placar e eventos persistidos para retomada.
- Classificação e estatísticas de carreira atualizadas a partir dos resultados.
- Economia de dia de jogo, bilheteria, custos operacionais e folha semanal.
- Mercado de transferências, agentes livres, empréstimos, contratos e efeitos na folha.
- Calendário que avança contratos, empréstimos, rivais, imprensa, bastidores e mercado de treinadores.
- Encerramento de temporada com acesso/rebaixamento, histórico da carreira e geração do calendário seguinte.
- Plano semanal de treinamento com foco, intensidade, evolução de jogadores e impacto na condição física.
- Estatísticas ao vivo e relatório pós-jogo com finalizações, posse, escanteios e faltas.
- Minutos individuais persistidos durante a partida; desgaste físico proporcional ao tempo jogado, inclusive para reservas e substituídos.
- Aderência entre formação e posições dos titulares influencia o motor de partida e é exibida antes e durante o jogo.
- Escalação automática respeita a formação escolhida e só seleciona atletas aptos (condição mínima de 40%).
- Categorias de base com observação paga, evolução semanal, promoção profissional e liberação de vagas.
- Os quatro investimentos estruturais afetam treinamento, academia, risco de lesão e desempenho em casa.
- Backup do último estado salvo para recuperação de carreiras.

Consulte [o estado do desenvolvimento e os critérios de release](docs/DEVELOPMENT_STATUS.md) e [a sequência de prompts de evolução do produto](docs/PRODUCT_EVOLUTION_PROMPT_STACK.md).

## Game design pillars
Football Intelligence is designed around meaningful choices, readable uncertainty, visible progression, emergent career stories, strong feedback, low-friction mobile play, fairness, and replayability. New mechanics must create a meaningful decision or improve player understanding, work offline, persist correctly when needed, and never misrepresent generated data as official.

### Product loop
Plan a week → make management decisions → play/simulate → understand the result → respond to consequences → unlock new opportunities.

### Roadmap for engagement and game feel
- **1.1:** Match presentation, event-based commentary, tactical explanations, key moments and clearer match statistics.
- **1.2:** Player relationships, supporter reactions, board objectives, press responses and a prioritized career inbox.
- **1.3:** Individual contracts, wages, renewals, free agents, loans, counteroffers and competing bids.
- **1.4:** Career calendar, rivalries, weather/referee context, travel and fixture congestion.
- **1.5:** Club legacy, records, academy pathways, challenge starts and career history.

Design validation should use structured playtests: can players identify their next goal, explain match outcomes, find more than one viable strategy, recall a memorable career event, and navigate the game comfortably on a phone? Do not optimize session length or daily use in isolation.

Research foundations: Ryan, Rigby & Przybylski (2006), DOI 10.1007/s11031-006-9051-8; Przybylski, Rigby & Ryan (2010), DOI 10.1037/a0019440; Hunicke, LeBlanc & Zubek (2004), *MDA: A Formal Approach to Game Design and Game Research*.
