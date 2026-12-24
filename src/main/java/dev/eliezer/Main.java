package dev.eliezer;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.*;
import io.modelcontextprotocol.server.McpServerFeatures.*;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.*;
import java.util.*;

public class Main {

    public static void main(String[] args) {
        var transportProvider =
                new StdioServerTransportProvider(McpJsonDefaults.getMapper());

        McpSyncServer syncServer = McpServer.sync(transportProvider)
                .serverInfo("my-server", "1.0.0")
                .capabilities(ServerCapabilities.builder()
                        .resources(false, true) // subscribe=false, listChanged=true
                        .tools(true)
                        .prompts(true)
                        .logging()
                        .build())
                .build();

        syncServer.addTool(calculatorTool());
        syncServer.addResource(exampleResource());
        syncServer.addPrompt(greetingPrompt());

        // Não chame close() aqui: o servidor precisa continuar lendo o stdin.
    }

    private static SyncToolSpecification calculatorTool() {
        // JSON Schema dos argumentos que o cliente deve enviar
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "operation", Map.of(
                                "type", "string",
                                "enum", List.of("add", "subtract", "multiply", "divide")),
                        "a", Map.of("type", "number"),
                        "b", Map.of("type", "number")),
                "required", List.of("operation", "a", "b"));

        return SyncToolSpecification.builder()
                .tool(Tool.builder("calculator", schema)
                        .description("Basic calculator")
                        .build())
                .callHandler((exchange, request) -> {
                    String operation = (String) request.arguments().get("operation");
                    double a = ((Number) request.arguments().get("a")).doubleValue();
                    double b = ((Number) request.arguments().get("b")).doubleValue();

                    if (operation.equals("divide") && b == 0) {
                        return textResult("Divisão por zero não é permitida", true);
                    }

                    return switch (operation) {
                        case "add" -> textResult("Result: " + (a + b), false);
                        case "subtract" -> textResult("Result: " + (a - b), false);
                        case "multiply" -> textResult("Result: " + (a * b), false);
                        case "divide" -> textResult("Result: " + (a / b), false);
                        default -> textResult("Operação desconhecida: " + operation, true);
                    };
                })
                .build();
    }

    private static CallToolResult textResult(String text, boolean isError) {
        return CallToolResult.builder()
                .content(List.of(TextContent.builder(text).build()))
                .isError(isError)
                .build();
    }

    private static McpServerFeatures.SyncResourceSpecification exampleResource() {
        return new McpServerFeatures.SyncResourceSpecification(
                Resource.builder("custom://resource", "name")
                        .description("Recurso de exemplo")
                        .mimeType("text/plain")
                        .build(),
                (exchange, request) -> ReadResourceResult.builder(List.of(
                                TextResourceContents.builder(request.uri(), "Conteúdo do recurso")
                                        .mimeType("text/plain")
                                        .build()))
                        .build());
    }

    private static McpServerFeatures.SyncPromptSpecification greetingPrompt() {
        return new McpServerFeatures.SyncPromptSpecification(
                Prompt.builder("greeting")
                        .description("Gera uma saudação")
                        .arguments(List.of(
                                PromptArgument.builder("name")
                                        .description("Nome de quem será saudado")
                                        .required(true)
                                        .build()))
                        .build(),
                (exchange, request) -> {
                    String name = (String) request.arguments().get("name");
                    var message = PromptMessage.builder(
                                    Role.USER,
                                    TextContent.builder("Cumprimente " + name + " de forma amigável.").build())
                            .build();

                    return GetPromptResult.builder(List.of(message))
                            .description("Saudação personalizada")
                            .build();
                });
    }
}
