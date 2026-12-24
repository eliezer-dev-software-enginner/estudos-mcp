# telegram-bot-utility (Java)

Small Java library for sending **messages** and **files** to a Telegram chat through the [Bot API](https://core.telegram.org/bots/api). It is meant for application notifications, such as events and errors raised inside an API.

It is the Java counterpart of the TypeScript [telegram-bot-utility](https://github.com/eliezer-dev-software-enginner/telegram-bots-utility) and keeps the same entry points: `TelegramConfig`, `TelegramNotifier` and `TelegramNotifierFactory`.

## Features

- Plain-text messages (`sendMessage`), split automatically when longer than Telegram's 4096-character limit.
- Files from disk or from memory (`sendDocument`), with an optional caption.
- Blocking and non-blocking (`CompletableFuture`) variants of every send.
- Errors as `TelegramException`, with the HTTP status and Telegram's description. The bot token is never included in exception messages or in `TelegramConfig.toString()`.
- No runtime dependencies: only the JDK's `java.net.http.HttpClient`.

## Requirements

Java 17 or later.

## Installation

### JitPack

```kotlin
repositories {
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
}

dependencies {
    implementation("com.github.eliezer-dev-software-enginner:telegram-bot-utility-java:<tag>")
}
```

### Maven Local

Build and publish from the repository root:

```bash
./gradlew build publishToMavenLocal
```

Then add `mavenLocal()` to the consumer's repositories and depend on:

```kotlin
implementation("telegram.bot.utility:telegram-bot-utility:1.0.0")
```

A container build (for example a Dockerfile running Gradle) does not see the host's Maven Local repository; use JitPack there.

## Usage

Create the bot with [@BotFather](https://t.me/BotFather) to get its token, and use the ID of the chat, group or channel that receives the messages. Keep both outside the source code, for example in environment variables.

```java
import telegram.bot.utility.TelegramConfig;
import telegram.bot.utility.TelegramNotifier;

TelegramNotifier notifier = new TelegramNotifier(new TelegramConfig(
        System.getenv("TELEGRAM_BOT_TOKEN"),
        System.getenv("TELEGRAM_CHAT_ID")));

notifier.enviarMensagem("Deploy finished");
```

### Without blocking the caller

Use the `*Async` methods to notify an event without delaying the request that produced it:

```java
notifier.enviarMensagemAsync("New user registered: " + email)
        .exceptionally(error -> {
            log.warn("Telegram notification failed: {}", error.getMessage());
            return null;
        });
```

### Files

```java
notifier.enviarArquivo(Path.of("logs/app.log"), "Application log");          // from disk
notifier.enviarBytes(pdfBytes, "report.pdf", "Monthly report");             // from memory
notifier.enviarBytesAsync(csvBytes, "export.csv", null);                    // without blocking
```

### Spring Boot

Register a single notifier as a bean and inject it where events happen:

```java
@Configuration
class TelegramConfiguration {

    @Bean
    TelegramNotifier telegramNotifier(
            @Value("${telegram.bot-token}") String botToken,
            @Value("${telegram.chat-id}") String chatId) {
        return new TelegramNotifier(new TelegramConfig(botToken, chatId));
    }
}
```

```properties
telegram.bot-token=${TELEGRAM_BOT_TOKEN}
telegram.chat-id=${TELEGRAM_CHAT_ID}
```

`TelegramNotifier` is immutable and thread-safe, so one instance can serve the whole application.

## Behavior

| Topic | Behavior |
|---|---|
| Formatting | Messages are sent without `parse_mode`, so stack traces and names containing `_` or `*` are delivered as written. |
| Long messages | Text above 4096 characters is sent as several messages, in order, split at line breaks when possible and never inside an emoji. |
| Captions | Captions above 1024 characters are shortened and end with `…`. |
| Empty input | An empty message or file name throws `IllegalArgumentException`. |
| Telegram errors | Non-2xx responses throw `TelegramException`; `getStatusCode()` returns the HTTP status. |
| Network errors | Throw `TelegramException` with status `-1` and the original exception as the cause. |
| Timeouts | 10 seconds to connect and 30 seconds per request. |

To use a proxy, a local Bot API server or custom timeouts, pass your own `HttpClient` and base URL:

```java
new TelegramNotifier(config, HttpClient.newBuilder().proxy(proxySelector).build(),
        URI.create("https://api.telegram.org/"));
```

## Development

```bash
./gradlew build
```

The tests run against a local HTTP server and never call Telegram. More details are in [docs/DECISIONS.md](docs/DECISIONS.md).

## License

Distributed under the MIT License. See [LICENSE](LICENSE).
# estudos-mcp
