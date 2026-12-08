# ADR: MinhaVoz

Cada decisão tem registro próprio e pode mudar sem afetar as outras. Todos os registros estão como **Proposto** até o piloto com o paciente confirmar ou corrigir as escolhas.

| ADR | Decisão | Status |
| :--- | :--- | :--- |
| ADR-001 | Android nativo com Kotlin e Jetpack Compose | Proposto |
| ADR-002 | Cartões em JSON nos assets, atrás de uma interface de repositório | Proposto |
| ADR-003 | Text-to-Speech pt-BR garantido, verificação de voz e evolução para gravações da família | Aceito |
| ADR-004 | Importacao local de voz da familia com previa e confirmacao | Proposto para validacao no aparelho |

Data de todos os registros: 2026-10-07. Decisor: Equipe MinhaVoz.

---

## ADR-001: Android nativo com Kotlin e Jetpack Compose

### Contexto

O app MinhaVoz é uma ferramenta de apoio à comunicação de uma pessoa com afasia expressiva após AVC, em ambiente doméstico. O app depende de controle direto do áudio do sistema (canais, volume, foco) e deve funcionar sem internet. Não há autenticação, sincronização nem servidor.

### Decisão

Desenvolver em Kotlin com Jetpack Compose, apenas para Android. O app não declara permissão de internet. O `minSdk` será definido pelo aparelho do paciente (questão OQ-03 do PRD). Modelo e versão do Android do aparelho entram neste registro assim que forem conhecidos.

### Alternativas consideradas

* **Flutter ou React Native.** Rejeitadas. O áudio exige acesso direto a `AudioManager`, `AudioAttributes` e `TextToSpeech`. Plugins de terceiros acrescentam uma camada que pode quebrar com novas versões do Android.
* **Aplicativo web (PWA).** Rejeitada. O controle de canais de áudio e a fixação de tela ficam limitados.

### Consequências

* Positivas: acesso determinístico às APIs de áudio, interface adaptável com pouco código, custo zero de infraestrutura.
* Negativas: sem versão para iOS. Aceitável, porque o aparelho do paciente é Android.
* O app depende de bateria, volume e do aparelho estar ao alcance. Esses riscos são tratados pela rotina diária do PRD (seção 8) e pelo plano B em papel, não por software.

### Condição de revisão

Revisar se o paciente trocar de aparelho para um sistema diferente do Android.

---

## ADR-002: Cartões em JSON nos assets, atrás de uma interface de repositório

### Contexto

O MVP tem 8 cartões fixos (6 na grade e 2 na barra). O cadastro de cartões pela família fica para a V2. A v1.0 da documentação adotava Room com banco pré-populado. Para 8 registros imutáveis, isso traz schema, migrações e arquivo de banco sem benefício no MVP.

### Decisão

Guardar os cartões em `cartoes.json` nos assets, lido na abertura com `kotlinx.serialization`. Cada cartão tem: `id`, `rotulo`, `frase`, `pictograma`, `corFundo`, `corTexto`, `urgencia`, `arquivoVoz` e `posicao`.

O app acessa os cartões por uma interface `CartaoRepository`. No MVP a implementação lê o JSON. Na V2, uma implementação com Room importa o JSON como dados iniciais, sem alterar a interface nem as telas.

### Alternativas consideradas

* **Room desde o MVP.** Rejeitada por ora. O custo de schema e migrações só se paga com o cadastro de cartões.
* **SharedPreferences.** Rejeitada. Não representa bem dados estruturados.

### Consequências

* Positivas: menos código, menos pontos de falha, estrutura de dados legível e revisável pela fonoaudióloga.
* Negativas: a V2 exige uma implementação nova do repositório. O custo fica pequeno, porque a interface já existe.

### Condição de revisão

Adotar Room quando o cadastro de cartões entrar no escopo.

---

## ADR-003: Text-to-Speech pt-BR garantido, verificação de voz e evolução para gravações da família

### Contexto

O paciente precisa ser entendido e ouvido em outros cômodos mesmo sem a presença física imediata de um cuidador. A versão 0.1.0 e os testes iniciais apontaram a necessidade de síntese sonora imediata e determinística, sem depender de arquivos de gravação pré-existentes para frases padrão ou editadas. Ao mesmo tempo, gravações da voz de familiares agregam identidade afetiva e conforto ao paciente.

### Decisão

1. **Motor de Síntese:** Text-to-Speech (TTS) nativo do Android com voz pt-BR (`Locale("pt", "BR")`) que nao exige rede. O motor pode levar ate 10 segundos para inicializar. Nesse intervalo, somente o pedido mais recente fica pendente; FECHAR cancela o pedido. Falha ou ausencia de voz offline aparece no diagnostico, sem promessa de fala imediata.
2. **Verificação de Recursos de Voz:** Inspecção na inicialização (`VerificadorRecursosVoz`) para checar a presença do pacote de idioma pt-BR e integridade dos recursos, com diagnóstico visual no modo cuidador.
3. **Plano B com Gravações nos Assets:** Suporte a arquivos `.ogg` nos assets para reprodução opcional ou fallback quando o motor TTS apresentar degradação.
4. **Visão de Futuro (Voz Familiar):** Suporte à gravação e substituição da voz sintética por áudios gravados por parentes e cuidadores diretamente nos cartões personalizados, conferindo identidade própria à fala do aplicativo.
5. **Canais e Urgência:** Cartões normais em `USAGE_MEDIA`. Cartões urgentes em `USAGE_ALARM`, elevando o volume antes do alerta e da frase. Sao tres emissoes com intervalo de 20 segundos, conforme RF-05. O volume anterior retorna apos a conclusao da ultima frase ou ao cancelar. A tela urgente permanece aberta ate fechamento manual. O TTS tem prazo de conclusao de 30 segundos, com falha indicada no diagnostico.
6. **Comportamento com Volume Mudo:** O aplicativo monitora o estado de volume de mídia e emite alertas diagnósticos caso o som esteja mutado.

### Implementacao e verificacao do audio

* Referencia de API: Android SDK 35 (`TextToSpeech`, `Voice`, `UtteranceProgressListener`, `MediaPlayer` e `AudioManager`), mantendo Android 26 como minimo. Testes dos adaptadores usam Robolectric 4.14.1 com Android 34.
* `alerta_urgente.ogg` e um sinal original gerado para o projeto: mono, 44.100 Hz, 0,9 segundo, tres pulsos de 3 kHz com envelope suave de 120 ms, iniciando em 0, 300 e 600 ms. Distribuido sob a licenca MIT do projeto. Nao depende do TTS.
* Uma emissao toca primeiro o alerta, depois a gravacao do cartao ou a frase via TTS. Falha do alerta permite continuar com a frase; falha assincrona da gravacao aciona o TTS. Cancelamento invalida callbacks antigos.
* O diagnostico observa o estado do TTS e alteracoes das configuracoes de volume, sendo renovado tambem ao voltar para o app. A inscricao e cancelada junto ao ViewModel.
* Os arquivos de voz familiar continuam opcionais e nao estao incluidos. Sem gravacao e sem voz pt-BR offline instalada, a frase nao pode ser falada. O alerta urgente local permanece disponivel.
* Audibilidade, volume efetivo, roteamento Bluetooth e comportamento sob Nao Perturbe precisam de verificacao no aparelho. Os testes automatizados nao aprovam esses cenarios fisicos.

### Alternativas consideradas

* **Apenas áudio gravado.** Rejeitada. Inviabiliza a edição dinâmica de frases e a criação ágil de novos cartões.
* **Notificação do sistema.** Rejeitada. Fica sujeita a filtros de Não Perturbe e requer telas adicionais.

### Consequências

* Positivas: funcionamento imediato "out of the box", independência de gravação humana para vocabulário inicial ou frases editadas, e caminho evolutivo claro para voz familiar nos cartões customizados.
* Negativas: dependência do mecanismo de TTS do Android estar com dados em português do Brasil instalados (mitigado pela verificação defensiva ao iniciar).

---

## ADR-004: Importacao local de voz da familia

Data: 2026-11-24. Escopo autorizado: importacao nos oito cartoes existentes, sem gravacao por microfone.

### Decisao

* Usar o seletor nativo de documentos, pedindo arquivos locais, com AndroidX Activity 1.9.3 e APIs Android SDK 35 disponiveis desde o minimo Android 26. Nao solicitar permissao ampla de armazenamento, microfone ou internet.
* Copiar para cache privado, limitar a leitura a 5.000.000 bytes e inspecionar uma trilha de audio com `MediaExtractor` e a duracao com `MediaMetadataRetriever`. Aceitar MP3, AAC/M4A, Vorbis/OGG e Opus/OGG de ate 15 segundos. A previa precisa terminar sem erro antes de habilitar a confirmacao.
* Apos confirmar, mover a copia para `noBackupFilesDir`. Referencias internas usam nomes aleatorios, sem guardar o nome pessoal do arquivo nem aceitar caminhos livres. Arquivos importados nao entram no repositorio, assets de teste ou backup automatico. O usuario conserva os originais; desinstalar remove as copias.
* Reutilizar `arquivo_voz` no banco Room 2.6.1. Nao ha alteracao de esquema. A associacao usa uma atualizacao parametrizada condicionada ao ID e a frase vista na previa, impedindo salvar audio para um texto que mudou.
* Salvar a mesma frase preserva a gravacao; uma frase diferente limpa a associacao na mesma operacao SQLite. A limpeza de copias nao referenciadas ocorre depois. Falhas de importacao e cancelamento mantem o cartao anterior.
* Reproducao e diagnostico resolvem tanto assets quanto referencias internas. A previa usa o canal de midia sem disparar alarme nem elevar volume; sair do app interrompe a previa. Os cartoes urgentes mantem a sequencia de alerta e voz.

### Consequencias e limites

O fluxo e Escolher audio, Ouvir previa e Usar neste cartao. A confirmacao permanece bloqueada ate a previa terminar, aplicando a Lei de Hick e a Regra do Pico e do Fim. Erros mantem o contexto e explicam os limites, conforme a Lei de Postel. Leitura e persistencia da importacao ficam fora da thread da interface, com indicador de atividade, conforme o Limiar de Doherty.

Nao ha transcodificacao, corte, gravacao por microfone ou normalizacao automatica. Arquivos cujo codec nao seja reproduzivel no aparelho sao recusados na previa. A correspondencia entre o conteudo falado e o texto e confirmada pelo cuidador, sem reconhecimento de fala.

Antes da entrega final, testar no aparelho a selecao, o audio, TalkBack, fonte ampliada e os casos TC-35 a TC-38. Os testes automatizados usam dados ficticios e nao aprovam a audibilidade fisica.
