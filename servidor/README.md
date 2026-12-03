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
- **Folha de cada funcionário**: dia a dia, horas trabalhadas, foto de cada batida.
- **Lançar ou corrigir batida**: com justificativa; a original fica no histórico como "substituída".
- **Tirar batida da folha**: ex. bateu "Intervalo" no lugar de "Entrada"; também com justificativa.
- **Folga, falta, atestado, troca de folga, férias, feriado**: para um dia ou um período
  (serve para programar a escala de folgas).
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

## Produção (Render + Supabase, grátis)
1. **Supabase**: crie um projeto e copie os dados de conexão do Postgres.
2. **Render**: "New Web Service" → este repositório → *Root Directory* `servidor` → *Runtime* Docker → plano Free.
3. Variáveis de ambiente no Render:

| Variável | Exemplo |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://<host-do-supabase>:5432/postgres?sslmode=require` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | do Supabase |
| `TERMINAL_CHAVE` | uma senha longa e aleatória (a mesma vai no app) |
| `PONTO_PAINEL_USUARIOS_CAROLINE` | senha da Caroline |
| `PONTO_PAINEL_USUARIOS_LUIZ` | senha do Luiz |

Nenhuma senha fica no código. Sem usuário do painel configurado, o servidor não sobe.

## Ver com dados de exemplo
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev,demo
```
Cria 5 funcionários e o mês passado de batidas (com falta, atestado, folga, saída esquecida e ajuste do RH). Só funciona com o banco vazio.
