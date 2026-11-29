package com.fitjanta.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Sends emails through Brevo's transactional email API (free: 300 emails/day).
 * Uses HTTPS, which works on hosts that block SMTP ports (e.g. Render free plan).
 *
 * Configure with environment variables:
 *   BREVO_API_KEY   - API key from Brevo (SMTP & API > API keys)
 *   MAIL_FROM       - a sender email verified in Brevo
 *   MAIL_FROM_NAME  - display name (default "FitJanta")
 */
@Service
public class MailService {

    private final String apiKey;
    private final String from;
    private final String fromName;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public MailService(@Value("${BREVO_API_KEY:}") String apiKey,
                       @Value("${MAIL_FROM:}") String from,
                       @Value("${MAIL_FROM_NAME:FitJanta}") String fromName) {
        this.apiKey = apiKey;
        this.from = from;
        this.fromName = fromName;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !from.isBlank();
    }

    /** Returns true if the email was accepted by the provider. */
    public boolean send(String toEmail, String toName, String subject, String html) {
        if (!isConfigured()) return false;
        String body = "{"
                + "\"sender\":{\"name\":" + json(fromName) + ",\"email\":" + json(from) + "},"
                + "\"to\":[{\"email\":" + json(toEmail) + ",\"name\":" + json(toName == null ? toEmail : toName) + "}],"
                + "\"subject\":" + json(subject) + ","
                + "\"htmlContent\":" + json(html)
                + "}";
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                System.err.println("FitJanta mail: Brevo returned " + res.statusCode() + " " + res.body());
                return false;
            }
            return true;
        } catch (Exception e) {
            System.err.println("FitJanta mail: sending failed: " + e.getMessage());
            return false;
        }
    }

    public String resetCodeEmail(String name, String code) {
        String first = name == null ? "Athlete" : name.trim().split("\\s+")[0];
        return """
                <div style="background:#0b0b0d;padding:32px 16px;font-family:Arial,Helvetica,sans-serif">
                  <div style="max-width:460px;margin:0 auto;background:#141416;border:1px solid #3a3224;border-radius:18px;padding:32px;color:#f3efe6">
                    <div style="font-size:22px;font-weight:800;letter-spacing:3px;color:#d4af37">FITJANTA</div>
                    <p style="color:#bfb7a6;margin:24px 0 8px">Hi %s,</p>
                    <p style="color:#bfb7a6;margin:0 0 20px">Use this code to reset your FitJanta password. It expires in 15 minutes.</p>
                    <div style="font-size:36px;font-weight:800;letter-spacing:10px;text-align:center;color:#0b0b0d;background:linear-gradient(135deg,#f3d98b,#d4af37,#a8822a);border-radius:12px;padding:16px 0">%s</div>
                    <p style="color:#7d7667;font-size:12px;margin:24px 0 0">If you didn't ask for this, you can ignore this email. Your password stays the same.</p>
                  </div>
                </div>
                """.formatted(escape(first), code);
    }

    private static String json(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
