# Changelog

Todas as alterações notáveis neste projeto serão documentadas neste arquivo.

O formato é baseado no [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/),
e este projeto adere ao [Versionamento Semântico](https://semver.org/lang/pt-BR/).

## [Unreleased]

### Adicionado
- Portao de qualidade `bin/check` usado pelo CI: detekt 1.23.8 com baseline, piso de cobertura de 66% com Kover 0.9.11, limite de 500 linhas por arquivo e varredura de segredos com gitleaks 8.30.1.
- Importacao de voz da familia nos oito cartoes pelo modo cuidador, com seletor Android, previa e confirmacao.
- Validacao de audio MP3, M4A/AAC e OGG de ate 15 segundos e 5 MB, com copias privadas excluidas do backup automatico.
- Troca da gravacao e retorno a voz sintetica; editar a frase invalida a gravacao anterior sem alterar o esquema Room.

### Corrigido
- Preservacao da fala mais recente enquanto o TTS inicializa, com cancelamento ao fechar e diagnostico de falha.
- Selecao de voz pt-BR offline e limites de espera de 10 segundos para inicializacao e 30 segundos para conclusao da fala.
- Alerta urgente local com tres pulsos antes de cada frase; volume de alarme restaurado somente ao terminar a ultima emissao.
- Atualizacao do diagnostico de voz e volume de midia sem reiniciar o aplicativo.
- Disponibilidade do esquema Room nos assets da variante release para os testes com Robolectric.
- Registro do host Compose somente no ambiente de testes, permitindo executar os testes de UI em release sem adicionar uma Activity de teste ao aplicativo de producao.

## [0.2.0] - 2026-10-30

### Adicionado
- Persistencia local duravel com Room e SQLite para o catalogo de cartoes (ADR-002 V2).
- Entidade CartaoEntity, DAO CartaoDao e RoomCartaoRepository com pre-povoamento transparente a partir de assets JSON.
- Contrato estendido em CartaoRepository com suporte a atualizarFrase, salvar e remover.
- Testes unitarios isolados com FakeCartaoDao cobrindo persistencia, mutacao e povoamento inicial.
- Testes de integracao com SQLite in-memory via Robolectric para o CartaoDao, validando integridade relacional, consultas da grade/barra fixa, transacoes em lote e concorrencia sob corrotinas.
- Painel protegido do Modo Cuidador acessivel por toque longo de 3 segundos no canto superior esquerdo (RF-08, TC-27).
- VerificadorRecursosVoz com inspecao defensiva de arquivos de audio gravados e motor TTS pt-BR ao iniciar (RF-09, TC-20).
- Teste sonoro individual para cada cartao e visualizacao de parametros operacionais do sistema no Modo Cuidador.
- Edicao de frases faladas dos cartoes diretamente pelo painel do Modo Cuidador, com persistencia duravel no Room.
- Exibicao dos creditos de licenciamento dos pictogramas ARASAAC (CC BY-NC-SA) no Modo Cuidador (Secao 12 do PRD).
- Testes automatizados de UI em Compose com MainTestClock cobrindo toque longo de 800 ms e debounce de 1500 ms.
- Configuracao do Dependabot (.github/dependabot.yml) para monitoramento semanal de Gradle e GitHub Actions.

### Modificado
- Regra de fechamento dos cartoes de urgencia: mantidos abertos com alerta sonoro continuo ate fechamento manual explicito (removido auto-close temporizado para chamados criticos).
- Pre-povoamento inteligente no Room: insere apenas IDs ausentes, preservando edicoes customizadas de frases pelo cuidador.
- Dispatchers.IO obrigatorio nas operacoes de banco de dados para evitar violacao de main thread.
- Versao da aplicacao atualizada para 0.2.0 no build.gradle.kts.

### Seguranca
- Ativacao de exportSchema no Room e teste formal de integridade com MigrationTestHelper, proibindo destruicao de dados em atualizacoes.
- Higienizacao completa de dados sensiveis e identificadores pessoais em toda a pasta docs/.

## [0.1.0] - 2026-10-08

### Adicionado
- Scaffold inicial Android com Kotlin e Jetpack Compose (ADR-001).
- Catálogo de 8 cartões em JSON nos assets com desserialização defensiva imutável (ADR-002).
- Grade principal 2x3 fixa e barra inferior com cartões SIM e NÃO sem rolagem (RF-01).
- Visualização de cartão em tela cheia com rótulo em 72 sp e botões REPETIR e FECHAR de 96 dp (RF-03).
- Bloqueio de repetição de 1,5 s (RF-06) e temporizador de fechamento automático de 60 s para cartões normais (RF-03).
- Ativação de cartões urgentes por toque longo de 800 ms com barra de progresso visual (RF-02) e feedback tátil (RF-07).
- Pictogramas vetoriais SVG de alto contraste para todos os 8 cartões do MVP.
- Scripts operacionais padronizados e idempotentes: bin/setup, bin/test e bin/deploy.
- Pipeline de integração contínua (CI) no GitHub Actions com execução de testes e linter headless.
