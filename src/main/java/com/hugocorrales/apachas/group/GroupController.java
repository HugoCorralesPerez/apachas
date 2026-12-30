package com.hugocorrales.apachas.group;

import java.util.List;

import com.hugocorrales.apachas.group.GroupDtos.AddMemberRequest;
import com.hugocorrales.apachas.group.GroupDtos.CreateGroupRequest;
import com.hugocorrales.apachas.group.GroupDtos.GroupListItem;
import com.hugocorrales.apachas.group.GroupDtos.GroupResponse;
import com.hugocorrales.apachas.group.GroupDtos.InvitePreview;
import com.hugocorrales.apachas.group.GroupDtos.JoinRequest;
import com.hugocorrales.apachas.group.GroupDtos.RenameGroupRequest;
import com.hugocorrales.apachas.user.CurrentUser;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class GroupController {

    private final GroupService service;

    public GroupController(GroupService service) {
        this.service = service;
    }

    @GetMapping("/groups")
    List<GroupListItem> list(@AuthenticationPrincipal CurrentUser user) {
        return service.list(user);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    GroupResponse create(@Valid @RequestBody CreateGroupRequest request, @AuthenticationPrincipal CurrentUser user) {
        return service.create(request, user);
    }

    @GetMapping("/groups/{groupId}")
    GroupResponse get(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        return service.get(groupId, user);
    }

    @PutMapping("/groups/{groupId}")
    GroupResponse rename(@PathVariable Long groupId, @Valid @RequestBody RenameGroupRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.rename(groupId, request.name(), user);
    }

    @DeleteMapping("/groups/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        service.delete(groupId, user);
    }

    @PostMapping("/groups/{groupId}/invite")
    GroupResponse rotateInvite(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        return service.rotateInvite(groupId, user);
    }

    @PostMapping("/groups/{groupId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    GroupResponse addMember(@PathVariable Long groupId, @Valid @RequestBody AddMemberRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.addMember(groupId, request.name(), user);
    }

    @DeleteMapping("/groups/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@PathVariable Long groupId, @PathVariable Long memberId,
            @AuthenticationPrincipal CurrentUser user) {
        service.removeMember(groupId, memberId, user);
    }

    @GetMapping("/invites/{code}")
    InvitePreview previewInvite(@PathVariable String code, @AuthenticationPrincipal CurrentUser user) {
        return service.previewInvite(code, user);
    }

    @PostMapping("/invites/{code}/join")
    GroupResponse join(@PathVariable String code, @RequestBody JoinRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.join(code, request.memberId(), user);
    }
}
