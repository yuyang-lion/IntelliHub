package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.SysNotification;
import com.corp.mcp.mapper.SysNotificationMapper;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final SysNotificationMapper notificationMapper;
    private final UserSessionContext sessionContext;
    private final IamMemoryStore iam;

    public NotificationController(SysNotificationMapper notificationMapper,
                                  UserSessionContext sessionContext,
                                  IamMemoryStore iam) {
        this.notificationMapper = notificationMapper;
        this.sessionContext = sessionContext;
        this.iam = iam;
    }

    @GetMapping
    public Map<String, Object> list() {
        String uid = sessionContext.getCurrentUserId(iam);
        List<SysNotification> items = notificationMapper.selectList(
                new LambdaQueryWrapper<SysNotification>()
                        .eq(SysNotification::getUserId, uid)
                        .orderByDesc(SysNotification::getCreatedAt)
                        .last("LIMIT 30"));
        long unread = items.stream().filter(n -> !Boolean.TRUE.equals(n.getIsRead())).count();
        return Map.of("unreadCount", unread, "items", items);
    }

    @PostMapping("/{id}/read")
    public Map<String, Object> markRead(@PathVariable String id) {
        String uid = sessionContext.getCurrentUserId(iam);
        SysNotification n = notificationMapper.selectById(id);
        if (n != null && uid.equals(n.getUserId())) {
            n.setIsRead(true);
            notificationMapper.updateById(n);
        }
        return Map.of("message", "已标记为已读");
    }

    @PostMapping("/read-all")
    public Map<String, Object> markAllRead() {
        String uid = sessionContext.getCurrentUserId(iam);
        List<SysNotification> unread = notificationMapper.selectList(
                new LambdaQueryWrapper<SysNotification>()
                        .eq(SysNotification::getUserId, uid)
                        .eq(SysNotification::getIsRead, false));
        for (SysNotification n : unread) {
            n.setIsRead(true);
            notificationMapper.updateById(n);
        }
        return Map.of("message", "已将全部通知标记为已读");
    }
}
