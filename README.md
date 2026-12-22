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