package com.example;

import java.net.http.*;
import java.net.URI;
import java.nio.file.*;
import java.io.*;
import java.util.Base64;
import com.fasterxml.jackson.databind.*;

public class OpenAIImageGen {
    // ضع هنا مفتاح OpenAI الخاص بك كـ env var: OPENAI_API_KEY
    private static final String OPENAI_API_KEY = System.getenv("OPENAI_API_KEY");
    private static final HttpClient client = HttpClient.newHttpClient();
    private static final ObjectMapper M = new ObjectMapper();

    public static void main(String[] args) throws Exception {
        if (OPENAI_API_KEY == null || OPENAI_API_KEY.isBlank()) {
            System.err.println("Set OPENAI_API_KEY env var first.");
            System.exit(1);
        }
        if (args.length == 0) {
            System.out.println("Usage: java -cp target/... com.example.OpenAIImageGen \"your prompt here\"");
            return;
        }
        String prompt = args[0];

        // Build request body (example compatible with OpenAI Image generation)
        ObjectNode body = M.createObjectNode();
        body.put("prompt", prompt);
        body.put("n", 1);
        body.put("size", "1024x1024"); // adjust if needed

        HttpRequest req = HttpRequest.newBuilder()
            .uri(new URI("https://api.openai.com/v1/images/generations"))
            .header("Authorization", "Bearer " + OPENAI_API_KEY)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();

        System.out.println("Sending request...");
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            System.err.println("OpenAI API returned status: " + resp.statusCode());
            System.err.println(resp.body());
            return;
        }

        // Parse response (OpenAI may return base64 or URL depending on endpoint/version)
        JsonNode root = M.readTree(resp.body());
        // Old DALL·E style: data[0].b64_json
        if (root.has("data") && root.get("data").isArray() && root.get("data").get(0).has("b64_json")) {
            String b64 = root.get("data").get(0).get("b64_json").asText();
            byte[] bytes = Base64.getDecoder().decode(b64);
            Path out = Paths.get("generated.png");
            Files.write(out, bytes);
            System.out.println("Saved generated.png");
            return;
        }
        // Newer: data[0].url -> fetch URL
        if (root.has("data") && root.get("data").isArray() && root.get("data").get(0).has("url")) {
            String url = root.get("data").get(0).get("url").asText();
            System.out.println("Image URL: " + url);
            // download and save
            HttpRequest picReq = HttpRequest.newBuilder().uri(new URI(url)).GET().build();
            HttpResponse<Path> picResp = client.send(picReq, HttpResponse.BodyHandlers.ofFile(Paths.get("generated.png")));
            if (picResp.statusCode() / 100 == 2) System.out.println("Saved generated.png");
            else System.err.println("Failed to download image: " + picResp.statusCode());
            return;
        }
        System.err.println("Unexpected response format: " + root.toString());
    }
}
