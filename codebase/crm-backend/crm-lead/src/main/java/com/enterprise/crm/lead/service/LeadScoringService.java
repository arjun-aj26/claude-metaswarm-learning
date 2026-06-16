package com.enterprise.crm.lead.service;

import com.enterprise.crm.lead.entity.Lead;
import com.enterprise.crm.lead.repository.LeadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Rule-based lead scoring. Weights defined here; replace with ML model or
 * external scoring service by implementing the same interface.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LeadScoringService {

    private final LeadRepository leadRepository;

    @Async
    public void scheduleScoring(UUID leadId) {
        scoreNow(leadId);
    }

    @Transactional
    public void scoreNow(UUID leadId) {
        leadRepository.findById(leadId).ifPresent(lead -> {
            if (lead.isDeleted() || lead.isConverted()) return;

            Map<String, Integer> breakdown = new HashMap<>();
            int total = 0;

            // Company data completeness (max 20)
            if (lead.getCompanyName() != null) { breakdown.put("company_name", 10); total += 10; }
            if (lead.getAnnualRevenue() != null) { breakdown.put("annual_revenue", 5); total += 5; }
            if (lead.getEmployeeCount() != null) { breakdown.put("employee_count", 5); total += 5; }

            // Contact data (max 20)
            if (lead.getEmail() != null) { breakdown.put("email_present", 10); total += 10; }
            if (lead.getPhone() != null) { breakdown.put("phone_present", 10); total += 10; }

            // Engagement: website, UTM, campaign (max 20)
            if (lead.getWebsite() != null) { breakdown.put("website", 5); total += 5; }
            if (lead.getUtmSource() != null) { breakdown.put("utm_tracked", 10); total += 10; }
            if (lead.getCampaignId() != null) { breakdown.put("campaign_linked", 5); total += 5; }

            // Industry fit (max 10)
            if (lead.getIndustryId() != null) { breakdown.put("industry_known", 10); total += 10; }

            // Activity / follow-up (max 15)
            if (lead.getLastContactedAt() != null) { breakdown.put("contacted", 10); total += 10; }
            if (lead.getNextFollowUpAt() != null) { breakdown.put("followup_scheduled", 5); total += 5; }

            // Rating bonus (max 15)
            if ("HOT".equalsIgnoreCase(lead.getRating()))  { breakdown.put("rating_hot",  15); total += 15; }
            else if ("WARM".equalsIgnoreCase(lead.getRating())) { breakdown.put("rating_warm", 8); total += 8; }

            // Cap at 100
            total = Math.min(total, 100);

            lead.setScore(total);
            lead.setScoreBreakdown(Map.copyOf(breakdown));
            lead.setScoreUpdatedAt(Instant.now());
            leadRepository.save(lead);

            log.debug("Lead scored id={} score={}", leadId, total);
        });
    }
}
