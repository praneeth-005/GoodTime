package com.astralis.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public interface GoogleTokenVerifier {
    record VerifiedUser(String sub, String email, String name, String avatarUrl) {}

    VerifiedUser verifyAccessToken(String accessToken, String expectedClientId);
    VerifiedUser verifyIdToken(String idToken, String expectedClientId);

    @Component
    final class HttpGoogleTokenVerifier implements GoogleTokenVerifier {
        private final RestClient client;

        public HttpGoogleTokenVerifier(@Value("${astralis.google-client-id:}") String unused) {
            this.client = RestClient.create();
        }

        @Override
        public VerifiedUser verifyAccessToken(String accessToken, String expectedClientId) {
            try {
                JsonNode info = client.get()
                        .uri("https://www.googleapis.com/oauth2/v3/tokeninfo?access_token={token}", accessToken)
                        .retrieve().body(JsonNode.class);
                String aud = text(info, "aud");
                String azp = text(info, "azp");
                if (!expectedClientId.equals(aud) && !expectedClientId.equals(azp)) {
                    throw new IllegalArgumentException("Google token does not match this application.");
                }
                JsonNode profile = client.get()
                        .uri("https://www.googleapis.com/oauth2/v3/userinfo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve().body(JsonNode.class);
                return toUser(profile);
            } catch (RestClientException error) {
                throw new IllegalArgumentException("Google sign-in could not be verified. Please try again.");
            }
        }

        @Override
        public VerifiedUser verifyIdToken(String idToken, String expectedClientId) {
            try {
                JsonNode info = client.get()
                        .uri("https://oauth2.googleapis.com/tokeninfo?id_token={token}", idToken)
                        .retrieve().body(JsonNode.class);
                if (!expectedClientId.equals(text(info, "aud"))) {
                    throw new IllegalArgumentException("Google token does not match this application.");
                }
                return toUser(info);
            } catch (RestClientException error) {
                throw new IllegalArgumentException("Google sign-in could not be verified. Please try again.");
            }
        }

        private static VerifiedUser toUser(JsonNode node) {
            if (node == null) throw new IllegalArgumentException("Google user profile was empty.");
            String sub = text(node, "sub");
            String email = text(node, "email");
            String verified = text(node, "email_verified");
            if (sub == null || email == null || (!"true".equalsIgnoreCase(verified) && !node.path("email_verified").asBoolean(false))) {
                throw new IllegalArgumentException("A verified Google email address is required.");
            }
            return new VerifiedUser(sub, email, text(node, "name"), text(node, "picture"));
        }

        private static String text(JsonNode node, String field) {
            JsonNode value = node == null ? null : node.get(field);
            return value == null || value.isNull() ? null : value.asText();
        }
    }
}
