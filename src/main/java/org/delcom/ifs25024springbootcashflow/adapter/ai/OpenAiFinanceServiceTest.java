package org.delcom.ifs25024springbootcashflow.adapter.ai;

import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tes adapter AI memakai server HTTP lokal palsu; tidak pernah menghubungi layanan AI asli. */
class OpenAiFinanceServiceTest {

    private HttpServer server;
    private int status;
    private String responseBody;
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> authHeader = new AtomicReference<>();
    private final AtomicReference<String> requestPath = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        status = 200;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    private static String completion(String content) {
        return "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":"
                + org.delcom.ifs25024springbootcashflow.adapter.json.MiniJson.quote(content) + "}}]}";
    }

    @Test
    void sendsChatCompletionRequestAndParsesAnswer() throws Exception {
        responseBody = completion("[{\"description\":\" Gaji \",\"amount\":5000000,\"type\":\"INCOME\"},"
                + "{\"description\":\"Makan\",\"amount\":25000.4,\"type\":\"pengeluaran\"}]");

        List<AiGeneratedTransaction> items =
                new OpenAiFinanceService(url() + "/", "secret", "gpt-x").generateTransactions("gaji \"5 juta\"");

        assertEquals(2, items.size());
        assertEquals(new AiGeneratedTransaction("Gaji", 5_000_000L, TransactionType.INCOME), items.get(0));
        assertEquals(new AiGeneratedTransaction("Makan", 25_000L, TransactionType.EXPENSE), items.get(1));
        assertEquals("/v1/chat/completions", requestPath.get());
        assertEquals("Bearer secret", authHeader.get());
        assertTrue(requestBody.get().contains("\"model\":\"gpt-x\""));
        assertTrue(requestBody.get().contains("gaji \\\"5 juta\\\""));
    }

    @Test
    void acceptsEndpointWithoutTrailingSlashAndCodeFence() throws Exception {
        responseBody = completion("```json\n[{\"description\":\"Parkir\",\"amount\":5000,\"type\":\"EXPENSE\"}]\n```");

        List<AiGeneratedTransaction> items =
                new OpenAiFinanceService(url(), "k", "m").generateTransactions("parkir");

        assertEquals(1, items.size());
        assertEquals("Parkir", items.get(0).description());
    }

    @Test
    void rejectsMissingApiKeyBeforeAnyRequest() {
        requestPath.set(null);

        assertEquals("OPENAI_KEY belum diatur", assertThrows(AiServiceException.class,
                () -> new OpenAiFinanceService(url(), null, "m").generateTransactions("x")).getMessage());
        assertThrows(AiServiceException.class,
                () -> new OpenAiFinanceService(url(), "  ", "m").generateTransactions("x"));
        assertEquals(null, requestPath.get());
    }

    @Test
    void reportsHttpErrorStatus() {
        status = 401;
        responseBody = "{\"error\":\"unauthorized\"}";

        assertEquals("Layanan AI menjawab status 401", assertThrows(AiServiceException.class,
                () -> new OpenAiFinanceService(url(), "k", "m").generateTransactions("x")).getMessage());
    }

    @Test
    void reportsMalformedEnvelope() {
        OpenAiFinanceService service = new OpenAiFinanceService(url(), "k", "m");
        for (String body : List.of("bukan json", "[]", "{}", "{\"choices\":[]}", "{\"choices\":[1]}",
                "{\"choices\":[{}]}", "{\"choices\":[{\"message\":{}}]}",
                "{\"choices\":[{\"message\":{\"content\":5}}]}")) {
            responseBody = body;
            assertTrue(assertThrows(AiServiceException.class, () -> service.generateTransactions("x"))
                    .getMessage().startsWith("Jawaban AI tidak valid"), body);
        }
    }

    @Test
    void reportsInvalidTransactionContent() {
        OpenAiFinanceService service = new OpenAiFinanceService(url(), "k", "m");
        for (String content : List.of("teks biasa", "{}", "[]", "[1]", "[{}]",
                "[{\"description\":1,\"amount\":1,\"type\":\"INCOME\"}]",
                "[{\"description\":\"a\",\"amount\":\"1\",\"type\":\"INCOME\"}]",
                "[{\"description\":\"a\",\"amount\":1,\"type\":5}]",
                "[{\"description\":\"  \",\"amount\":1,\"type\":\"INCOME\"}]",
                "[{\"description\":\"a\",\"amount\":0,\"type\":\"INCOME\"}]",
                "[{\"description\":\"a\",\"amount\":-3,\"type\":\"INCOME\"}]",
                "[{\"description\":\"a\",\"amount\":1,\"type\":\"TRANSFER\"}]")) {
            responseBody = completion(content);
            assertTrue(assertThrows(AiServiceException.class, () -> service.generateTransactions("x"))
                    .getMessage().startsWith("Jawaban AI tidak valid"), content);
        }
    }

    @Test
    void parsesCodeFenceVariants() {
        String item = "[{\"description\":\"a\",\"amount\":1,\"type\":\"INCOME\"}]";

        assertEquals(1, OpenAiFinanceService.parseTransactions("```\n" + item + "```").size());
        assertThrows(IllegalArgumentException.class, () -> OpenAiFinanceService.parseTransactions("```" + item));
        assertThrows(IllegalArgumentException.class, () -> OpenAiFinanceService.parseTransactions("```\n" + item));
    }

    @Test
    void reportsConnectionFailure() throws IOException {
        int closedPort;
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        AiServiceException ex = assertThrows(AiServiceException.class,
                () -> new OpenAiFinanceService("http://127.0.0.1:" + closedPort, "k", "m").generateTransactions("x"));

        assertEquals("Tidak dapat menghubungi layanan AI", ex.getMessage());
        assertTrue(!Thread.currentThread().isInterrupted());
    }

    @Test
    void keepsInterruptFlagWhenInterrupted() {
        responseBody = completion("[]");
        OpenAiFinanceService service = new OpenAiFinanceService(url(), "k", "m");

        Thread.currentThread().interrupt();
        try {
            AiServiceException ex = assertThrows(AiServiceException.class, () -> service.generateTransactions("x"));
            assertEquals("Permintaan ke layanan AI dibatalkan", ex.getMessage());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted(); // bersihkan flag agar tes lain tidak terganggu
        }
    }
}
