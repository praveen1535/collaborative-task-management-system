package com.praveen.taskmanager.service;

import com.praveen.taskmanager.dto.Dtos.EventDto;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Sends small "something changed" events to subscribed browsers.
 * The frontend reacts by refetching data over REST and showing a toast,
 * which is how a second open tab updates without a manual refresh.
 */
@Service
public class BroadcastService {

    private final SimpMessagingTemplate messaging;

    public BroadcastService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public void projectEvent(String type, Long projectId, String message, String actor) {
        EventDto event = new EventDto(type, projectId, null, message, actor);
        messaging.convertAndSend("/topic/projects", event);
        if (projectId != null) {
            messaging.convertAndSend("/topic/projects/" + projectId, event);
        }
    }

    public void taskEvent(String type, Long projectId, Long taskId, String message, String actor) {
        EventDto event = new EventDto(type, projectId, taskId, message, actor);
        messaging.convertAndSend("/topic/projects/" + projectId, event);
        messaging.convertAndSend("/topic/projects", event);
    }
}
