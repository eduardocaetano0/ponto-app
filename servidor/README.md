# Servidor do ponto (Spring Boot)

Recebe as batidas do celular da loja e oferece o **painel do RH**:
folha do mês, ajustes de batida, folga/falta/atestado, pendências e planilha `.xlsx`.

## Rodar no seu computador
Precisa de Java 21 e Maven.

```bash
cd servidor
mvn spring-boot:run
```

Abra http://localhost:8080 e entre com **admin / admin** (só no modo de desenvolvimento).
Os dados ficam em `servidor/dados/` (banco H2 em arquivo, não some ao reiniciar).

## O que tem no painel
- **Pendências do mês**: dias sem batida, sem entrada, sem retorno do intervalo ou sem saída
  (dia com folga/falta/atestado lançado não é pendência).
- **Jornada fixa no cadastro** (ex.: 08:30 às 15:00, 30 min de intervalo): dá as horas previstas,
  o saldo e o atraso (só conta depois da tolerância, `ponto.tolerancia-atraso-minutos`).
- **Folha de cada funcionário**: dia a dia, horas trabalhadas, previstas, saldo, atraso e foto de cada batida.
- **Lançar ou corrigir batida**: com justificativa; a original fica no histórico como "substituída".
- **Tirar batida da folha**: ex. bateu "Intervalo" no lugar de "Entrada"; também com justificativa.
- **Folga, falta, atestado, troca de folga, férias, feriado**: para um dia ou um período
  (é assim que se lançam as folgas: o painel não tem mais escala).
- **Funcionários**: na lista da página principal, "Editar" (nome, CPF, início, jornada, ativo) e "Excluir". Excluir só vale para cadastro sem batida nem ausência; quem já bateu ponto só é desativado (o registro é guardado). Na folha, a caixinha "Ativo" fica ao lado do nome.
- **Espelho em massa** (página principal): marque um, vários ou todos os funcionários e exporte a planilha só deles.
- **Relatórios**: inconsistências do mês (pendências e atrasos de todos), espelho em massa para imprimir ou salvar em PDF (um colaborador por página, com assinatura) e espelho em Excel. Quem tem pendência aparece com ⚠ ao lado do nome.
- **Planilha do mês**: aba de resumo + uma aba por funcionário, com a folha e o registro de todas
  as batidas (hora da foto, hora recebida no servidor, quem alterou e hash SHA-256 da foto).

## API do celular
Todas as chamadas levam o cabeçalho `X-Terminal-Chave`.

| Método | Caminho | Corpo | Resposta |
|---|---|---|---|
| POST | `/api/terminal/identificar` | JSON `{matricula, cpfInicio}` | nome e batidas de hoje |
| POST | `/api/terminal/marcacoes` | multipart: `matricula, cpfInicio, tipo, dataHora, idLocal, foto` (JPEG) | 201 criada, 200 se for reenvio do mesmo `idLocal` |
| POST | `/api/terminal/marcacoes/{id}/desfazer` | JSON `{matricula, cpfInicio}` | 204; só até 10 min depois de recebida |

`idLocal` é gerado no celular para cada batida: se a fila offline reenviar, não duplica.

O que a fila offline faz com cada resposta:

| Código | Significa | Fila offline |
|---|---|---|
| 2xx | gravada (ou já estava gravada) | tira da fila |
| 401 | chave do terminal errada | mantém e avisa (configuração do app) |
| 403 | matrícula/CPF não conferem ou funcionário desativado | tira da fila e avisa o RH |
| 409 / 422 | batida repetida no dia / hora fora da janela | tira da fila e avisa o RH |
| 5xx ou sem rede | servidor fora | tenta de novo depois |

## Produção (Render + Supabase, grátis)
1. **Supabase**: crie um projeto e copie os dados de conexão do Postgres.
2. **Render**: "New Web Service" → este repositório → *Root Directory* `servidor` → *Runtime* Docker → plano Free.
3. Variáveis de ambiente no Render:

| Variável | Exemplo |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://<host-do-supabase>:5432/postgres?sslmode=require` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | do Supabase |
| `TERMINAL_CHAVE` | uma senha longa e aleatória (a mesma vai no app) |
| `PONTO_PAINEL_USUARIOS_<NOME>` | senha de cada usuário do painel (uma variável por pessoa) |
| `PONTO_FOTOS_RETENCAODIAS` | opcional; padrão `365` (dias que a foto do rosto fica guardada) |

Nenhuma senha fica no código. Sem usuário do painel configurado, o servidor não sobe.

**Banco:** em produção as tabelas são criadas pelo **Flyway** (`src/main/resources/db/migration`) e o
Hibernate só confere se batem com as entidades (`ddl-auto=validate`). Mudou uma entidade? Crie um
`V<n>__descricao.sql`. Um banco que já existia sem Flyway é marcado como versão 1 na primeira subida.

**Fotos (LGPD):** todo dia às 3h o servidor apaga as fotos com mais de `PONTO_FOTOS_RETENCAODIAS` dias.
A batida e o hash SHA-256 da foto continuam no registro.

## Ver com dados de exemplo
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo
```
Cria 5 funcionários e o mês passado de batidas (com falta, atestado, folga, saída esquecida e ajuste do RH). Só funciona com o banco vazio.
