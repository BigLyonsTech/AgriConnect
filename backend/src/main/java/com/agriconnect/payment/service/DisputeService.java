package com.agriconnect.payment.service;

import com.agriconnect.auth.entity.Organization;
import com.agriconnect.auth.repository.OrganizationRepository;
import com.agriconnect.common.security.SecurityUtils;
import com.agriconnect.marketplace.entity.Listing;
import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.marketplace.repository.ListingRepository;
import com.agriconnect.marketplace.repository.OrderRepository;
import com.agriconnect.payment.dto.DisputeResponse;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The platform admin's list. It spans all tenants on purpose, so it is guarded by role. */
@Service
public class DisputeService {

    private final OrderRepository orderRepository;
    private final EscrowTransactionRepository escrowRepository;
    private final OrganizationRepository organizationRepository;
    private final ListingRepository listingRepository;

    public DisputeService(OrderRepository orderRepository, EscrowTransactionRepository escrowRepository,
                          OrganizationRepository organizationRepository, ListingRepository listingRepository) {
        this.orderRepository = orderRepository;
        this.escrowRepository = escrowRepository;
        this.organizationRepository = organizationRepository;
        this.listingRepository = listingRepository;
    }

    @Transactional(readOnly = true)
    public List<DisputeResponse> list() {
        SecurityUtils.requireRole("PLATFORM_ADMIN");
        List<Order> orders = orderRepository.findForPlatformAdmin();
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<Long, List<EscrowTransaction>> payments = escrowRepository
                .findByOrderIdInOrderById(orders.stream().map(Order::getId).toList()).stream()
                .collect(Collectors.groupingBy(EscrowTransaction::getOrderId));
        Map<Long, String> organizations = organizationRepository.findAllById(orders.stream()
                        .flatMap(o -> Stream.of(o.getBuyerOrganizationId(), o.getSellerOrganizationId())).distinct().toList())
                .stream().collect(Collectors.toMap(Organization::getId, Organization::getName));
        Map<Long, String> produce = listingRepository.findAllById(orders.stream().map(Order::getListingId).distinct().toList())
                .stream().collect(Collectors.toMap(Listing::getId, Listing::getProduceName));
        return orders.stream().map(o -> toResponse(o, payments.getOrDefault(o.getId(), List.of()), organizations, produce)).toList();
    }

    private static DisputeResponse toResponse(Order order, List<EscrowTransaction> payments,
                                              Map<Long, String> organizations, Map<Long, String> produce) {
        boolean undecided = order.getProblemReportedAt() != null && order.getRefundApprovedAt() == null
                && payments.stream().anyMatch(p -> p.getStatus() == EscrowStatus.HELD)
                && payments.stream().noneMatch(p -> p.getStatus() == EscrowStatus.RELEASED);
        List<EscrowTransaction> failed = payments.stream()
                .filter(p -> p.getStatus() == EscrowStatus.REFUND_FAILED).toList();
        return new DisputeResponse(order.getId(), produce.get(order.getListingId()), order.getTotalAmount(),
                organizations.get(order.getBuyerOrganizationId()), organizations.get(order.getSellerOrganizationId()),
                order.getProblemReportedAt(), order.getProblemDescription(), undecided,
                !failed.isEmpty(), failed.isEmpty() ? null : failed.get(0).getRefundNote(),
                order.getResolvedAt(), order.getResolutionNote(), order.getRefundApprovedAt() != null);
    }
}
