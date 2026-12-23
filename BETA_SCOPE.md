# Beta scope and acceptance criteria

The Beta is a playable football-management career, not a clickable prototype. Existing alpha systems are retained and connected into one career loop.

## Screens and navigation
- Career setup: manager name and club selection.
- Home dashboard: season, club identity, form, budget, board/supporter status, next fixture and last report.
- Squad: player profiles, condition, morale, potential, contracts and wages.
- Lineup: manual/automatic starters, unavailable-player validation and tactical context.
- Tactics: formation, approach and pressing.
- Match center: pre-match context, a visible 90-minute clock, staged commentary, acceleration, halftime/full-time and post-match analysis.
- Competitions: competition selector, rules, league table, cup bracket and fixtures/results.
- Calendar: chronological fixtures and completed/pending status.
- Transfer market: listings, bids, negotiations, player sales and manager job market.
- Academy: youth generation and development.
- Club operations: finances, stadium, board, supporters and press.
- Inbox and news: messages from board, press, fans, rivals and integrity events.
- Manager career: job offers, reputation, contract and dismissal.

## Career competition rules
- Career competitions are local simulation data and remain separate from public imported results.
- League format: 8 clubs, double round-robin, 3/1/0 points; tie-breakers are points, wins, goal difference and goals scored.
- Cup format: 8 clubs, single-match quarter-finals, semi-finals and final; ties are resolved in the simulation without an away-goals rule.
- The UI must expose the active competition's format and rules beside its table/bracket.
- The competition table must be calculated from recorded career fixtures, not from the imported public-results table.

## Systems carried forward from the project plan
- Match engine, tactics, match report, condition, injuries, cards, suspensions and fatigue.
- Player profiles, development, youth academy and career progression.
- Individual contracts, wages, renewals, transfer fees, incoming bids and manager offers.
- Rivals, board confidence, supporter mood, press reputation and attention.
- Integrity events are fictional, abstract and non-instructional; investigations have uncertain outcomes and consequences.
- Public fixture/result import is optional; the career must remain playable offline without an API key or recurring service.
- Saves must preserve legacy alpha fields and default newly introduced fields safely.

## Release gates
- Android debug APK builds successfully in CI for the final Beta commit.
- A fresh install can create a career, choose a club, view its squad and calendar, play a timed match, and see the resulting table update.
- A saved career reloads with lineup, fixtures, results, contracts and competition selection intact.
- Legacy alpha saves load without being discarded.
- No UI may present generated clubs/players or simulated competition results as verified real-world data.
- Do not claim physical-device testing unless performed on a real device.

## Remaining planned systems that must not be dropped from Beta
These are still part of the agreed project scope and are not considered completed merely because the first career loop compiles:
- Player personalities, leadership, captaincy, promises, playing-time expectations and dressing-room relationships.
- Staff hiring and progression: assistant manager, coaches, scouts, fitness and medical staff, with wage costs and measurable effects.
- Transfer depth: free agents, loans, loan fees, options/obligations, agent demands, installments, sell-on clauses, competing bids and multi-round counteroffers.
- Club/AI ecosystem: squad needs, scouting preferences, wage policies, budgets, coherent transfer windows and credible rival decisions.
- World simulation: weather, pitch quality, referee profiles, travel fatigue, derby atmosphere and fixture congestion.
- Full season structure: domestic cup draws, promotion/relegation across divisions, continental qualification, season-end awards and club/manager records.
- Club finances and operations: sponsorship changes, financial trouble, board objectives, stadium development and long-term club legacy.
- Manager career: interviews, contract negotiation, objectives, reputation, dismissal and credible vacancies.
- Save slots, challenge starts, difficulty presets, accessibility options and robust save migration.

The first playable loop (club choice → squad/tactics → timed match → table/calendar → consequences) is the foundation. Beta sign-off requires connecting the remaining planned systems into that loop, or explicitly documenting a tested reason why an item is deferred; it must never disappear silently from the roadmap.

## Sequência de evolução da Beta (calendário de entregas)
A ordem abaixo preserva o escopo aprovado e evita abrir sistemas paralelos antes de fechar o loop principal. Não atribuir datas artificiais: cada etapa avança quando seus critérios de aceite forem testados.

1. **Beta — experiência de gestão e navegação**
   - Painel inicial com oportunidades acionáveis (contratos perto do fim, condição física, lesões e carências por posição).
   - Elenco com filtros por posição e ordenação por OVR, potencial, condição e idade.
   - Mesa tática durante interrupções, com pausa/retomada, mudanças de formação, abordagem, pressão e substituições.
   - Melhorar estados vazios, confirmação de ações e feedback de decisões.
2. **Beta — partida realmente reativa**
   - Transformar eventos de gol, cartão, expulsão, contusão e substituição em eventos do relógio, não apenas comentários revelados de um placar pré-calculado.
   - Fazer mudanças táticas após a pausa influenciarem os lances restantes e as estatísticas finais.
   - Validar limite de substituições, jogador expulso fora da escalação e atleta lesionado não selecionável.
3. **Beta — mercado e departamento de futebol**
   - Contrapropostas em múltiplas rodadas, agentes, parcelas, cláusulas, empréstimos com opção/obrigação e propostas concorrentes.
   - Comissão técnica e scouting com custo e efeitos observáveis nas telas.
4. **Beta — calendário e mundo**
   - Clima, gramado, árbitro, viagem, derby, desgaste e congestionamento ligados a partidas e calendário.
   - Progressão entre temporadas, divisões, acesso/rebaixamento e competições continentais.
5. **Beta — gestão de longo prazo e estabilidade**
   - Patrocínios, objetivos de diretoria, finanças de risco, records, prêmios, slots de save, desafios, dificuldade, acessibilidade e migração.
   - Regressão completa de carreira nova, save/reload e saves Alpha antigos.

### Oportunidades de UX a observar em cada versão
- Ações importantes devem estar a no máximo dois toques do painel.
- Alertas precisam indicar consequência e ação possível, não apenas exibir números.
- Cada tela deve responder: “o que posso decidir aqui?” e “o que muda se eu decidir?”.
- Telas de mercado devem separar preço pedido, salário, taxa recorrente e custo total.
- Partida deve deixar claro quando o resultado é provisório, quando o jogo está pausado e quais mudanças serão aplicadas.
- Dados simulados e dados públicos importados precisam permanecer visualmente distintos.
- Evitar listas extensas sem filtro, ordenação ou resumo de contexto.


## Reformulação Fantasy Manager (Beta UX)

- Direção visual: jogo de futebol/manager, com painel de temporada, identidade do clube, navegação curta, cards de atletas e linguagem natural. Remover nomenclatura de "central de comando" e aparência de dashboard corporativo/IA.
- Navegação principal: Painel, Time, Escalar, Mercado e Mais; áreas secundárias agrupadas em Meu clube, Competições, Calendário, Comissão técnica, Finanças, Base, Análise e Caixa de entrada.
- Atletas: card com OVR de gameplay, posição, idade, potencial, valor estimado, condição, moral e contrato. Marcar explicitamente dados simulados; dados importados devem carregar proveniência.
- Meu clube: estádio e capacidade, preço de ingresso, centro de treinamento, categorias de base, departamento médico e gramado. Melhorias têm custo, nível, persistência e efeito no gameplay.
- Melhorias implementadas nesta etapa: infraestrutura persistente (níveis 1–5), custo no caixa e despesas; centro de treinamento/base melhora desenvolvimento juvenil; departamento médico reduz risco de contusão no motor reativo.
- Linguagem: usar "Mercado da bola", "Meu time", "Plano de jogo", "Comissão técnica" e "Torcida e diretoria", sem rótulos técnicos desnecessários.
- Dados: separar oficial verificado, fornecedor/comunitário e simulado/estimado. Não apresentar ratings, potencial, força de clube, salários, treinador, árbitro ou estádio como fatos sem fonte e data. Ver `DATA_INTEGRITY_AND_SOURCES.md`.
- Dados reais completos exigem selecionar fornecedor e confirmar licença, cache e redistribuição. A Beta ainda não contém elencos oficiais completos; não declarar que contém.


## Base de dados Brasfoot Next v26 — importação local

- O app possui uma tela "Base de dados" com importador de ZIP via seletor de arquivos Android.
- Compatível com a estrutura do pacote comunitário v26: `clubs/**/club.toml`, `squad.csv`, `crest.png`, `kit.png`, `kit2.png`, `leagues/*.toml` e `state-leagues/*.toml`.
- A importação é feita localmente, sem API/chave, e persiste metadados, elenco e escudos no armazenamento privado do app.
- A tela permite navegar por clubes, buscar por nome/país, abrir elenco e consultar estádio/capacidade/treinador informados no pacote; outra aba lista ligas nacionais e estaduais, divisões, quantidade de clubes, turno/returno e rebaixamento.
- Não interpretar potencial 0–10 como overall atual. O CSV da fonte não contém rating atual independente. Também não há cadastro de árbitros no pacote; não inventar designações.
- 446 nomes vazios permanecem sem nome; 16 clubes sem escudo continuam sem imagem. A base não contém retratos individuais de jogadores nem árbitros.
- Fonte: pacote comunitário Brasfoot Next v26, CC BY-SA 4.0. Preservar atribuição e compartilhar adaptações sob a mesma licença; marcas e escudos de terceiros podem ter direitos adicionais.
- Importação não significa que o banco tenha sido validado no Brasfoot Mobile. Não copiar código, telas, ícones proprietários ou recursos do APK comercial; usar o jogo apenas como referência funcional/UX.


## Referência funcional do Brasfoot 26/27 — revisão do APK anexado

- Revisão estática registrada em `BRASFOOT_APK_REVIEW.md`.
- O APK revela módulos próprios de calendário, resultados, classificação, campeões, histórico, convocação, perfil/edição de atleta, ranking de técnicos, táticas salvas, estádio, finanças, juniores, fim de temporada e saves.
- O APK também contém extensos recursos de nomes por país e arquivos binários de clubes; não foram copiados para evitar reutilização de conteúdo proprietário sem licença verificada.
- O Football Intelligence adotou nesta etapa: estatísticas de carreira dos atletas, marcadores/assistentes nas partidas, perfis estatísticos e rankings de artilheiros/assistências/média.
- Os números passam a ser calculados pelo motor do Football Intelligence; não são estatísticas oficiais nem importadas do Brasfoot.
- Próximas oportunidades: histórico e palmarés de clube/treinador, encerramento anual, presets táticos, convocações, competições continentais, gestão detalhada de estádio e slots de save.


## Critério obrigatório de identidade e autenticidade dos dados

- Um clube só pode ser selecionável como clube real se vier de uma base importada ou fonte verificada, com país/competição/temporada e proveniência registrados. A lista demonstrativa fixa de oito clubes não pode ser tratada como universo real nem sustentar uma temporada oficial.
- Um atleta real só pode aparecer se o registro vier de uma fonte comunitária/licenciada ou de fornecedor autorizado. Preservar nome, clube, posição e temporada da fonte; não preencher lacunas com um nome aleatório.
- Quando a base não tiver atleta suficiente para completar elenco, o motor pode criar atleta SIMULADO, mas precisa gerar nome e perfil coerentes com país/região, faixa etária, posição, nível competitivo, clube e contexto da temporada. Identidade estável por ID; não repetir nomes de forma que misture estatísticas.
- Não atribuir a um atleta simulado a identidade de atleta real nem usar nomes extraídos do APK comercial. Não inventar treinador, árbitro, estádio ou competição como se fossem reais.
- O clube real e a competição real não devem ser clonados com tabela fictícia sem aviso. Se não houver calendário/regulamento real verificável, a carreira deve declarar explicitamente que aquela edição é uma competição simulada.
- Cada objeto de dados precisa de sourceType (official/provider/community/simulated), sourceName, sourceSeason, updatedAt e um identificador estável. A UI deve mostrar a origem no perfil/detalhe e permitir filtrar dados simulados.
- Ausência de dados deve ser apresentada como ausência. O motor pode criar conteúdo original, mas nunca falsificar a proveniência.

## Pré-lançamento — definição de pronto para concluir temporadas

O pré-lançamento não está aprovado até que o fluxo completo seja validado em CI e em instalação Android:
1. Iniciar carreira com clube e elenco importados, sem clubes ou jogadores reais inventados.
2. Se faltar elenco, completar com atletas simulados identificados e gerados por regras determinísticas do próprio motor; persistir identidade e atributos em save/reload.
3. Jogar todas as rodadas da liga e fases da copa; calendário, classificação, artilharia, assistências, suspensões e finanças devem refletir cada partida.
4. Encerrar temporada uma única vez, calcular campeão/vice, acesso/rebaixamento quando aplicável, vagas continentais quando houver regra configurada, prêmios, aposentadorias, contratos e objetivos da diretoria.
5. Criar a temporada seguinte sem apagar histórico, palmarés, estatísticas de carreira ou contratos; renovar calendário, competições, elenco e orçamento de forma coerente.
6. Táticas salvas, substituições efetivas, limite de substituições, lesões, cartões e suspensões precisam afetar o motor e o elenco disponível.
7. Save slots independentes e migração de saves antigos; validar criação, salvamento, encerramento, recarga e continuidade.
8. Telas de calendário, competições/regras, tabela, resultados, histórico, premiações, perfil de atleta, ranking, clube, estádio, finanças, mercado, base, comissão técnica, imprensa, torcida/diretoria e caixa de entrada devem ter estados vazios e ações reais — não apenas atalhos sem efeito.

## Oportunidades identificadas na revisão funcional do Brasfoot

- Histórico/palmarés de clube e treinador; linha do tempo por temporada.
- Encerramento anual com premiações, aposentadorias, contratos, objetivos e balanço financeiro.
- Presets táticos com nome, formação, abordagem, pressão e instruções recuperáveis.
- Convocações/seleções somente quando houver pool de atletas e regra configurada.
- Competições continentais com qualificação derivada de regulamentos, sem vagas inventadas.
- Estádio: preço por setor, ocupação, receitas, obras, capacidade e impacto de gramado.
- Save slots, desafios e dificuldade.
- Estatísticas de carreira e ranking com IDs estáveis; não depender apenas de nomes.

## Correção de qualidade do motor reativo

- A autoria de gols usa interpolação real do nome no texto do evento (não texto literal com placeholder).
- Chance de gol do clube não pode acessar uma lista vazia de finalizadores; sem atleta elegível, registra chance desperdiçada e não inventa marcador.
- O teste de partida deve validar evento de gol com autor e execução sem elenco elegível.


## Implementação do catálogo brasileiro 2027 (22/12/2026)
- [x] Catálogo de 160 clubes nacionais (20 Série A, 20 Série B, 24 Série C, 96 Série D), com divisão/UF e referência de origem.
- [x] Catálogo dos 128 classificados à Copa do Brasil 2027 com fase de entrada e UF, conforme PDF da CBF; sujeito à confirmação de participação.
- [x] Carreira deixa de usar a lista fixa de oito clubes; calendário de A/B em turno e returno, primeira fase da C em turno único e grupo de seis na D marcado como provisório até REC.
- [x] Elencos comunitários v26 podem ser associados ao clube por correspondência normalizada; rating fica explicitamente estimado e fonte comunitária visível.
- [x] Ausência de elenco gera atletas com nomes originais plausíveis do motor, identidade sem colisões dentro do elenco e etiqueta SIMULADO.
- [x] Capacidade de estádio não é inventada; expansão fica bloqueada enquanto não houver dado verificável.
- [ ] Conectar a Copa do Brasil oficial de 128 participantes ao chaveamento e regras de entrada por fase.
- [ ] Implementar a segunda fase e final da Série C conforme REC 2027.
- [ ] Implementar calendário/regulamento oficial da Série D após publicação do REC; não usar grupos provisórios como se oficiais fossem.
- [ ] Integrar estadual, copas regionais e continental com participantes/regulamentos documentados.
- [ ] Implementar encerramento completo da temporada, promoção/rebaixamento, premiações, palmarés e transição para 2028.
