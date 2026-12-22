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
