package telegram.bot.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Usa um servidor HTTP local no lugar da Bot API; nenhum teste chama o Telegram. */
class TelegramNotifierTest {

    private static final String TOKEN = "123456:ABC-def_teste";
    private static final TelegramConfig CONFIG = new TelegramConfig(TOKEN, "-100987");

    private record Recebida(String metodo, String caminho, String tipo, byte[] corpo) {
        String texto() {
            return new String(corpo, StandardCharsets.UTF_8);
        }

        Map<String, String> formulario() {
            return Arrays.stream(texto().split("&"))
                    .map(par -> par.split("=", 2))
                    .collect(Collectors.toMap(p -> p[0], p -> URLDecoder.decode(p[1], StandardCharsets.UTF_8)));
        }
    }

    private final List<Recebida> recebidas = new CopyOnWriteArrayList<>();
    private HttpServer servidor;
    private volatile int status = 200;
    private volatile String resposta = "{\"ok\":true,\"result\":{}}";

    @BeforeEach
    void iniciar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            recebidas.add(new Recebida(troca.getRequestMethod(), troca.getRequestURI().getPath(),
                    troca.getRequestHeaders().getFirst("Content-Type"), troca.getRequestBody().readAllBytes()));
            byte[] corpo = resposta.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, corpo.length);
            troca.getResponseBody().write(corpo);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private TelegramNotifier notificador() {
        URI base = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/");
        return new TelegramNotifier(CONFIG, HttpClient.newHttpClient(), base);
    }

    @Test
    void enviaMensagemComoFormularioSemParseMode() {
        notificador().enviarMensagem("Erro em user_service: ação & ✓");

        assertEquals(1, recebidas.size());
        Recebida recebida = recebidas.get(0);
        assertEquals("POST", recebida.metodo());
        assertEquals("/bot" + TOKEN + "/sendMessage", recebida.caminho());
        assertTrue(recebida.tipo().startsWith("application/x-www-form-urlencoded"));
        assertEquals(Map.of("chat_id", "-100987", "text", "Erro em user_service: ação & ✓"), recebida.formulario());
    }

    @Test
    void divideMensagemLongaEmPartesEnviadasEmOrdem() {
        String linha = "x".repeat(99) + "\n";
        String mensagem = linha.repeat(100);

        notificador().enviarMensagem(mensagem);

        List<String> partes = recebidas.stream().map(r -> r.formulario().get("text")).collect(Collectors.toList());
        assertEquals(3, partes.size());
        assertTrue(partes.stream().allMatch(p -> p.length() <= TelegramNotifier.LIMITE_MENSAGEM));
        assertTrue(partes.stream().allMatch(p -> p.endsWith("\n")), "deve quebrar em fim de linha");
        assertEquals(mensagem, String.join("", partes));
    }

    @Test
    void naoSeparaCaracteresDeDoisCharsNaDivisao() {
        String texto = "a".repeat(TelegramNotifier.LIMITE_MENSAGEM - 1) + "😀" + "fim";

        List<String> partes = TelegramNotifier.dividir(texto, TelegramNotifier.LIMITE_MENSAGEM);

        assertEquals(texto, String.join("", partes));
        assertTrue(partes.get(1).startsWith("😀"));
    }

    @Test
    void erroDoTelegramTrazStatusEDescricaoSemToken() {
        status = 400;
        resposta = "{\"ok\":false,\"error_code\":400,\"description\":\"Bad Request: chat not found\"}";

        TelegramException erro = assertThrows(TelegramException.class, () -> notificador().enviarMensagem("oi"));

        assertEquals(400, erro.getStatusCode());
        assertTrue(erro.getMessage().contains("Bad Request: chat not found"), erro.getMessage());
        assertFalse(erro.getMessage().contains(TOKEN));
    }

    @Test
    void falhaDeRedeViraTelegramExceptionSemToken() throws IOException {
        int portaFechada;
        try (ServerSocket socket = new ServerSocket(0)) {
            portaFechada = socket.getLocalPort();
        }
        TelegramNotifier semServidor = new TelegramNotifier(CONFIG, HttpClient.newHttpClient(),
                URI.create("http://127.0.0.1:" + portaFechada));

        TelegramException erro = assertThrows(TelegramException.class, () -> semServidor.enviarMensagem("oi"));

        assertEquals(-1, erro.getStatusCode());
        for (Throwable atual = erro; atual != null; atual = atual.getCause()) {
            assertFalse(String.valueOf(atual.getMessage()).contains(TOKEN), "token exposto em " + atual);
        }
    }

    @Test
    void enviaBytesComoDocumentoMultipart() {
        byte[] pdf = {'%', 'P', 'D', 'F', 0, (byte) 0xFF};

        notificador().enviarBytes(pdf, "relatório \"mensal\".pdf", "Relatório de dezembro");

        Recebida recebida = recebidas.get(0);
        assertEquals("/bot" + TOKEN + "/sendDocument", recebida.caminho());
        assertTrue(recebida.tipo().startsWith("multipart/form-data; boundary="));
        String corpo = new String(recebida.corpo(), StandardCharsets.ISO_8859_1);
        String utf8 = recebida.texto();
        assertTrue(utf8.contains("name=\"chat_id\"\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n-100987\r\n"));
        assertTrue(utf8.contains("\r\n\r\nRelatório de dezembro\r\n"));
        assertTrue(utf8.contains("filename=\"relatório _mensal_.pdf\""));
        assertTrue(corpo.contains("\r\n\r\n%PDF\u0000ÿ\r\n--"), "bytes do arquivo intactos");
    }

    @Test
    void enviaArquivoDoDiscoComONomeDele(@TempDir Path pasta) throws IOException {
        Path log = Files.writeString(pasta.resolve("app.log"), "linha de log");

        notificador().enviarArquivo(log, null);

        String corpo = recebidas.get(0).texto();
        assertTrue(corpo.contains("filename=\"app.log\""));
        assertTrue(corpo.contains("linha de log"));
        assertFalse(corpo.contains("name=\"caption\""), "sem legenda quando nula");
    }

    @Test
    void encurtaLegendaAcimaDoLimite() {
        notificador().enviarBytes(new byte[] {1}, "a.bin", "L".repeat(2000));

        String corpo = recebidas.get(0).texto();
        String legenda = corpo.substring(corpo.indexOf("L"), corpo.indexOf("…") + 1);
        assertEquals(TelegramNotifier.LIMITE_LEGENDA, legenda.length());
    }

    @Test
    void envioAssincronoCompletaEFalhaComTelegramException() {
        notificador().enviarMensagemAsync("evento").join();
        assertEquals("evento", recebidas.get(0).formulario().get("text"));

        status = 500;
        CompletionException erro = assertThrows(CompletionException.class,
                () -> notificador().enviarMensagemAsync("falha").join());
        assertInstanceOf(TelegramException.class, erro.getCause());
    }

    @Test
    void validaEntradas() {
        TelegramNotifier notificador = notificador();
        assertThrows(IllegalArgumentException.class, () -> notificador.enviarMensagem(" "));
        assertThrows(IllegalArgumentException.class, () -> notificador.enviarBytes(new byte[0], "", null));
        assertTrue(recebidas.isEmpty());
    }

    @Test
    void configValidaENaoExpoeOToken() {
        assertThrows(IllegalArgumentException.class, () -> new TelegramConfig("", "1"));
        assertThrows(IllegalArgumentException.class, () -> new TelegramConfig("123:abc", null));
        IllegalArgumentException invalido = assertThrows(IllegalArgumentException.class,
                () -> new TelegramConfig("123:abc def", "1"));
        assertFalse(invalido.getMessage().contains("abc def"));

        TelegramConfig config = new TelegramConfig("  " + TOKEN + "  ", " -100987 ");
        assertEquals(TOKEN, config.botToken());
        assertEquals("-100987", config.chatId());
        assertFalse(config.toString().contains(TOKEN));
        assertEquals("TelegramConfig[botToken=***, chatId=-100987]", config.toString());
    }

    @Test
    void factoryCriaNotificador() {
        assertInstanceOf(TelegramNotifier.class, TelegramNotifierFactory.create(CONFIG));
    }
}
