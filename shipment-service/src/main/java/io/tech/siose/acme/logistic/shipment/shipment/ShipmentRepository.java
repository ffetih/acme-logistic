package io.tech.siose.acme.logistic.shipment.shipment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.ListCrudRepository;

public interface ShipmentRepository extends ListCrudRepository<Shipment, UUID> {

    boolean existsByOrderId(UUID orderId);

    Optional<Shipment> findByOrderId(UUID orderId);

    List<Shipment> findByDealerCodeOrderByCreatedAtDesc(String dealerCode);
}
