# Ponto — app de marcação de ponto (Android)

Kotlin + Jetpack Compose. Celular deitado (paisagem), tela cheia e sempre acesa.

## Fluxo
1. **Matrícula** — relógio grande à esquerda, teclado 0–9 à direita, visor em cima do teclado. ✓ confirma.
2. **CPF** — mesmo teclado; ao digitar o 4º número já confere sozinho.
3. **Marcação** — Entrada, Intervalo, Retorno do intervalo, Saída. O que já foi marcado hoje fica verde, bloqueado e mostra a hora.
3.1 **Foto** — ao escolher, abre a câmera frontal: tirar foto → conferir → Enviar (ou Tirar outra). A marcação só é gravada com a foto. Fotos ficam em `files/fotos/` do app (`dia_matricula_TIPO_hora.jpg`).
4. **Confirmação** — mostra o que foi registrado e volta ao início em 6 s.

**Correção:** marcou errado? Dá para desfazer pelo botão "Marquei errado, desfazer" na confirmação ou por "Corrigir" no botão já marcado, em até 10 min (`JANELA_CORRECAO`). A marcação original fica guardada no histórico de cancelamentos; depois do prazo, só o admin.

Sem uso por 30 s nas telas de CPF/marcação, volta para a matrícula.

**Teste:** matrícula `0001`, CPF começando com `1234`.

## Como rodar
1. Abra a raiz deste repositório no Android Studio (File › Open).
2. Aguarde o Gradle sincronizar (baixa SDK e dependências na primeira vez). Se ele sugerir atualizar versões de plugin, pode aceitar.
3. Rode num emulador (deite-o) ou no celular com depuração USB ligada.

## APK para o celular da loja (release assinado)
O celular da loja deve rodar o APK **release**, não o debug. Crie uma vez a chave (fora do repositório):

```bash
keytool -genkeypair -v -keystore ponto-release.jks -alias ponto -keyalg RSA -keysize 2048 -validity 10000
```

e ponha no `local.properties` (que não vai para o git):

```properties
ponto.keystore=C:/caminho/ponto-release.jks
ponto.keystore.senha=...
ponto.chave.alias=ponto
ponto.chave.senha=...
```

Depois: `gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
Guarde o `.jks` e as senhas num lugar seguro: sem eles não dá para atualizar o app instalado.

## Onde mexer
| O quê | Arquivo |
|---|---|
| Cores (paleta açaí) | `ui/theme/Color.kt` |
| Funcionários de teste | `data/Repositorios.kt` → `FuncionarioRepository` |
| Onde as marcações são salvas | `data/Repositorios.kt` → `MarcacaoRepository` (hoje no próprio aparelho) |
| Regras do fluxo | `ui/PontoViewModel.kt` |
| Telas | `ui/PontoApp.kt` e `ui/components/` |

## Servidor e painel do RH
Ficam em [`servidor/`](servidor/README.md) (Spring Boot): API do celular, folha, ajustes, escala e planilhas.
O CI (GitHub Actions) roda os testes do servidor e do app a cada push.

## Próximos passos
- Ligar o app ao servidor (Retrofit) com fila offline (WorkManager), seguindo a tabela de códigos em `servidor/README.md`.

## Créditos
- `AGENTS.md` vem do projeto [ponytail](https://github.com/DietrichGebert/ponytail), licença MIT (ver `licenses/ponytail-LICENSE`).
