# Revisão funcional do APK Brasfoot 26/27

## Fonte analisada
- Arquivo analisado: APK Android anexado pelo usuário (`base.apk`).
- Identificação interna observada: namespace de classes `com.brasfoot.v2020`; strings internas incluem o rótulo `Brasfoot 26_27`.
- O APK contém duas unidades DEX, recursos Android compilados e aproximadamente 2.900 entradas ZIP.
- O pacote contém 221 arquivos de nomes por país, 221 arquivos de sobrenomes por país, uma lista brasileira adicional `ok_bra.txt` com cerca de 37 mil linhas e aproximadamente 1.000 arquivos binários de clubes em 39 diretórios nacionais.
- Os arquivos `.ban` são recursos binários proprietários/sem formato documentado; não foram reutilizados.
- A inspeção foi estática (inventário de APK, recursos e identificadores de telas/classes). Não foi executada uma sessão interativa do APK em emulador, portanto não se afirma que cada fluxo foi testado em runtime.

## Organização funcional observada no APK
Os nomes de classes e recursos identificam áreas próprias para:
- Calendário, resultados, classificação, campeões e histórico do clube.
- Seleção de país/clubes, seleção nacional e convocações.
- Elenco, escalação, edição de jogador, perfil de atleta e substituições.
- Perfil do treinador, convites/propostas e ranking de técnicos.
- Táticas salvas e diálogo de configuração tática.
- Estádio, ampliação e capacidade.
- Finanças, empréstimos financeiros, receitas, patrocínio, salários e venda de atletas.
- Juniores/categorias de base.
- Mercado: compra, venda, empréstimo e devolução de jogadores.
- Encerramento de temporada, aposentadoria, prêmios/conquistas e salvamentos.
- Competições continentais identificadas por recursos (AFC, CAF, CONCACAF, OFC e Conference League).

## Oportunidades adotadas no Football Intelligence
1. **Perfil de atleta com carreira estatística:** jogos, gols, assistências, média de desempenho, disciplina, contrato, salário e valor de mercado.
2. **Artilharia e rankings do elenco:** artilheiros, assistências e melhor média, com acesso ao perfil.
3. **Relato de partida com autoria:** eventos de gol passam a identificar marcador e, quando gerada, assistência; partidas concluídas atualizam os números do atleta.
4. **Preservação da gestão já planejada:** calendário, classificação, competições, estádio, finanças, base, transferências, empréstimos, técnico e carreira permanecem como módulos separados.

## Regras de integridade e propriedade intelectual
- O APK foi usado como referência de arquitetura funcional e descoberta de oportunidades, não como fonte para copiar código, layouts, strings extensas, ícones, imagens, arquivos binários ou base proprietária.
- Os arquivos de nomes e recursos `.ban` do APK não foram copiados para o Football Intelligence. Sua licença/condições de redistribuição não foram verificadas.
- A base Brasfoot Next comunitária v26 permanece uma fonte distinta e deve conservar sua atribuição/licença CC BY-SA 4.0, com verificação separada dos direitos de escudos e marcas.
- Os jogadores atualmente gerados na carreira continuam marcados como simulados. Estatísticas de carreira são produzidas pelo nosso motor e não representam dados reais do Brasfoot.
- O APK aparenta conter conteúdo de clubes de várias regiões; isso não substitui uma validação de elenco, temporada ou licenciamento oficial para cada clube.

## Próximas oportunidades ainda não implementadas
- Histórico de temporadas e palmarés por clube e treinador.
- Tela de encerramento anual com premiações, aposentadorias, renovações e objetivos da diretoria.
- Presets táticos salvos e editor de instruções.
- Gestão de convocação/seleção nacional.
- Competições continentais com regras e qualificações próprias.
- Mais profundidade em estádio (preço de ingresso, qualidade/setores, obras e impacto de público).
- Save slots e editor opcional, separados do fluxo de carreira padrão.
- Atribuição de árbitros somente quando houver fonte verificável; o APK não foi usado para importar árbitros.
