package fr.coloc.api.receipt;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ReceiptRepository extends JpaRepository<ReceiptEntity, UUID>, JpaSpecificationExecutor<ReceiptEntity> {
}
