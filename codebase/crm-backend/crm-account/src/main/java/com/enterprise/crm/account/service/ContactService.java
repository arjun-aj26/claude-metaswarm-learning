package com.enterprise.crm.account.service;

import com.enterprise.crm.account.dto.ContactRequest;
import com.enterprise.crm.account.dto.ContactResponse;
import com.enterprise.crm.account.entity.Contact;
import com.enterprise.crm.account.mapper.ContactMapper;
import com.enterprise.crm.account.repository.ContactRepository;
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
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ContactService {

    private final ContactRepository contactRepository;
    private final ContactMapper     contactMapper;
    private final CrmMetrics        metrics;

    public Page<ContactResponse> listByAccount(UUID accountId, CrmPageRequest pageRequest) {
        return contactRepository.findByAccountIdAndDeletedFalse(accountId, pageRequest.toSpringPageable())
                .map(contactMapper::toResponse);
    }

    public ContactResponse getById(UUID id) {
        return contactMapper.toResponse(findActiveContact(id));
    }

    @Transactional
    public ContactResponse create(ContactRequest request, Authentication auth) {
        String emailHash = hashEmail(request.getEmail());
        if (emailHash != null && contactRepository.existsByEmailHashAndDeletedFalse(emailHash)) {
            throw new CrmDuplicateException("Contact", "email", request.getEmail());
        }

        Contact contact = contactMapper.toEntity(request);
        contact.setEmailHash(emailHash);

        UserContext ctx = UserContext.fromAuthentication(auth);
        if (request.getOwnerUserId() == null) {
            contact.setOwnerUserId(ctx.userId());
        }

        Contact saved = contactRepository.save(contact);
        metrics.recordEntityCreated("contact");
        log.info("Contact created: id={}, name={}", saved.getId(), saved.getFullName());
        return contactMapper.toResponse(saved);
    }

    @Transactional
    public ContactResponse update(UUID id, ContactRequest request) {
        Contact contact = findActiveContact(id);

        if (StringUtils.hasText(request.getEmail())) {
            String newHash = hashEmail(request.getEmail());
            if (!newHash.equals(contact.getEmailHash())) {
                if (contactRepository.existsByEmailHashAndDeletedFalse(newHash)) {
                    throw new CrmDuplicateException("Contact", "email", request.getEmail());
                }
                contact.setEmailHash(newHash);
            }
        }

        contactMapper.updateEntity(request, contact);
        try {
            return contactMapper.toResponse(contactRepository.save(contact));
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new CrmOptimisticLockException("Contact", id);
        }
    }

    @Transactional
    public void delete(UUID id, Authentication auth) {
        Contact contact = findActiveContact(id);
        UserContext ctx = UserContext.fromAuthentication(auth);
        contact.softDelete(ctx.userId());
        contactRepository.save(contact);
        log.info("Contact soft-deleted: id={}", id);
    }

    private Contact findActiveContact(UUID id) {
        return contactRepository.findByIdNotDeleted(id)
                .orElseThrow(() -> new CrmNotFoundException(ErrorCodes.CONT_NOT_FOUND, "Contact", id));
    }

    private String hashEmail(String email) {
        if (!StringUtils.hasText(email)) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(email.toLowerCase().trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
