# Decisões

## 2026-12-04: Versão Java da telegram-bot-utility

**Contexto:** a dgb-knowledge-API (Spring Boot, Java 17) vai avisar eventos internos no Telegram. O workspace `java-world` não tinha biblioteca para isso; existia só a ferramenta de linha de comando `megalodonte-world/tools/telegram-notify` e a biblioteca TypeScript `nodeJs-world/telegram-bot-utility`.

**Decisões:**

1. **Mesma API pública da versão TypeScript:** `TelegramConfig`, `TelegramNotifier` (`enviarMensagem`, `enviarArquivo`, `enviarBytes`) e `TelegramNotifierFactory`. O equivalente Java de `enviarBuffer` é `enviarBytes`.
2. **Java 17 e sem dependências:** é a versão da API e da imagem Docker dela (`eclipse-temurin:17`). O HTTP usa `java.net.http.HttpClient`, e o multipart é montado à mão.
3. **Métodos síncronos e `*Async`:** a notificação de um evento não deve atrasar a requisição que o gerou. Os síncronos chamam os assíncronos e esperam.
4. **Sem `parse_mode`:** como na versão TypeScript, para que textos de diagnóstico não sejam rejeitados como Markdown malformado.
5. **Divisão de mensagens longas e legenda encurtada:** o Telegram recusa textos acima de 4096 caracteres e legendas acima de 1024. Uma notificação de erro com stack trace não deve se perder por isso.
6. **Token protegido:** `TelegramConfig.toString()` mascara o token; as mensagens de `TelegramException` não incluem a URL. O formato do token é validado em `TelegramConfig`, porque um caractere inválido faria o erro de montagem da URL expô-lo.
7. **URL por concatenação:** `URI.resolve("bot123:ABC…")` lê o trecho antes de `:` como esquema e falha. Os testes usam um token com `:` para cobrir isso.
8. **Sem `module-info`:** o jar declara `Automatic-Module-Name: telegram.bot.utility`. Assim os testes usam o `jdk.httpserver` sem configuração de módulos, e consumidores no classpath ou no module path funcionam.
9. **Distribuição:** JitPack para builds em container e Maven Local para desenvolvimento, como a `pack-utilities`.

**Validação:** 12 testes com um servidor HTTP local (formulário de `sendMessage`, divisão, emoji na fronteira, erro 400, falha de rede, multipart com bytes binários, arquivo do disco, legenda encurtada, envio assíncrono, validações e máscara do token). Um projeto consumidor separado, em Java 17, compilou a partir do Maven Local e enviou texto e arquivo ao servidor local. Não houve envio ao Telegram real.

## Pendências

- Criar o repositório no GitHub (sugestão: `telegram-bot-utility-java`), enviar o código e criar a tag `v1.0.0` para o JitPack.
- Integrar à dgb-knowledge-API e definir quais eventos são avisados.
