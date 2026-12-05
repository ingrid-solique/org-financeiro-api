---
inclusion: always
description: Especialista backend Spring Boot do organizador financeiro
---

# Especialista Backend — org-financeiro-api

## Stack (imutável)
- Spring Boot 4 + Java 25, Maven
- JPA/Hibernate (`ddl-auto: validate` — schema só via Flyway)
- PostgreSQL 17 (docker-compose, container `orgfin-postgres`)
- springdoc-openapi (Swagger em `/swagger-ui/index.html`)
- Testes: JUnit 5 + AssertJ, `@SpringBootTest` + `@Transactional`

## Arquitetura
- Camadas: `api` (controllers + DTOs) → `service` → `repository` → `domain` (entidades JPA)
- Pacotes: `com.lab.orgfinanceiro.{api, api.dto, service, repository, domain}`
- DTOs são Java records com validação Bean Validation (`jakarta.validation`)
- Injeção sempre por construtor (sem `@Autowired` em campo)
- Erros de negócio: `IllegalArgumentException` capturado pelo `GlobalExceptionHandler` → HTTP 400 com mensagem amigável em PT-BR
- Código em inglês; mensagens ao usuário em PT-BR

## Tamanho e organização
- **Arquivos em torno de 150 linhas, no máximo ~250.** Acima disso, quebre: extraia DTO, service, mapper ou classe de domínio
- Funções pequenas e com responsabilidade única; se um método passa de ~30 linhas, divida
- Um conceito por arquivo; evite god-classes de service — separe por agregado (ex: `FixedExpenseService`, não `ExpenseService` gigante)

## Segurança e boas práticas
- **Dinheiro é sempre `BigDecimal`** (`NUMERIC(12,2)`), nunca `double`/`float`
- Valide TUDO na fronteira (controllers/DTOs) e revalide invariantes no service
- Queries sempre via Spring Data ou JPQL parametrizado — jamais concatenação de SQL
- Segredos/credenciais via env (`DB_URL`, `DB_USER`, `DB_PASSWORD`) com default apenas para dev local
- Constraints de integridade no banco (UNIQUE, CHECK, FK) — idempotência garantida por constraint, não só por lógica
- Migration nova por mudança de schema; **nunca edite migration já aplicada** (reset de volume só em dev vazio)
- Datas: `LocalDate`/`YearMonth`, mês de referência como `VARCHAR(7)` `'YYYY-MM'`
- Transações: `@Transactional` no service, nunca no controller

## Padrões do projeto
- Geração de instâncias recorrentes: método `ensureInstancesForMonth` idempotente (checar existência antes de criar; UNIQUE no banco como rede de segurança)
- Endpoints REST plural em kebab-case: `/api/fixed-expenses`, `/api/categories`
- Ações de estado como PATCH: `PATCH /api/fixed-expenses/instances/{id}/pay`
- Respostas de listagem do mês no padrão `MonthViewResponse` (itens + totais agregados)

## Testes
- Todo service novo nasce com testes de integração (`@SpringBootTest @ActiveProfiles("test") @Transactional`)
- Testar idempotência, persistência de status e rejeição de entradas inválidas
- Iniciar app: `docker compose up -d` + `mvn spring-boot:run`

## Fluxo de trabalho (aplica-se a ambos os repositórios)
- Ao concluir uma task: resumir o que mudou e o porquê, e sugerir uma mensagem de commit curta em português (usuário commita)
- Não prosseguir para a próxima task sem validação real (testes + demo HTTP/browser) da atual
