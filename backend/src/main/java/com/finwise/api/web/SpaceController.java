package com.finwise.api.web;

import com.finwise.api.service.SpaceService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/spaces")
@RequiredArgsConstructor
public class SpaceController {
    private final SpaceService service;

    @GetMapping
    List<SpaceView> list() { return service.list(); }

    @PostMapping
    SpaceView create(@Valid @RequestBody SpaceCreateRequest request) { return service.create(request); }

    @GetMapping("/{spaceId}/members")
    List<MemberView> members(@PathVariable UUID spaceId) { return service.members(spaceId); }

    @PostMapping("/{spaceId}/members")
    MemberView invite(@PathVariable UUID spaceId, @Valid @RequestBody MemberInviteRequest request) {
        return service.invite(spaceId, request);
    }

    @PatchMapping("/{spaceId}/members/{userId}")
    MemberView updateMember(@PathVariable UUID spaceId, @PathVariable UUID userId,
                            @Valid @RequestBody MemberPermissionRequest request) {
        return service.updateMember(spaceId, userId, request);
    }

    @DeleteMapping("/{spaceId}/members/{userId}")
    void removeMember(@PathVariable UUID spaceId, @PathVariable UUID userId) {
        service.removeMember(spaceId, userId);
    }
}

