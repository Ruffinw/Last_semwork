package com.finwise.api.service;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.SpacePermission;
import com.finwise.api.domain.DomainEnums.TransactionType;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SpaceService {
    private final FinanceSpaceRepository spaceRepository;
    private final SpaceMemberRepository memberRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CurrentUserService currentUserService;
    private final SpaceAccessService accessService;
    private final AuditService auditService;

    @Transactional
    public FinanceSpace createOwned(User owner, String name, String currency) {
        FinanceSpace space = new FinanceSpace();
        space.setName(name.trim());
        space.setCurrency(currency.toUpperCase(Locale.ROOT));
        space.setOwner(owner);
        spaceRepository.save(space);

        SpaceMember membership = new SpaceMember();
        membership.setSpace(space);
        membership.setUser(owner);
        membership.setPermission(SpacePermission.OWNER);
        memberRepository.save(membership);
        seedCategories(space);
        auditService.record(owner, space, "SPACE_CREATED", "Создано финансовое пространство «" + space.getName() + "»");
        return space;
    }

    @Transactional
    public SpaceView create(SpaceCreateRequest request) {
        User user = currentUserService.current();
        user.getRoles().add(roleRepository.findByCode("ROLE_OWNER")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Не настроена роль владельца финансового пространства")));
        userRepository.save(user);
        FinanceSpace space = createOwned(user, request.name(), request.currency());
        return toView(memberRepository.findBySpaceIdAndUserEmailIgnoreCase(space.getId(), user.getEmail()).orElseThrow());
    }

    @Transactional(readOnly = true)
    public List<SpaceView> list() {
        User current = currentUserService.current();
        if (isAdmin(current)) {
            return spaceRepository.findAll().stream()
                    .sorted(java.util.Comparator.comparing(FinanceSpace::getCreatedAt))
                    .map(this::toAdministrativeView).toList();
        }
        return memberRepository.findByUserEmailIgnoreCaseOrderByJoinedAtAsc(current.getEmail())
                .stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public List<MemberView> members(UUID spaceId) {
        accessService.requireRead(spaceId);
        return memberRepository.findBySpaceIdOrderByJoinedAtAsc(spaceId).stream()
                .map(member -> new MemberView(member.getUser().getId(), member.getUser().getEmail(),
                        member.getUser().getDisplayName(), member.getPermission(), member.getJoinedAt()))
                .toList();
    }

    @Transactional
    public MemberView invite(UUID spaceId, MemberInviteRequest request) {
        SpaceMember ownerMembership = accessService.requireOwner(spaceId);
        if (request.permission() == SpacePermission.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Приглашённому пользователю нельзя назначить роль владельца");
        }
        User invited = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Пользователь ещё не зарегистрирован. Попросите его создать учётную запись"));
        if (memberRepository.existsBySpaceIdAndUserId(spaceId, invited.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "Пользователь уже состоит в этом пространстве");
        }
        invited.getRoles().add(roleRepository.findByCode("ROLE_MEMBER").orElseThrow());
        userRepository.save(invited);

        SpaceMember membership = new SpaceMember();
        membership.setSpace(ownerMembership.getSpace());
        membership.setUser(invited);
        membership.setPermission(request.permission());
        memberRepository.save(membership);
        auditService.record(currentUserService.current(), ownerMembership.getSpace(), "MEMBER_INVITED",
                "Добавлен участник " + invited.getEmail() + " с правом " + request.permission());
        return new MemberView(invited.getId(), invited.getEmail(), invited.getDisplayName(),
                membership.getPermission(), membership.getJoinedAt());
    }

    @Transactional
    public MemberView updateMember(UUID spaceId, UUID userId, MemberPermissionRequest request) {
        SpaceMember administrativeMembership = accessService.requireOwner(spaceId);
        if (request.permission() == SpacePermission.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Передача владения выполняется отдельной операцией");
        }
        SpaceMember membership = memberRepository.findBySpaceIdAndUserId(spaceId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Участник не найден"));
        if (membership.getPermission() == SpacePermission.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Нельзя изменить права владельца пространства");
        }
        membership.setPermission(request.permission());
        memberRepository.save(membership);
        auditService.record(currentUserService.current(), administrativeMembership.getSpace(), "MEMBER_PERMISSION_CHANGED",
                membership.getUser().getEmail() + ": " + request.permission());
        return memberView(membership);
    }

    @Transactional
    public void removeMember(UUID spaceId, UUID userId) {
        SpaceMember administrativeMembership = accessService.requireOwner(spaceId);
        SpaceMember membership = memberRepository.findBySpaceIdAndUserId(spaceId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Участник не найден"));
        if (membership.getPermission() == SpacePermission.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Нельзя удалить владельца пространства");
        }
        String email = membership.getUser().getEmail();
        memberRepository.delete(membership);
        auditService.record(currentUserService.current(), administrativeMembership.getSpace(), "MEMBER_REMOVED",
                "Удалён участник " + email);
    }

    private SpaceView toView(SpaceMember membership) {
        FinanceSpace space = membership.getSpace();
        return new SpaceView(space.getId(), space.getName(), space.getCurrency(), space.getOwner().getId(),
                space.getOwner().getDisplayName(), membership.getPermission(),
                memberRepository.countBySpaceId(space.getId()), false, space.getCreatedAt());
    }

    private SpaceView toAdministrativeView(FinanceSpace space) {
        return new SpaceView(space.getId(), space.getName(), space.getCurrency(), space.getOwner().getId(),
                space.getOwner().getDisplayName(), SpacePermission.OWNER,
                memberRepository.countBySpaceId(space.getId()), true, space.getCreatedAt());
    }

    private MemberView memberView(SpaceMember membership) {
        return new MemberView(membership.getUser().getId(), membership.getUser().getEmail(),
                membership.getUser().getDisplayName(), membership.getPermission(), membership.getJoinedAt());
    }

    private boolean isAdmin(User user) {
        return user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getCode()));
    }

    private void seedCategories(FinanceSpace space) {
        createCategory(space, "Зарплата", TransactionType.INCOME, "#2F7D62", "briefcase");
        createCategory(space, "Дополнительный доход", TransactionType.INCOME, "#5B8C85", "sparkles");
        createCategory(space, "Продукты", TransactionType.EXPENSE, "#E58B55", "shopping-basket");
        createCategory(space, "Дом", TransactionType.EXPENSE, "#C56A6A", "house");
        createCategory(space, "Транспорт", TransactionType.EXPENSE, "#6C79A8", "bus");
        createCategory(space, "Здоровье", TransactionType.EXPENSE, "#A65D72", "heart-pulse");
        createCategory(space, "Образование", TransactionType.EXPENSE, "#A27B45", "graduation-cap");
        createCategory(space, "Отдых", TransactionType.EXPENSE, "#8B6A9F", "ticket");
        createCategory(space, "Накопления", TransactionType.EXPENSE, "#3C7C78", "landmark");
        createCategory(space, "Другое", TransactionType.EXPENSE, "#737A80", "shapes");
    }

    private void createCategory(FinanceSpace space, String name, TransactionType type, String color, String icon) {
        Category category = new Category();
        category.setSpace(space);
        category.setName(name);
        category.setType(type);
        category.setColor(color);
        category.setIcon(icon);
        category.setSystem(true);
        categoryRepository.save(category);
    }
}

