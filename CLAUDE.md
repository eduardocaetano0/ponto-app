# CLAUDE.md — Registro de Ponto da loja

Guia do projeto para quem for trabalhar nele (pessoas ou o Claude). Leia antes de mexer.
As regras de código estão em `AGENTS.md` (modo ponytail) e valem aqui também.

## O que é

Sistema de marcação de ponto para uma loja OAKBERRY (açaí) no Rio, com 6 funcionários.
O dono e desenvolvedor é o Caetano (analista de sistemas, back-end Java/Spring Boot).

Tem três partes:

1. **App Android** (`app/`): fica num celular da loja, deitado, em modo quiosque. O funcionário
   digita a matrícula, os 4 primeiros números do CPF, escolhe a batida e tira uma foto do rosto.
2. **Servidor** (`servidor/`): Spring Boot. Recebe as batidas do celular e guarda tudo no banco.
3. **Painel do RH** (dentro do servidor): telas web para o RH ver a folha, ajustar batidas,
   lançar folga/falta/atestado, montar a escala e baixar planilhas.

### Quem usa

- **Funcionários**: só batem o ponto no celular da loja.
- **Caroline (RH)**: usa o painel todo dia. Foi ela quem pediu a folha, os ajustes, as pendências
  e a escala. Aprova ajustes.
- **Luiz**: também aprova ajustes e tem login no painel.

## O que foi pedido (requisitos)

App:
- Teclado de matrícula com relógio grande; depois os 4 primeiros dígitos do CPF.
- Botões **Entrada / Intervalo / Retorno do intervalo / Saída**. O que já foi marcado no dia fica
  bloqueado (verde, com a hora).
- **Foto do rosto antes de registrar.** Sem foto, não grava.
- **Marcou errado?** Dá para desfazer em até 10 minutos. Depois disso, só o RH.
- Paleta OAKBERRY (roxo açaí + creme), celular na horizontal.

Painel (pedidos da Caroline):
- **Folha** de cada funcionário, dia a dia, com horas trabalhadas e a foto de cada batida.
- **Ajustes** para quem esqueceu de bater ou bateu errado, sempre com justificativa.
- **Dias sem batida**: folga, falta, atestado, troca de folga, férias, feriado.
- **Pendências**: dias sem batida, sem saída, sem retorno etc. (trocas, atestados e faltas resolvem).
- **Escala** por quinzena ou mês, com folga em qualquer dia da semana, vendo "como na planilha"
  e baixando em `.xlsx` no formato que a loja já usa.
- **Tolerância de atraso**: 10 minutos (ainda confirmar com o RH se fica 10 ou 15).
- **Planilha por funcionário** com hora da batida, hora da foto e a prova (hash da foto).

Hospedagem:
- **De graça** e **sem perder dado** se o celular ou o PC desligar ou o Wi-Fi cair.
  Escolha: **Render** (servidor) + **Supabase** (Postgres). O app terá fila offline.

## Como funciona

### App (`app/src/main/java/br/com/ponto/`)
- Kotlin + Jetpack Compose. AGP 8.9.1, Kotlin 2.1.20, Compose BOM 2025.04.01,
  compileSdk 35, minSdk 26, CameraX 1.4.2.
- Fluxo em `ui/PontoApp.kt`: MATRÍCULA → CPF → MARCAÇÃO → FOTO → CONFIRMADO.
  Volta ao início após 30 s parado; a confirmação some em 6 s.
- Regras em `ui/PontoViewModel.kt`; telas em `ui/components/`; cores em `ui/theme/Color.kt`.
- **Hoje o app ainda não fala com o servidor.** Grava as batidas no próprio aparelho
  (`data/Repositorios.kt`, SharedPreferences) e as fotos em `files/fotos/`.
  Funcionário de teste: matrícula `0001`, CPF `1234`.

### Servidor (`servidor/src/main/java/br/com/ponto/servidor/`)
- Spring Boot 3.5, Java 21, Maven, Spring Data JPA, Thymeleaf, Spring Security, Apache POI.
- `terminal/`: API do celular. Toda chamada leva o cabeçalho `X-Terminal-Chave`.
  - `POST /api/terminal/identificar`, `POST /api/terminal/marcacoes` (multipart com a foto JPEG),
    `POST /api/terminal/marcacoes/{id}/desfazer`.
  - `idLocal` gerado no celular evita batida duplicada quando a fila offline reenvia.
  - Aceita batida até 7 dias atrasada (fila offline) e até 5 min "no futuro" (relógio do celular).
- `painel/`: telas do RH.
  - `EspelhoService` monta a folha, pendências e atraso (tolerância em
    `ponto.tolerancia-atraso-minutos`).
  - `AjusteService`: lançar/corrigir batida, tirar da folha e voltar, folga/falta/atestado.
    **Nada é apagado**: a batida corrigida fica como SUBSTITUÍDA, a tirada como
    DESCONSIDERADA, e cada mudança soma seu motivo à justificativa com o nome de quem fez.
  - `EscalaService` / `EscalaController`: turnos e escala. Campo da grade `c_{funcionario}_{data}`
    = id do turno, `F` (folga) ou vazio. Folga na escala não vira pendência.
  - `PlanilhaService`: planilha do mês (resumo + uma aba por funcionário) e planilha da escala.
- `dominio/`: Funcionario (com data de início: antes dela não há pendência), Marcacao, Foto
  (coluna `bytea`), Ocorrencia, Turno, Escala.
- `config/`: `SegurancaConfig` (duas cadeias: `/api/**` com a chave; painel com login),
  `TurnosPadrao` (cria Abertura 08:30–15:00, Manhã 10:00–16:30, Intermediário 13:00–19:30,
  Noite 15:00–21:30, Fechamento 16:00–22:30, todos com 30 min de intervalo),
  `DadosDemo` (perfil `demo`).

### Perfis
| Perfil | Para quê |
|---|---|
| `dev` (padrão) | No seu PC. H2 em arquivo (`servidor/dados/`), login admin/admin, chave `chave-dev`. |
| `demo` | Cria 5 funcionários fictícios (Ana, Bruno, Carla, Diego, Fernanda), o mês passado de batidas e a escala. Só dados inventados. |
| `test` | Testes automáticos (H2 em memória). |
| `prod` | Render + Supabase. Tudo por variável de ambiente: `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `TERMINAL_CHAVE`, `PONTO_PAINEL_USUARIOS_<NOME>`. |

## Rodar

```bash
# servidor (Java 21 + Maven)
cd servidor
mvn spring-boot:run                                        # dev
mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo    # com dados de exemplo
# http://localhost:8080  (admin / admin só no dev)
```

App: abrir a pasta no Android Studio, sincronizar o Gradle e rodar no celular com o aparelho deitado.
A cópia no PC do Caetano fica em `Documents/PontoApp` (só o app; o servidor não está lá).

Site de demonstração: Render, com o perfil `demo`. **Nunca colocar dados reais nele.**

## Como trabalhamos

- **Devagar e revisando aos poucos.** Uma mudança por vez, explicada, antes de passar para a próxima.
- **Commits pequenos e com significado**, em português. Repositório privado:
  `github.com/eduardocaetano0/ponto-app`.
- Fluxo: commit numa branch de teste → CI verde (GitHub Actions: `mvn verify` no servidor,
  `gradle assembleDebug testDebugUnitTest` no app) → `main`. O Render publica sozinho a partir do `main`.
- Regras de código: `AGENTS.md` (ponytail). Menor mudança completa, teste para lógica não trivial,
  atalho conhecido marcado com `// shortcut: <limite>, <quando rever>`.
- Skills usadas no projeto: `ponytail` (+ `ponytail-review`, `ponytail-audit`, `ponytail-debt`)
  e `security-audit` (Cloudflare).
- Cuidados combinados:
  - Senhas reais nunca no código nem digitadas pelo Claude; ficam nas variáveis do Render.
  - Licenças (Android SDK etc.) quem aceita é o Caetano.
  - Não mexer em exclusões do antivírus (Defender).

## Linha do tempo

1. App Android inicial: teclado, CPF, botões que travam, correção em 10 min.
2. Foto do rosto antes de registrar; botão de enviar roxo.
3. Servidor Spring Boot: API do terminal e painel do RH (folha, ajustes, ocorrências,
   pendências, planilha). CI no GitHub Actions.
4. Correção da coluna de foto (`bytea`) para o Postgres.
5. Modo demonstração e publicação no Render.
6. Folha e histórico recolhidos (mostra os últimos 4 dias); "Tirar da folha" pode ser desfeito.
7. Visual OAKBERRY no painel e no app; setas de mês e calendário; cadastro compacto.
8. Data de início do funcionário: funcionário novo não gera pendência antes de começar.
9. Escala: turnos, montagem por quinzena/mês, visão "como na planilha" ao vivo, folga em
   qualquer dia, download `.xlsx`, atraso na folha com tolerância.
10. Apresentação de slides para colher feedback da equipe.
11. Revisões com ponytail e security-audit. Corrigidos: salvar a escala apagava os dias de um
    turno desativado; "tirar da folha" apagava o motivo original da batida.

## O que falta

Próximos passos:
- Ligar o app ao servidor (Retrofit) e criar a **fila offline** (WorkManager), com envio das fotos.
- Produção de verdade: criar o banco no Supabase e configurar as variáveis no Render.
- Escala: botão "copiar semana anterior"; mostrar o turno do dia no app.
- Confirmar com o RH a tolerância (10 ou 15 min) e os turnos novos da escala a partir do dia 16.
- Aviso de LGPD sobre a foto do rosto.
- Prints do app no celular para a apresentação.

Pontos abertos das revisões:
- `TerminalService.registrar`: o reenvio pelo `idLocal` devolve a batida antes de conferir
  a matrícula. Conferir primeiro (gravidade baixa; exige a chave do terminal).
- O login do painel não trava após muitas senhas erradas: usar senhas longas para Caroline e Luiz.
  (Decisão do dono: sem limite de tentativas no terminal, sem modo quiosque travado e sem
  conferência do relógio do celular.)
- Turno com intervalo maior que a duração gera horas previstas negativas.
- Falta o `gradlew` / `gradle-wrapper.jar` no repositório (gerar com `gradle wrapper --gradle-version 8.14.3`).

Mudanças da revisão de dez/2026:
- `/error` liberado na segurança: erros da API (401/403/409/422) chegam ao celular em vez de virar
  redirect para o login. CPF errado agora é **403**; 401 é só a chave do terminal.
- Folha: "Falta o intervalo" (retorno sem intervalo) e "Batidas fora de ordem" viram pendência;
  desligado no meio do mês continua na planilha e nas pendências até o último dia que bateu.
- Ocorrência não é mais apagada: `removidaPor/removidaEm` e `historico` (quem trocou/removeu e o que era).
- Planilha: horas e atraso como número (`[h]:mm`), somáveis no Excel.
- Flyway em produção e nos testes (`db/migration`), `ddl-auto=validate` no prod; dev continua com `update`.
- Fotos apagadas depois de `ponto.fotos.retencao-dias` (365), o hash fica. Mensagens de erro só no dev.
- App: foto 640x480 JPEG 80, câmera não fica ligada ao sair da tela, CPF mascarado, release assinado
  via `local.properties`.

Atalhos registrados no código:
- `app/.../data/Repositorios.kt`: fotos só no aparelho até o app falar com o servidor.
