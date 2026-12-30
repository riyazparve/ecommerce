package com.riyaz.ecom.aft;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

final class HttpTestClient {
    static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private HttpTestClient() {
    }

    static HttpResponse<String> get(String baseUrl, String path) throws IOException, InterruptedException {
        return send(baseUrl, "GET", path, null);
    }

    static HttpResponse<String> send(String baseUrl, String method, String path, String body)
            throws IOException, InterruptedException {
        return sendWithHeader(baseUrl, method, path, body, null);
    }

    static HttpResponse<String> sendWithHeader(
            String baseUrl, String method, String path, String body, String authorization)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(trimTrailingSlash(baseUrl) + path))
                .timeout(AftConfig.REQUEST_TIMEOUT)
                .header("Accept", "application/json");
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        try {
            return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IOException("Unable to reach " + method + " " + baseUrl + path
                    + "; verify the service is running and its AFT URL is correct.", e);
        }
    }

    static String json(Object value) throws IOException {
        return JSON.writeValueAsString(value);
    }

    static JsonNode parseJson(String body) throws IOException {
        return JSON.readTree(body);
    }

    private static String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
