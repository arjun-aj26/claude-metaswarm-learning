package com.enterprise.crm.account.service;

import com.enterprise.crm.account.dto.AccountRequest;
import com.enterprise.crm.account.dto.AccountResponse;
import com.enterprise.crm.account.entity.Account;
import com.enterprise.crm.account.mapper.AccountMapper;
import com.enterprise.crm.account.repository.AccountRepository;
import com.enterprise.crm.common.dto.CrmPageRequest;
import com.enterprise.crm.common.exception.CrmDuplicateException;
import com.enterprise.crm.common.exception.CrmNotFoundException;
import com.enterprise.crm.common.exception.CrmOptimisticLockException;
import com.enterprise.crm.common.exception.ErrorCodes;
import com.enterprise.crm.common.observability.CrmMetrics;
import com.enterprise.crm.common.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountMapper     accountMapper;
    private final CrmMetrics        metrics;

    public Page<AccountResponse> listAccounts(CrmPageRequest pageRequest) {
        return accountRepository.findAll(pageRequest.toSpringPageable())
                .map(accountMapper::toResponse);
    }

    public AccountResponse getById(UUID id) {
        return accountMapper.toResponse(findActiveAccount(id));
    }

    @Transactional
    public AccountResponse create(AccountRequest request, Authentication auth) {
        if (accountRepository.existsByNameAndDeletedFalse(request.getName())) {
            throw new CrmDuplicateException("Account", "name", request.getName());
        }

        Account account = accountMapper.toEntity(request);

        UserContext ctx = UserContext.fromAuthentication(auth);
        if (request.getOwnerUserId() == null) {
            account.setOwnerUserId(ctx.userId());
        }

        Account saved = accountRepository.save(account);
        metrics.recordEntityCreated("account");
        log.info("Account created: id={}, name={}", saved.getId(), saved.getName());
        return accountMapper.toResponse(saved);
    }

    @Transactional
    public AccountResponse update(UUID id, AccountRequest request) {
        Account account = findActiveAccount(id);
        accountMapper.updateEntity(request, account);
        try {
            Account saved = accountRepository.save(account);
            return accountMapper.toResponse(saved);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new CrmOptimisticLockException("Account", id);
        }
    }

    @Transactional
    public void delete(UUID id, Authentication auth) {
        Account account = findActiveAccount(id);
        UserContext ctx = UserContext.fromAuthentication(auth);
        account.softDelete(ctx.userId());
        accountRepository.save(account);
        log.info("Account soft-deleted: id={}", id);
    }

    @Transactional
    public AccountResponse transferOwnership(UUID id, UUID newOwnerId) {
        Account account = findActiveAccount(id);
        account.setOwnerUserId(newOwnerId);
        return accountMapper.toResponse(accountRepository.save(account));
    }

    private Account findActiveAccount(UUID id) {
        return accountRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.ACCT_NOT_FOUND, "Account", id));
    }
}
