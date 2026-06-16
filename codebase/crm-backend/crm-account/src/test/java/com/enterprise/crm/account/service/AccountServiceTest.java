package com.enterprise.crm.account.service;

import com.enterprise.crm.account.dto.AccountRequest;
import com.enterprise.crm.account.dto.AccountResponse;
import com.enterprise.crm.account.entity.Account;
import com.enterprise.crm.account.mapper.AccountMapper;
import com.enterprise.crm.account.repository.AccountRepository;
import com.enterprise.crm.common.exception.CrmDuplicateException;
import com.enterprise.crm.common.exception.CrmNotFoundException;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.CrmPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountService")
class AccountServiceTest {

    @Mock AccountRepository accountRepository;
    @Mock AccountMapper      accountMapper;
    @Mock CrmMetrics         metrics;

    @InjectMocks AccountService accountService;

    private final UUID     accountId = UUID.randomUUID();
    private final UUID     userId    = UUID.randomUUID();
    private final UUID     tenantId  = UUID.randomUUID();
    private Authentication auth;

    @BeforeEach
    void setUp() {
        CrmPrincipal principal = new CrmPrincipal(userId, tenantId, "acme",
                "user@acme.com", Set.of("USER"), Set.of("ACCOUNT_WRITE"), "PROFESSIONAL");
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Nested
    @DisplayName("getById")
    class GetById {

        @Test
        @DisplayName("returns response when account exists and is not deleted")
        void returnsResponseWhenFound() {
            Account account = new Account();
            AccountResponse response = new AccountResponse();

            when(accountRepository.findByIdNotDeleted(accountId)).thenReturn(Optional.of(account));
            when(accountMapper.toResponse(account)).thenReturn(response);

            AccountResponse result = accountService.getById(accountId);

            assertThat(result).isSameAs(response);
        }

        @Test
        @DisplayName("throws CrmNotFoundException when account not found")
        void throwsWhenNotFound() {
            when(accountRepository.findByIdNotDeleted(accountId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> accountService.getById(accountId))
                    .isInstanceOf(CrmNotFoundException.class)
                    .hasMessageContaining("Account");
        }
    }

    @Nested
    @DisplayName("create")
    class Create {

        @Test
        @DisplayName("creates account successfully when name is unique")
        void createsSuccessfully() {
            AccountRequest request = new AccountRequest();
            request.setName("Acme Corp");

            Account account  = new Account();
            Account saved    = new Account();
            AccountResponse response = new AccountResponse();

            when(accountRepository.existsByNameAndDeletedFalse("Acme Corp")).thenReturn(false);
            when(accountMapper.toEntity(request)).thenReturn(account);
            when(accountRepository.save(account)).thenReturn(saved);
            when(accountMapper.toResponse(saved)).thenReturn(response);

            AccountResponse result = accountService.create(request, auth);

            assertThat(result).isSameAs(response);
            verify(metrics).recordEntityCreated("account");
        }

        @Test
        @DisplayName("throws CrmDuplicateException when account name already exists")
        void throwsOnDuplicateName() {
            AccountRequest request = new AccountRequest();
            request.setName("Existing Corp");

            when(accountRepository.existsByNameAndDeletedFalse("Existing Corp")).thenReturn(true);

            assertThatThrownBy(() -> accountService.create(request, auth))
                    .isInstanceOf(CrmDuplicateException.class);

            verify(accountRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("delete")
    class Delete {

        @Test
        @DisplayName("soft deletes account by setting deleted=true")
        void softDeletes() {
            Account account = new Account();
            when(accountRepository.findByIdNotDeleted(accountId)).thenReturn(Optional.of(account));

            accountService.delete(accountId, auth);

            assertThat(account.isDeleted()).isTrue();
            assertThat(account.getDeletedAt()).isNotNull();
            verify(accountRepository).save(account);
        }

        @Test
        @DisplayName("throws CrmNotFoundException when deleting non-existent account")
        void throwsWhenNotFound() {
            when(accountRepository.findByIdNotDeleted(accountId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> accountService.delete(accountId, auth))
                    .isInstanceOf(CrmNotFoundException.class);
        }
    }
}
