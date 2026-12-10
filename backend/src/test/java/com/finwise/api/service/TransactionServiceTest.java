package com.finwise.api.service;

import com.finwise.api.domain.*;
import com.finwise.api.domain.DomainEnums.AccountType;
import com.finwise.api.domain.DomainEnums.SpacePermission;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.TransferRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {
    @Mock TransactionRepository transactionRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock BudgetRepository budgetRepository;
    @Mock AccountService accountService;
    @Mock SpaceAccessService accessService;
    @Mock CurrentUserService currentUserService;
    @Mock NotificationService notificationService;
    @Mock AuditService auditService;

    @Test
    void transferChangesBothBalancesAndCreatesSingleTransferRecord() {
        UUID spaceId = UUID.randomUUID();
        FinanceSpace space = new FinanceSpace();
        space.setId(spaceId);
        User user = new User();
        user.setDisplayName("Владелец");
        SpaceMember member = new SpaceMember();
        member.setSpace(space);
        member.setUser(user);
        member.setPermission(SpacePermission.OWNER);

        Account source = account(space, "Основной", "1000.00");
        Account target = account(space, "Резерв", "200.00");
        when(accessService.requireWrite(spaceId)).thenReturn(member);
        when(currentUserService.current()).thenReturn(user);
        when(accountService.requireInSpace(source.getId(), spaceId)).thenReturn(source);
        when(accountService.requireInSpace(target.getId(), spaceId)).thenReturn(target);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionService service = new TransactionService(transactionRepository, categoryRepository, budgetRepository,
                accountService, accessService, currentUserService, notificationService, auditService);
        service.transfer(spaceId, new TransferRequest(source.getId(), target.getId(), new BigDecimal("250.00"),
                "В резерв", OffsetDateTime.now()));

        assertThat(source.getBalance()).isEqualByComparingTo("750.00");
        assertThat(target.getBalance()).isEqualByComparingTo("450.00");
        verify(transactionRepository).save(any(Transaction.class));
        verify(auditService).record(eq(user), eq(space), eq("TRANSFER_CREATED"), anyString());
    }

    private Account account(FinanceSpace space, String name, String balance) {
        Account account = new Account();
        account.setSpace(space);
        account.setName(name);
        account.setType(AccountType.BANK);
        account.setCurrency("BYN");
        account.setBalance(new BigDecimal(balance));
        account.setInitialBalance(new BigDecimal(balance));
        return account;
    }
}

