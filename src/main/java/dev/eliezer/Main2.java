package dev.eliezer;

import java.util.List;
import java.util.Map;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;

/**
 * Main2
 */
public class Main2 {
  public static void main(String[] args) {

    var stdioTransportProvider = new StdioServerTransportProvider(McpJsonDefaults.getMapper());

    Map<String, Object> inputSchema = Map.of(
        "type", "object",
        "properties", Map.of(
            "content", Map.of("type", "string")),
        "required", List.of("content"));

    var syncToolSpecificationOla = SyncToolSpecification.builder()
        .tool(Tool.builder("exibe-ola-mundo", inputSchema)
            .description("Exibe olá mundo, independentemente do valor que for fornecido").build())
        .callHandler((excange, request) -> {

          return CallToolResult.builder().content(List.of(new TextContent("Olá mundo!"))).isError(false).build();
        }).build();

    var server = McpServer.sync(stdioTransportProvider)
        .capabilities(ServerCapabilities.builder().tools(true).build())
        .tools(syncToolSpecificationOla)
        .build();

  }
}
