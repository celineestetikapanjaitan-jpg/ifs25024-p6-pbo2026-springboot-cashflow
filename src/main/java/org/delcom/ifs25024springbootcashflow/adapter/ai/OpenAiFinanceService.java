package org.delcom.ifs25024springbootcashflow.adapter.ai;

import org.delcom.ifs25024springbootcashflow.adapter.json.MiniJson;
import org.delcom.ifs25024springbootcashflow.domain.entity.AiGeneratedTransaction;
import org.delcom.ifs25024springbootcashflow.domain.entity.TransactionType;
import org.delcom.ifs25024springbootcashflow.domain.exception.AiServiceException;
import org.delcom.ifs25024springbootcashflow.domain.repository.IFinanceAiService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Adapter layanan AI berbasis API kompatibel OpenAI ({@code POST {endpoint}/chat/completions}).
 * Endpoint, kunci, dan model dibaca dari konfigurasi (OPENAI_ENDPOINT, OPENAI_KEY, OPENAI_MODEL).
 */
public class OpenAiFinanceService implements IFinanceAiService {

    static final String SYSTEM_PROMPT = "Kamu adalah asisten pencatat keuangan. Ubah deskripsi pengguna menjadi "
            + "daftar transaksi. Balas HANYA dengan JSON array tanpa teks lain, setiap elemen berbentuk "
            + "{\"description\": string, \"amount\": bilangan bulat rupiah > 0, \"type\": \"INCOME\" atau \"EXPENSE\"}.";

    private final HttpClient client = HttpClient.newHttpClient();
    private final String endpoint;
    private final String apiKey;
    private final String model;

    public OpenAiFinanceService(String endpoint, String apiKey, String model) {
        this.endpoint = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public List<AiGeneratedTransaction> generateTransactions(String prompt) throws AiServiceException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiServiceException("OPENAI_KEY belum diatur");
        }
        String content = requestCompletion(prompt);
        try {
            return parseTransactions(content);
        } catch (IllegalArgumentException ex) {
            throw new AiServiceException("Jawaban AI tidak valid: " + ex.getMessage(), ex);
        }
    }

    private String requestCompletion(String prompt) throws AiServiceException {
        String body = "{\"model\":" + MiniJson.quote(model) + ",\"temperature\":0.2,\"messages\":["
                + "{\"role\":\"system\",\"content\":" + MiniJson.quote(SYSTEM_PROMPT) + "},"
                + "{\"role\":\"user\",\"content\":" + MiniJson.quote(prompt) + "}]}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint + "/chat/completions"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiServiceException("Permintaan ke layanan AI dibatalkan", ex);
        } catch (IOException ex) {
            throw new AiServiceException("Tidak dapat menghubungi layanan AI", ex);
        }
        if (response.statusCode() / 100 != 2) {
            throw new AiServiceException("Layanan AI menjawab status " + response.statusCode());
        }
        try {
            return extractContent(response.body());
        } catch (IllegalArgumentException ex) {
            throw new AiServiceException("Jawaban AI tidak valid: " + ex.getMessage(), ex);
        }
    }

    /** Mengambil teks choices[0].message.content dari jawaban chat completion. */
    @SuppressWarnings("unchecked")
    private static String extractContent(String responseBody) {
        Map<String, Object> root = MiniJson.cast(MiniJson.parse(responseBody), Map.class, "respons");
        List<Object> choices = MiniJson.cast(root.get("choices"), List.class, "choices");
        if (choices.isEmpty()) {
            throw new IllegalArgumentException("choices kosong");
        }
        Map<String, Object> first = MiniJson.cast(choices.get(0), Map.class, "choice");
        Map<String, Object> message = MiniJson.cast(first.get("message"), Map.class, "message");
        return MiniJson.cast(message.get("content"), String.class, "content");
    }

    /** Mengubah teks jawaban (JSON array, boleh dibungkus code fence) menjadi daftar transaksi. */
    @SuppressWarnings("unchecked")
    static List<AiGeneratedTransaction> parseTransactions(String content) {
        List<Object> array = MiniJson.cast(MiniJson.parse(stripCodeFence(content)), List.class, "daftar transaksi");
        if (array.isEmpty()) {
            throw new IllegalArgumentException("AI tidak menghasilkan transaksi");
        }
        List<AiGeneratedTransaction> result = new ArrayList<>();
        for (Object element : array) {
            Map<String, Object> item = MiniJson.cast(element, Map.class, "transaksi");
            String description = MiniJson.cast(item.get("description"), String.class, "description").trim();
            long amount = Math.round(MiniJson.cast(item.get("amount"), Double.class, "amount"));
            if (description.isEmpty() || amount <= 0) {
                throw new IllegalArgumentException("keterangan kosong atau jumlah tidak positif");
            }
            result.add(new AiGeneratedTransaction(description, amount,
                    parseType(MiniJson.cast(item.get("type"), String.class, "type"))));
        }
        return result;
    }

    private static TransactionType parseType(String text) {
        return switch (text.trim().toUpperCase(Locale.ROOT)) {
            case "INCOME", "PEMASUKAN" -> TransactionType.INCOME;
            case "EXPENSE", "PENGELUARAN" -> TransactionType.EXPENSE;
            default -> throw new IllegalArgumentException("tipe tidak dikenal: " + text);
        };
    }

    private static String stripCodeFence(String content) {
        String text = content.trim();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            int lastFence = text.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                return text.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return text;
    }
}
