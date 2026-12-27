package com.speakit.billing.repository;

import com.speakit.billing.entity.PaymentReceiptAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentReceiptAuditRepository extends JpaRepository<PaymentReceiptAudit, Long> {
}
