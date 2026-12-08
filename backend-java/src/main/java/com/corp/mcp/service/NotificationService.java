package com.corp.mcp.service;

import com.corp.mcp.entity.SysNotification;
import com.corp.mcp.mapper.SysNotificationMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * In-app notification persistence + optional WeCom / DingTalk compatible Webhook dispatcher.
 */
@Service
public class NotificationService {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final SysNotificationMapper notificationMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final String webhookUrl;

    public NotificationService(
            SysNotificationMapper notificationMapper,
            @Value("${app.notify-webhook-url:}") String webhookUrl) {
        this.notificationMapper = notificationMapper;
        this.webhookUrl = webhookUrl != null ? webhookUrl.trim() : "";
    }

    public SysNotification notifyUser(String userId, String title, String content, String category, String relatedOrderNo) {
        if (userId == null || userId.isBlank()) return null;
        SysNotification n = new SysNotification();
        n.setId("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        n.setUserId(userId);
        n.setTitle(title);
        n.setContent(content);
        n.setCategory(category != null ? category : "WORKFLOW");
        n.setRelatedOrderNo(relatedOrderNo);
        n.setIsRead(false);
        n.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        n.setWebhookStatus(dispatchWebhook(title, content));
        notificationMapper.insert(n);
        return n;
    }

    private String dispatchWebhook(String title, String content) {
        if (webhookUrl.isBlank()) return "IN_APP_ONLY";
        try {
            Map<String, Object> payload = Map.of(
                    "msgtype", "markdown",
                    "markdown", Map.of(
                            "title", title,
                            "content", "**" + title + "**\n> " + content
                    )
            );
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(4))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() >= 200 && resp.statusCode() < 300 ? "WEBHOOK_SENT" : "WEBHOOK_HTTP_" + resp.statusCode();
        } catch (Exception e) {
            return "WEBHOOK_FAILED";
        }
    }
}
