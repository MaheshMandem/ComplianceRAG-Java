package com.mahesh.knowledge.service;

import com.mahesh.knowledge.repository.KnowledgeDocumentRepository;
import com.mahesh.knowledge.security.AuthenticatedUser;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class SampleDataSeeder implements CommandLineRunner {

    private final DocumentIngestionService ingestionService;
    private final KnowledgeDocumentRepository documentRepository;

    public SampleDataSeeder(
            DocumentIngestionService ingestionService,
            KnowledgeDocumentRepository documentRepository) {
        this.ingestionService = ingestionService;
        this.documentRepository = documentRepository;
    }

    @Override
    public void run(String... args) {
        if (documentRepository.count() > 0) return;

        AuthenticatedUser bankingUser = new AuthenticatedUser("system-seed", "Seeder", "tenant-banking", "ADMIN");
        ingestionService.ingestText(
                "Corporate Payment Authorization & Cooling Period SOP",
                """
                Corporate digital transaction banking enforces a strict three-tier approval workflow: Checker, Releaser, and Authorizer.
                Every high-value cross-border transfer above 50,000 AED requires dual authorization and passes through SAS Fraud Management System (FMS) scoring prior to rail submission.
                Newly added external beneficiaries are subject to a mandatory 24-hour cooling period under KSA and UAE regulatory mandates before bulk payment execution is permitted.
                Idempotency-Key headers must be supplied on all payment initiation POST requests so client retries return the original state instead of creating duplicate debits.
                """,
                bankingUser
        );

        ingestionService.ingestText(
                "AANI QR & SADAD Payment Rail Compliance Runbook",
                """
                Regional payment rails integrate AANI instant QR settlements in the UAE and SADAD bill-payment aggregation in Saudi Arabia.
                Every outbound message must pass BIC validation, RBI/central bank schema verification, and geolocation audit logging before hitting the gateway.
                Failed rail acknowledgments route to a dead-letter queue for automated T+1 reconciliation and compliance officer review.
                """,
                bankingUser
        );

        AuthenticatedUser engUser = new AuthenticatedUser("system-seed", "Seeder", "tenant-engineering", "ADMIN");
        ingestionService.ingestText(
                "Spring Boot Microservices & Kafka Outbox Architecture Guide",
                """
                All state-changing Java microservices persist domain records and outbox events inside a single ACID database transaction to eliminate dual-write anomalies.
                A scheduled outbox publisher polls unpublished rows and dispatches keyed messages to Apache Kafka topics partitioned by aggregate ID.
                Redis sliding-window rate limiters guard public API gateway endpoints, while Resilience4j circuit breakers isolate downstream timeouts.
                """,
                engUser
        );
    }
}
