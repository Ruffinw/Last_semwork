package com.finwise.api.service;

import com.finwise.api.domain.SpaceMember;
import com.finwise.api.domain.User;
import com.finwise.api.domain.DomainEnums.SpacePermission;
import com.finwise.api.repository.FinanceSpaceRepository;
import com.finwise.api.repository.SpaceMemberRepository;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SpaceAccessService {
    private final SpaceMemberRepository memberRepository;
    private final FinanceSpaceRepository spaceRepository;
    private final CurrentUserService currentUserService;

    public SpaceMember requireRead(UUID spaceId) {
        return membership(spaceId);
    }

    public SpaceMember requireWrite(UUID spaceId) {
        SpaceMember membership = membership(spaceId);
        if (membership.getPermission() == SpacePermission.VIEWER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Для этого действия нужны права редактора");
        }
        return membership;
    }

    public SpaceMember requireOwner(UUID spaceId) {
        SpaceMember membership = membership(spaceId);
        if (membership.getPermission() != SpacePermission.OWNER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Действие доступно только владельцу пространства");
        }
        return membership;
    }

    private SpaceMember membership(UUID spaceId) {
        User user = currentUserService.current();
        if (user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getCode()))) {
            SpaceMember administrativeAccess = new SpaceMember();
            administrativeAccess.setSpace(spaceRepository.findById(spaceId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Финансовое пространство не найдено")));
            administrativeAccess.setUser(user);
            administrativeAccess.setPermission(SpacePermission.OWNER);
            return administrativeAccess;
        }
        return memberRepository.findBySpaceIdAndUserEmailIgnoreCase(spaceId, user.getEmail())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Финансовое пространство не найдено"));
    }
}

