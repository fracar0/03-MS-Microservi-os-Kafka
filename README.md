# Órbita Telecom | Plataforma de Atendimento

Sistema de chamados de uma operadora de internet, feito com quatro microsserviços independentes que conversam por mensageria. Um cliente abre um chamado, o sistema decide se ele é técnico ou financeiro, e o setor responsável recebe o caso pelo Apache Kafka para completar os dados do atendimento.

Disciplina de Microserviços (ESPM), atividade MS-AV-03 (Kafka).

## 1. Visão geral

```
                          POST /api/chamados
   Cliente  ───────────────────────────────────►  ticket-service (MS1, porta 9001)
                                                    │  grava chamado + histórico + evento (mesma transação)
                                                    │  o relay publica o evento no Kafka
                                                    ▼
                                    ┌───────────────────────────────┐
                                    │        Apache Kafka           │
                                    │  chamado-tecnico              │
                                    │  chamado-financeiro           │
                                    └───────┬───────────────┬───────┘
                                            ▼               ▼
                          technical-service (MS2, 9002)   financial-service (MS3, 9003)
                          H2 próprio, PUT/GET técnico     H2 próprio, PUT/GET financeiro

   config-server (MS4, porta 9000) entrega porta, Kafka e H2 para os três serviços acima.
```

| Serviço | Porta | Papel | Banco |
|---|---|---|---|
| config-server (MS4) | 9000 | Spring Cloud Config, entrega a configuração dos demais | nenhum |
| ticket-service (MS1) | 9001 | Recebe os chamados, triagem por categoria, histórico e fechamento | H2 próprio |
| technical-service (MS2) | 9002 | Consome `chamado-tecnico` e guarda o diagnóstico técnico | H2 próprio |
| financial-service (MS3) | 9003 | Consome `chamado-financeiro` e guarda os dados da fatura | H2 próprio |

Os serviços **não compartilham código nem banco**. O que os une é apenas o formato JSON da mensagem no Kafka. Cada consumidor tem a sua própria cópia da classe do envelope.

## 2. Tecnologias

* Java 21 e Maven (projeto multimódulo, o POM pai só fixa versões)
* Spring Boot 3.5.16 e Spring Cloud 2025.0.3
* Spring Kafka, Spring Data JPA, Flyway e banco H2 em arquivo
* Testes com JUnit 5, AssertJ, Mockito, Awaitility, MockMvc e `@EmbeddedKafka`

## 3. Estrutura do repositório

```
orbita-atendimento/
├── pom.xml                  POM pai (só versões, nenhum código compartilhado)
├── docker-compose.yml       Apache Kafka em modo KRaft
├── requisicoes.http         exemplos de chamadas para todos os endpoints
├── config-server/           MS4, a pasta src/main/resources/repositorio guarda as configurações
├── ticket-service/          MS1, arquitetura hexagonal (portas e adaptadores)
├── technical-service/       MS2, arquitetura em camadas (controlador, serviço, mapeador, repositório)
└── financial-service/       MS3, arquitetura em camadas
```

## 4. Como executar, passo a passo

Os pré-requisitos são Java 21, Maven 3.9 ou superior e Docker com o plugin Compose.

**Passo 1. Subir o Kafka**

```bash
docker compose up -d
docker compose ps        # espere o STATUS ficar "healthy"
```

**Passo 2. Compilar e testar tudo**

```bash
mvn clean verify
```

Os testes não precisam do Kafka do Docker nem do config-server, porque usam um broker embutido e uma configuração própria de teste. Para pular os testes, use `mvn clean package -DskipTests`.

**Passo 3. Subir os serviços, nesta ordem**

O config-server precisa vir primeiro. Os demais ficam tentando por até 30 segundos até ele responder, então um pequeno atraso não causa erro. Use um terminal para cada serviço, sempre a partir da raiz do repositório.

```bash
java -jar config-server/target/config-server-1.0.0.jar
java -jar ticket-service/target/ticket-service-1.0.0.jar
java -jar technical-service/target/technical-service-1.0.0.jar
java -jar financial-service/target/financial-service-1.0.0.jar
```

Os bancos H2 são criados na pasta `dados/` do diretório onde cada comando foi executado. Para começar do zero, pare os serviços e apague essa pasta.

**Passo 4. Conferir se está tudo de pé**

```bash
curl http://localhost:9001/actuator/health
curl http://localhost:9002/actuator/health
curl http://localhost:9003/actuator/health
```

**Passo 5. Abrir um chamado de cada tipo**

```bash
curl -X POST http://localhost:9001/api/chamados -H "Content-Type: application/json" -d '{
  "nomeCliente": "Marina Alves",
  "email": "marina.alves@exemplo.com",
  "telefone": "(11) 91234-5678",
  "categoria": "TECNICO",
  "descricao": "Sem sinal de internet desde ontem à noite, a luz do modem está vermelha."
}'

curl -X POST http://localhost:9001/api/chamados -H "Content-Type: application/json" -d '{
  "nomeCliente": "Caio Lima",
  "email": "caio.lima@exemplo.com",
  "telefone": "11987654321",
  "categoria": "FINANCEIRO",
  "descricao": "Fui cobrado duas vezes na fatura de novembro e quero o estorno."
}'
```

Copie o `id` devolvido e consulte no serviço do setor, depois complete os dados com PUT. O arquivo `requisicoes.http` já traz tudo pronto para o IntelliJ ou para a extensão REST Client do VS Code.

```bash
curl http://localhost:9002/api/chamados/tecnico/<id-do-chamado-tecnico>
curl -X PUT http://localhost:9002/api/chamados/tecnico/<id-do-chamado-tecnico> \
  -H "Content-Type: application/json" \
  -d '{"tipoConexao":"FIBRA","velocidadeContratada":500,"velocidadeInformada":0,"possuiSinal":false,"enderecoInstalacao":"Rua das Acácias, 120, apto 42"}'
```

## 5. Endpoints

### ticket-service (porta 9001)

| Método | Caminho | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| POST | `/api/chamados` | Abre um chamado | 201 com `Location` | 400, 503 |
| GET | `/api/chamados/{id}` | Consulta um chamado | 200 | 400, 404 |
| GET | `/api/chamados` | Lista chamados, filtros opcionais `categoria` e `status` | 200 | 400 |
| GET | `/api/chamados/{id}/historico` | Linha do tempo do chamado | 200 | 404 |
| POST | `/api/chamados/{id}/fechamento` | **Extensão.** Fecha o chamado, corpo opcional `{"motivo": "..."}` | 200 | 404, 409 |

Corpo do POST, todos os campos são obrigatórios.

| Campo | Regra |
|---|---|
| `nomeCliente` | de 3 a 120 caracteres |
| `email` | formato de e-mail válido, até 254 caracteres |
| `telefone` | telefone brasileiro com DDD, guardado normalizado como `+55DDNNNNNNNNN` |
| `categoria` | `TECNICO` ou `FINANCEIRO` |
| `descricao` | de 10 a 1000 caracteres |

O chamado nasce com `status` `ABERTO` e `dataAbertura` preenchida pelo servidor.

### technical-service (porta 9002)

| Método | Caminho | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| PUT | `/api/chamados/tecnico/{id}` | Preenche ou substitui o diagnóstico técnico | 200 | 400, 404, 409 |
| GET | `/api/chamados/tecnico/{id}` | Consulta um chamado técnico | 200 | 400, 404 |
| GET | `/api/chamados/tecnico` | Lista os chamados, filtro opcional `necessitaVisita` | 200 | 400 |

Corpo do PUT.

| Campo | Regra |
|---|---|
| `tipoConexao` | obrigatório, `FIBRA`, `RADIO` ou `CABO` |
| `velocidadeContratada` | obrigatório, inteiro de 1 a 10000 (Mbps) |
| `velocidadeInformada` | obrigatório, inteiro de 0 a 20000 (Mbps) |
| `possuiSinal` | obrigatório, `true` ou `false` |
| `enderecoInstalacao` | texto de até 200 caracteres, obrigatório quando há visita técnica |
| `necessitaVisita` | opcional, se omitido o serviço calcula |

### financial-service (porta 9003)

| Método | Caminho | Descrição | Sucesso | Erros |
|---|---|---|---|---|
| PUT | `/api/chamados/financeiro/{id}` | Preenche ou substitui os dados da fatura | 200 | 400, 404, 409 |
| GET | `/api/chamados/financeiro/{id}` | Consulta um chamado financeiro | 200 | 400, 404 |
| GET | `/api/chamados/financeiro` | Lista os chamados, filtro opcional `pago` | 200 | 400 |

Corpo do PUT.

| Campo | Regra |
|---|---|
| `numeroFatura` | obrigatório, de 3 a 30 caracteres entre letras, números e hífen (guardado em maiúsculas) |
| `valorFatura` | obrigatório, maior que zero, até 999999.99 e no máximo 2 casas decimais |
| `dataVencimento` | obrigatória, formato `yyyy-MM-dd` |
| `dataPagamento` | opcional, formato `yyyy-MM-dd` |
| `formaPagamento` | `PIX`, `BOLETO` ou `CARTAO`, obrigatória quando há `dataPagamento` |

### Formato dos erros

Todos os serviços respondem erros no mesmo formato.

```json
{
  "momento": "2026-12-06T22:19:42.241Z",
  "status": 400,
  "codigo": "CORPO_ILEGIVEL",
  "mensagem": "Há um valor inválido no corpo da requisição",
  "caminho": "/api/chamados/financeiro/d9add5d3-1cfc-48b5-a100-8d79f06c2302",
  "violacoes": [
    { "campo": "formaPagamento", "problema": "valor inválido, os valores aceitos são PIX, BOLETO, CARTAO" }
  ]
}
```

O campo `codigo` serve para programas, a `mensagem` serve para pessoas, e `violacoes` lista cada campo com problema.

| Status | Quando acontece |
|---|---|
| 201 | Chamado criado |
| 200 | Consulta, listagem, atualização ou fechamento feitos |
| 400 | Campo inválido, JSON quebrado, valor de enum desconhecido, id que não é UUID, regra de negócio violada |
| 404 | Chamado inexistente ou endereço inexistente |
| 409 | Chamado já fechado, ou duas atualizações simultâneas no mesmo chamado |
| 503 | O banco de dados do serviço está indisponível |

## 6. Decisões de projeto

### 6.1 Por que o ticket-service usa o padrão outbox

Gravar no banco e publicar no Kafka são duas operações em sistemas diferentes, e não existe transação que cubra as duas. Se o serviço gravasse o chamado e o Kafka estivesse fora do ar, o chamado ficaria sem destino, e se publicasse antes de gravar, o setor receberia um chamado que não existe.

A solução foi gravar, **na mesma transação** do banco, o chamado, o histórico `ABERTO` e uma linha na tabela `saida_evento`. Um processo interno chamado relay lê essa tabela a cada 500 ms, publica no Kafka e só então marca a linha como enviada e registra `ENCAMINHADO` no histórico. A entrega é pelo menos uma vez, e por isso os consumidores foram feitos idempotentes. Como efeito colateral, abrir um chamado não depende de o Kafka estar de pé.

### 6.2 Arquitetura de cada serviço

O ticket-service usa arquitetura hexagonal. O domínio (`Chamado`, `Telefone`) não conhece Spring nem banco. As portas de entrada e de saída são interfaces, e os adaptadores de REST, JPA e Kafka as implementam. Os outros dois serviços usam camadas simples (controlador, serviço, mapeador, repositório), com DTOs separados das entidades, porque são serviços menores e essa estrutura basta.

### 6.3 O envelope da mensagem

Em vez de enviar só `id`, `nomeCliente` e `descricao`, a mensagem carrega um envelope.

```json
{
  "eventId": "6f1c...",
  "tipo": "CHAMADO_ENCAMINHADO",
  "versao": 1,
  "ocorridoEm": "2026-03-10T12:00:00Z",
  "origem": "ticket-service",
  "payload": { "id": "...", "nomeCliente": "...", "descricao": "..." }
}
```

O `eventId` permite a idempotência, o `tipo` e a `versao` permitem evoluir o contrato sem quebrar consumidores antigos, e o `payload` guarda os três campos exigidos pelo enunciado. A chave da mensagem é o id do chamado, o que garante a ordem das mensagens do mesmo chamado na mesma partição. Os cabeçalhos `tipo-evento`, `id-do-evento`, `correlation-id` e `origem` ajudam na depuração. Os serializadores são declarados de forma explícita (texto), e o JSON é produzido e lido por um codec próprio, sem depender de `type headers` do Spring.

### 6.4 Falhas no consumidor

* **Falha passageira**, como um problema momentâneo no banco, leva até 3 retentativas com espera crescente (500 ms, 1 s e 2 s, limitada a 4 s).
* **Esgotadas as retentativas**, a mensagem vai para o tópico de mensagens mortas `chamado-tecnico.dlt` ou `chamado-financeiro.dlt` e o consumo continua. Uma mensagem problemática nunca trava a fila.
* **Mensagem inválida**, como um JSON quebrado ou um tipo desconhecido, não adianta repetir, então vai direto para a DLT sem retentativas.
* **Idempotência em duas camadas.** O `eventId` já processado é ignorado (tabela `evento_processado`), e um evento novo para um chamado que já existe não sobrescreve nada. Assim, um reenvio nunca desfaz o que um PUT gravou.
* O commit do offset é feito por registro, depois de processar.

### 6.5 Estratégia do config-server

O config-server usa o perfil `native`, lendo arquivos da própria pasta `config-server/src/main/resources/repositorio`. Existe um `application.yml` com o que é comum a todos (endereço do Kafka, JPA, Flyway) e um arquivo por serviço (porta, banco, grupo de consumo, tópicos, retentativas). Para apontar para uma pasta externa, basta definir a variável `CONFIG_REPOSITORIO`, por exemplo `file:/opt/orbita/configuracoes/`.

Cada serviço só carrega no seu `application.yml` o necessário para chegar ao config-server (nome e endereço, que pode ser trocado por `CONFIG_SERVER_URL`). Com `fail-fast` e retentativas ligadas, o serviço espera o config-server em vez de subir com configuração errada. Foi usado apenas o perfil padrão, porque todos os serviços rodam no computador local e só o Kafka roda no Docker.

### 6.6 Modelagem do histórico e do fechamento

O histórico é uma tabela de eventos (`ABERTO`, `ENCAMINHADO`, `FECHADO`), de modo que a linha do tempo de um chamado é uma sequência de fatos e nada é sobrescrito. O fechamento é uma extensão, já que o enunciado cita o status `FECHADO` sem dizer como chegar até ele. Fechar um chamado já fechado devolve 409.

### 6.7 Regras de domínio escolhidas

**Telefone.** Aceita formatos como `(11) 91234-5678`, `11912345678` ou `+55 11 91234-5678` e guarda sempre `+55DDNNNNNNNNN`. Celular tem 9 dígitos começando em 9, e fixo tem 8 dígitos começando entre 2 e 5.

**Velocidade informada e contratada (técnico).**

* Sem sinal, a velocidade informada só pode ser 0.
* A velocidade informada não pode passar de 120% da contratada.
* Sem sinal, a visita é obrigatória.
* Havendo visita, o endereço é obrigatório.
* Se `necessitaVisita` não for enviado, o serviço calcula. Há visita quando não existe sinal ou quando a velocidade informada é menor que 50% da contratada.

**Data de pagamento e data de vencimento (financeiro).**

* O pagamento não pode estar no futuro, porque pagamento é um fato que já aconteceu.
* Com `dataPagamento`, a `formaPagamento` é obrigatória. O contrário é aceito, pois o cliente pode ter combinado o meio e ainda não ter pago.
* Pagar depois do vencimento é aceito, pois é o caso comum de fatura em atraso e não um erro.
* Pagar antes do vencimento também é aceito, com limite de 12 meses de antecedência, porque acima disso é quase certamente um erro de digitação.
* A data de hoje é calculada no fuso `America/Sao_Paulo`.

### 6.8 Banco de dados

Cada serviço usa um H2 em arquivo (`./dados/<serviço>`), então os dados sobrevivem a um reinício. O esquema é criado por migrações Flyway e o Hibernate apenas confere se o esquema bate com as entidades, sem alterar nada. As entidades dos serviços MS2 e MS3 têm um campo de versão (bloqueio otimista), de modo que dois PUTs simultâneos no mesmo chamado não se sobrescrevem em silêncio e o segundo recebe 409.

## 7. Ambiguidades do enunciado e como foram resolvidas

| Ponto | Como foi tratado |
|---|---|
| Os dois últimos GET do financeiro dizem "chamado técnico" | Foi considerado erro de cópia, e os endpoints devolvem chamados financeiros |
| O enunciado não diz como fechar um chamado | Foi criado `POST /api/chamados/{id}/fechamento` e documentado como extensão |
| Os serviços MS2 e MS3 têm um `id` próprio? | Não, usam o mesmo id (UUID) do chamado de origem, para o cliente acompanhar o caso nos três serviços |
| O PUT é parcial ou total? | É total para os campos do setor. Os campos `id`, `nomeCliente` e `descricao` pertencem à mensagem original e são ignorados se vierem no corpo |
| O que a mensagem carrega? | Os três campos pedidos, dentro de um envelope com metadados |
| Quando devolver 503? | Quando o banco do próprio serviço está indisponível. O Kafka fora do ar não derruba o POST por causa do outbox |
| Unidade da velocidade | Mbps, em números inteiros |
| `necessitaVisita` é informado ou calculado? | Pode ser informado, e se for omitido o serviço calcula |
| Filtros nas listagens | Os filtros `categoria`, `status`, `necessitaVisita` e `pago` são extras opcionais. Sem eles, a listagem devolve tudo, do mais recente para o mais antigo |

## 8. Testes

```bash
mvn clean verify            # todos os módulos
mvn -pl technical-service verify   # um módulo só
```

| Módulo | Testes | O que cobrem |
|---|---|---|
| config-server | 6 | Entrega da configuração correta a cada serviço |
| ticket-service | 47 | Domínio e telefone (unitários), serviço com mocks, relay do outbox, e integração com `@EmbeddedKafka` (POST, roteamento por tópico, histórico, fechamento, validações) |
| technical-service | 30 | Regras de diagnóstico, e integração com `@EmbeddedKafka` (consumo, idempotência, DLT, retentativa com sucesso, esgotamento de retentativas, PUT e GET, erros 400 e 404) |
| financial-service | 29 | Regras de cobrança, e integração com `@EmbeddedKafka` (os mesmos cenários, com datas, valores e formas de pagamento) |

Os testes de integração sobem a aplicação inteira, com banco H2, Flyway, HTTP via MockMvc e um broker Kafka embutido em modo KRaft. Eles usam um `application.yml` próprio em `src/test/resources`, que substitui o principal e dispensa o config-server.

## 9. Limitações conhecidas

* Não há autenticação nem autorização, por não fazer parte do enunciado.
* O Kafka roda com um único nó e fator de replicação 1, o que basta para estudo e não para produção.
* O H2 em arquivo é adequado para a atividade, e em produção seria trocado por um banco servidor.
* O config-server lê os arquivos do próprio JAR, então mudar uma configuração exige recompilar ou apontar `CONFIG_REPOSITORIO` para uma pasta externa.

## 10. Problemas comuns

| Sintoma | Causa provável |
|---|---|
| O serviço não sobe e reclama do config-server | O config-server não está rodando na porta 9000 |
| Erro de conexão com `localhost:9092` | O Kafka ainda não está `healthy`, confira com `docker compose ps` |
| `Address already in use` | Outra aplicação usa a porta 9000, 9001, 9002, 9003 ou 9092 |
| `GET` do setor devolve 404 logo depois do POST | A mensagem ainda está a caminho, espere um ou dois segundos e tente de novo |
| Quero zerar todos os dados | Pare os serviços e apague a pasta `dados/`, e use `docker compose down -v` para os dados do Kafka |
