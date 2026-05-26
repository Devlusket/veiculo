# Câmara Municipal — API de Controle de Veículos

API REST desenvolvida com Spring Boot para gerenciamento de uso e agendamento dos veículos institucionais da câmara municipal. O sistema permite que funcionários registrem o uso dos veículos (com assinatura digital) e realizem agendamentos, enquanto o admin tem visibilidade completa do histórico e pode gerar relatórios em PDF com as assinaturas dos solicitantes.

**API em produção (Swagger):** `https://camaramunicipal-formulario-veiculo.onrender.com/swagger-ui/index.html`

---

## Tecnologias

- **Java 21**
- **Spring Boot 3.2.5**
- **Spring Security** — autenticação HTTP Basic para rotas admin
- **Spring Data JPA + Hibernate**
- **PostgreSQL**
- **Flyway** — migrations de banco de dados
- **iText 7** — geração de relatórios em PDF com suporte a imagens (assinaturas)
- **Lombok**
- **SpringDoc OpenAPI (Swagger)**
- **Docker + Docker Compose** — ambiente de desenvolvimento containerizado
- **Render** — deploy do backend em produção
- **Neon** — PostgreSQL gerenciado em produção

---

## Arquitetura

O projeto segue arquitetura em camadas:

```
controller  →  service  →  repository  →  banco de dados
                ↕
             dto (request / response)
             fromEntity() nos Response DTOs
```

### Estrutura de pacotes

```
src/main/java/com/camara/veiculo/
├── config/           # SecurityConfig, CorsConfig, SwaggerConfig
├── controller/       # VeiculoController, FormularioController,
│                     # AgendamentoController, RelatorioPdfController
├── dto/
│   ├── request/      # VeiculoRequestDTO, FormularioRequestDTO, AgendamentoRequestDTO
│   └── response/     # VeiculoResponseDTO, FormularioResponseDTO,
│                     # AgendamentoResponseDTO, DisponibilidadeResponseDTO, ErroResponseDTO
├── entity/           # Veiculo, Formulario, Agendamento
├── enums/            # StatusAgendamento
├── exception/        # ResourceNotFoundException, ConflictException, GlobalExceptionHandler
├── repository/       # VeiculoRepository, FormularioRepository, AgendamentoRepository
└── service/          # VeiculoService, FormularioService, AgendamentoService, PdfService
```

---

## Banco de Dados

### Tabelas

```
veiculos      — id, nome, placa, ativo, created_at
formularios   — id, requisitante, cargo, veiculo_id, data_saida,
                data_retorno_prevista, itinerario, justificativa,
                odometro_saida, observacao, assinatura, created_at
agendamentos  — id, requisitante, cargo, veiculo_id, data_inicio,
                data_fim, status, created_at
```

### Migrations Flyway

```
V1__create_table_veiculos.sql          — criação da tabela veiculos
V2__create_table_formularios.sql       — criação da tabela formularios
V3__create_table_agendamentos.sql      — criação da tabela agendamentos
V4__seed_veiculos.sql                  — inserção dos veículos reais da câmara
V5__add_assinatura_formulario.sql      — adição da coluna assinatura (TEXT) na tabela formularios
```

---

## Autenticação e Autorização

O sistema usa **HTTP Basic** para proteger as rotas administrativas. As credenciais são configuradas via variáveis de ambiente e enviadas em cada requisição admin.

### Perfis de acesso

| Recurso | Admin | Público |
|---|---|---|
| Veículos — listar ativos | ✅ | ✅ |
| Veículos — listar todos (incluindo inativos) | ✅ | ❌ |
| Veículos — criar/editar/desativar | ✅ | ❌ |
| Formulários — submeter | ✅ | ✅ |
| Formulários — listar todos | ✅ | ❌ |
| Agendamentos — criar | ✅ | ✅ |
| Agendamentos — cancelar | ✅ | ❌ |
| Agendamentos — verificar disponibilidade | ✅ | ✅ |
| Agendamentos — listar futuros ativos | ✅ | ✅ |
| Agendamentos — listar todos | ✅ | ❌ |
| Relatório PDF | ✅ | ❌ |

> **Decisão arquitetural:** o cancelamento de agendamentos foi movido para a área admin exclusivamente, evitando que um funcionário cancele o agendamento de outro sem autorização.

### Como autenticar no Swagger

1. Acesse o Swagger em produção
2. Clique em **Authorize** (cadeado) no canto superior direito
3. Insira o usuário e senha admin
4. Teste os endpoints protegidos normalmente

---

## Regras de Negócio

### Formulário de uso
- O formulário funciona como uma **autorização de saída** — o veículo só pode ser retirado após o preenchimento
- Campos obrigatórios: requisitante, cargo, veículo, data/hora de saída, data/hora de retorno prevista, itinerário, justificativa, odômetro de saída e assinatura digital
- Observação é opcional
- A assinatura é armazenada como imagem em base64 no campo `assinatura` (tipo `TEXT`)
- Não é possível submeter um formulário se o veículo já estiver em uso ou agendado no período informado

### Agendamento
- Qualquer pessoa com o link pode agendar um veículo
- O sistema valida conflito de horário automaticamente — retorna **409 Conflict** se o veículo já estiver ocupado no período
- Cancelamento é exclusivo do admin — muda o status para `CANCELADO` preservando o registro no banco para histórico
- Não é necessária aprovação do admin para criar — apenas validação de disponibilidade

### Veículos
- Veículos nunca são deletados — apenas desativados (`ativo = false`) para preservar o histórico de formulários
- Um veículo inativo não pode receber novos formulários ou agendamentos

### Relatório PDF
- Gerado por veículo, com filtro por mês/ano ou ano completo
- Inclui apenas registros já preenchidos (formulários) — agendamentos futuros não aparecem no relatório
- Exibe a assinatura digital do solicitante como imagem na última coluna da tabela
- Gerado em memória e retornado como download direto — nenhum arquivo é salvo em disco
- Layout em página A4 paisagem com identidade visual institucional (cabeçalho azul, linhas alternadas, rodapé)

### Assinatura digital
- Armazenada como string base64 (`data:image/png;base64,...`) no banco de dados
- O backend remove o prefixo `data:image/png;base64,` antes de decodificar para renderizar no PDF
- Registros anteriores à feature podem não ter assinatura — o campo é nullable no banco

### Conflito de horário
- A validação cobre todos os casos de sobreposição: `dataInicio < dataFimExistente AND dataFim > dataInicioExistente`
- Verifica conflito tanto com formulários existentes quanto com agendamentos ativos

---

## Como executar localmente

### Pré-requisitos

- Java 21
- Maven
- Docker e Docker Compose

### 1. Clone o repositório

```bash
git clone https://github.com/Devlusket/camara-veiculo.git
cd camara-veiculo
```

### 2. Suba o ambiente com Docker Compose

```bash
docker compose up --build
```

Isso compila o projeto, sobe o PostgreSQL e o Spring Boot automaticamente. O Flyway cria as tabelas e insere os dados iniciais na primeira execução.

### 3. Acesse o Swagger

```
http://localhost:8080/swagger-ui/index.html
```

### Comandos úteis

```bash
docker compose up --build   # compila e sobe tudo
docker compose up -d        # sobe em background
docker compose down         # para os containers (dados preservados)
docker compose logs -f      # acompanha os logs em tempo real
docker compose logs -f app  # acompanha só os logs do Spring Boot
```

> Nunca use `docker compose down -v` — esse comando apaga os volumes e todos os dados do banco local.

---

## Docker

O projeto usa **multi-stage build** para otimizar a imagem de produção:

- **Stage 1** — compila o projeto com JDK 21 Alpine
- **Stage 2** — roda a aplicação com JRE 21 Alpine (imagem ~3x menor e sem ferramentas de compilação)

O Render detecta o `Dockerfile` automaticamente e usa ele no deploy em produção.

---

## Testes

O projeto tem testes unitários para os services mais críticos, usando Mockito para mockar as dependências:

```bash
./mvnw test
```

### Cenários cobertos

**FormularioServiceTest:**
- Lança `ResourceNotFoundException` quando veículo não existe
- Lança `ConflictException` quando veículo está inativo
- Lança `ConflictException` quando data de retorno é anterior à saída
- Lança `ConflictException` quando há conflito de horário com outro formulário
- Cria formulário com sucesso quando todos os dados são válidos

**AgendamentoServiceTest:**
- Lança `ConflictException` quando há conflito com outro agendamento
- Lança `ResourceNotFoundException` ao cancelar agendamento inexistente
- Cancela agendamento mudando status para `CANCELADO` sem deletar o registro
- Lança `ConflictException` quando há conflito com formulário existente

---

## Deploy

O backend está hospedado no **Render** com banco de dados **PostgreSQL gerenciado pelo Neon**. O deploy é automático via GitHub — qualquer push na branch `main` dispara um novo deploy.

### Infraestrutura de produção

| Serviço | Plataforma | Observação |
|---|---|---|
| Backend (Spring Boot) | Render | Plano gratuito — dorme após 15min de inatividade |
| Banco de dados (PostgreSQL) | Neon | Plano gratuito — sempre disponível |
| Frontend (Angular) | Vercel | Plano gratuito — sempre disponível |

> No plano gratuito do Render, a primeira requisição após inatividade pode demorar **30-50 segundos** para o servidor acordar. O frontend exibe um aviso automático após 5 segundos de espera.

### Variáveis de ambiente necessárias no Render

```
DB_URL=jdbc:postgresql://host/banco?sslmode=require
DB_USERNAME=usuario
DB_PASSWORD=senha
ADMIN_USERNAME=usuario_admin
ADMIN_PASSWORD=senha_admin
CORS_ORIGINS=https://url-do-frontend.vercel.app
```

---

## Decisões técnicas

- **HTTP Basic ao invés de JWT** — sistema com usuário admin único fixo, JWT seria overengineering para esse escopo
- **Cancelamento exclusivo do admin** — evita que funcionários cancelem agendamentos alheios sem necessidade de login individual ou ownership por token
- **Assinatura como base64 em TEXT** — simplicidade de armazenamento sem necessidade de bucket de arquivos; adequado para o volume de uso da câmara
- **Mapeamento manual com `fromEntity()`** — ao invés de MapStruct, dado o número reduzido de entidades e a simplicidade do domínio
- **Flyway** para migrations — garante rastreabilidade e reprodutibilidade do banco
- **Records Java** para DTOs — mais enxuto que classes com Lombok para objetos imutáveis
- **Soft delete em veículos** — desativação ao invés de deleção para preservar histórico de formulários e agendamentos
- **`ddl-auto: validate`** — o Hibernate apenas valida o schema, nunca o altera. Toda mudança passa pelo Flyway
- **Docker multi-stage build** — imagem de produção enxuta com apenas JRE + jar
- **PDF gerado em memória** — `ByteArrayOutputStream` retornado como `byte[]`, sem salvar arquivo em disco
- **iText 7** para geração de PDF — biblioteca consolidada com suporte a tabelas, imagens e encoding UTF-8
- **PDF em A4 paisagem** — 8 colunas incluindo assinatura — formato paisagem garante espaço adequado para todas as informações

---

## Endpoints

### Veículos
| Método | Rota | Descrição | Auth |
|---|---|---|---|
| GET | /api/veiculos | Listar veículos ativos | Público |
| GET | /api/admin/veiculos | Listar todos os veículos | Admin |
| POST | /api/admin/veiculos | Criar veículo | Admin |
| PUT | /api/admin/veiculos/{id} | Atualizar veículo | Admin |
| DELETE | /api/admin/veiculos/{id} | Desativar veículo | Admin |

### Formulários
| Método | Rota | Descrição | Auth |
|---|---|---|---|
| POST | /api/formularios | Submeter formulário de uso (com assinatura) | Público |
| GET | /api/admin/formularios | Listar todos os formulários | Admin |

### Agendamentos
| Método | Rota | Descrição | Auth |
|---|---|---|---|
| POST | /api/agendamentos | Criar agendamento | Público |
| DELETE | /api/agendamentos/{id} | Cancelar agendamento | Admin |
| GET | /api/agendamentos/disponibilidade | Verificar disponibilidade | Público |
| GET | /api/agendamentos/futuros | Listar agendamentos futuros ativos | Público |
| GET | /api/admin/agendamentos | Listar todos os agendamentos | Admin |

### Relatórios
| Método | Rota | Descrição | Auth |
|---|---|---|---|
| GET | /api/admin/relatorios/pdf | Gerar relatório PDF | Admin |

**Parâmetros do relatório PDF:**
- `veiculoId` — ID do veículo (obrigatório)
- `ano` — ano do relatório (obrigatório)
- `mes` — mês do relatório (opcional — se omitido gera relatório anual)