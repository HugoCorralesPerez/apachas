package com.hugocorrales.apachas.activity;

import java.time.Instant;
import java.util.List;

import com.hugocorrales.apachas.group.GroupAccess;
import com.hugocorrales.apachas.user.CurrentUser;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ActivityController {

    private final ActivityService service;
    private final GroupAccess access;

    public ActivityController(ActivityService service, GroupAccess access) {
        this.service = service;
        this.access = access;
    }

    public record ActivityResponse(Long id, String actor, String message, Instant createdAt) {
    }

    @GetMapping("/api/groups/{groupId}/activity")
    List<ActivityResponse> latest(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        access.requireMember(groupId, user.id());
        return service.latest(groupId).stream()
                .map(a -> new ActivityResponse(a.getId(), a.getActorName(), a.getMessage(), a.getCreatedAt()))
                .toList();
    }
}
