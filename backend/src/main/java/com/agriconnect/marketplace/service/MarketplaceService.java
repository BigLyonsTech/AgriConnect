package com.agriconnect.marketplace.service;

import com.agriconnect.farm.service.FarmService;
import java.math.RoundingMode;
import com.agriconnect.common.exception.NotFoundException;
import com.agriconnect.common.security.SecurityUtils;
import com.agriconnect.marketplace.dto.ListingRequest;
import com.agriconnect.marketplace.dto.ListingResponse;
import com.agriconnect.marketplace.dto.OrderResponse;
import com.agriconnect.marketplace.dto.PlaceOrderRequest;
import com.agriconnect.marketplace.entity.Listing;
import com.agriconnect.marketplace.entity.ListingStatus;
import com.agriconnect.marketplace.entity.Order;
import com.agriconnect.marketplace.entity.OrderStatus;
import com.agriconnect.marketplace.repository.ListingRepository;
import com.agriconnect.marketplace.repository.OrderRepository;
import com.agriconnect.payment.entity.EscrowStatus;
import com.agriconnect.payment.entity.EscrowTransaction;
import com.agriconnect.payment.repository.EscrowTransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MarketplaceService {

    static final BigDecimal MAX_ORDER_TOTAL = new BigDecimal("9999999999.99");

    @Value("${app.escrow.auto-release-days:7}")
    private int autoReleaseDays;

    private final ListingRepository listingRepository;
    private final OrderRepository orderRepository;
    private final EscrowTransactionRepository escrowTransactionRepository;
    private final FarmService farmService;

    public MarketplaceService(ListingRepository listingRepository, OrderRepository orderRepository,
                              EscrowTransactionRepository escrowTransactionRepository,
                              FarmService farmService) {
        this.listingRepository = listingRepository;
        this.orderRepository = orderRepository;
        this.escrowTransactionRepository = escrowTransactionRepository;
        this.farmService = farmService;
    }

    @Transactional
    public ListingResponse createListing(ListingRequest request) {
        SecurityUtils.requireRole("OWNER", "ADMIN", "FARMER");

        if (request.getFarmId() != null) {
            farmService.getOwnedFarm(request.getFarmId());
        }

        Listing listing = new Listing();
        listing.setOrganizationId(SecurityUtils.currentTenantId());
        listing.setFarmId(request.getFarmId());
        listing.setProduceName(request.getProduceName());
        listing.setDescription(request.getDescription());
        listing.setPricePerUnit(request.getPricePerUnit());
        listing.setUnit(request.getUnit());
        listing.setQuantityAvailable(request.getQuantityAvailable());
        listing.setStatus(ListingStatus.ACTIVE);

        return ListingResponse.from(listingRepository.save(listing));
    }

    /** Public marketplace browse - deliberately NOT tenant-scoped. Any authenticated user sees every active listing. */
    public List<ListingResponse> browseActiveListings() {
        return listingRepository.findByStatus(ListingStatus.ACTIVE).stream().map(ListingResponse::from).toList();
    }

    /** "My listings" - the seller's own view, explicitly filtered by organizationId (not the Hibernate filter, since Listing isn't a BaseEntity). */
    public List<ListingResponse> myListings() {
        return listingRepository.findByOrganizationId(SecurityUtils.currentTenantId())
                .stream().map(ListingResponse::from).toList();
    }

    @Transactional
    public void closeListing(Long listingId) {
        Listing listing = getListingForUpdate(listingId);
        requireOwnListing(listing);
        listing.setStatus(ListingStatus.CLOSED);
        listingRepository.save(listing);
    }

    /**
     * Places an order against a listing. This is the core cross-tenant
     * transaction: buyer and seller belong to different organizations, the
     * quantity is validated and deducted, and the listing flips to SOLD_OUT
     * once it hits zero. The listing row is locked for the duration, so two
     * buyers ordering at once cannot both take the last of the stock.
     */
    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        SecurityUtils.requireRole("BUYER");

        Listing listing = getListingForUpdate(request.getListingId());
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new IllegalArgumentException("This listing is no longer active");
        }
        if (listing.getQuantityAvailable().compareTo(request.getQuantity()) < 0) {
            throw new IllegalArgumentException("Not enough quantity available on this listing");
        }
        // total_amount is NUMERIC(12,2); price and quantity each fit, but their product may not.
        BigDecimal total = listing.getPricePerUnit().multiply(request.getQuantity()).setScale(2, RoundingMode.HALF_UP);
        if (total.signum() == 0) {
            throw new IllegalArgumentException("Order total is below ₦0.01. Order a larger quantity.");
        }
        if (total.compareTo(MAX_ORDER_TOTAL) > 0) {
            throw new IllegalArgumentException("Order total cannot exceed " + MAX_ORDER_TOTAL.toPlainString());
        }

        BigDecimal remaining = listing.getQuantityAvailable().subtract(request.getQuantity());
        listing.setQuantityAvailable(remaining);
        if (remaining.compareTo(BigDecimal.ZERO) == 0) {
            listing.setStatus(ListingStatus.SOLD_OUT);
        }
        listingRepository.save(listing);

        Order order = new Order();
        order.setListingId(listing.getId());
        order.setBuyerOrganizationId(SecurityUtils.currentTenantId());
        order.setSellerOrganizationId(listing.getOrganizationId());
        order.setQuantity(request.getQuantity());
        order.setTotalAmount(total);
        order.setStatus(OrderStatus.PENDING_PAYMENT);

        return OrderResponse.from(orderRepository.save(order), null, false, autoReleaseDays);
    }

    /**
     * Cancels an unpaid order and puts its quantity back on the listing. Either
     * side may do it: the buyer changes their mind, or the seller frees stock
     * held by a buyer who never paid. Paid orders would need a refund, so they
     * cannot be cancelled here.
     */
    @Transactional
    public OrderResponse cancelOrder(Long orderId) {
        Order order = getOrderForUpdate(orderId);
        Long tenantId = SecurityUtils.currentTenantId();
        if (!order.getBuyerOrganizationId().equals(tenantId) && !order.getSellerOrganizationId().equals(tenantId)) {
            throw new AccessDeniedException("This order does not belong to your organization");
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalArgumentException("Only orders awaiting payment can be cancelled");
        }

        Listing listing = getListingForUpdate(order.getListingId());
        listing.setQuantityAvailable(listing.getQuantityAvailable().add(order.getQuantity()));
        // A listing the seller closed stays closed.
        if (listing.getStatus() == ListingStatus.SOLD_OUT) {
            listing.setStatus(ListingStatus.ACTIVE);
        }
        listingRepository.save(listing);

        order.setStatus(OrderStatus.CANCELLED);
        return toResponses(List.of(orderRepository.save(order))).get(0);
    }

    /** Buyer's own purchase history. */
    public List<OrderResponse> myOrdersAsBuyer() {
        return toResponses(orderRepository.findByBuyerOrganizationId(SecurityUtils.currentTenantId()));
    }

    /** Seller's view of orders placed against their listings. */
    public List<OrderResponse> ordersAgainstMyListings() {
        return toResponses(orderRepository.findBySellerOrganizationId(SecurityUtils.currentTenantId()));
    }

    @Transactional
    public OrderResponse markFulfilled(Long orderId) {
        SecurityUtils.requireRole("OWNER", "ADMIN", "FARMER");
        Order order = getOrderForUpdate(orderId);
        if (!order.getSellerOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This order does not belong to your organization's listings");
        }
        if (order.getStatus() != OrderStatus.PAID) {
            throw new IllegalArgumentException("Only paid orders can be marked fulfilled");
        }
        order.setStatus(OrderStatus.FULFILLED);
        order.setFulfilledAt(Instant.now());
        return toResponses(List.of(orderRepository.save(order))).get(0);
    }

    public Order getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    /** For callers about to change the order's status or its escrow. */
    public Order getOrderForUpdate(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    /** Adds each order's escrow status, loading all the transactions in one query. */
    private List<OrderResponse> toResponses(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        Map<Long, EscrowStatus> escrowByOrder = new HashMap<>();
        Set<Long> refundFailed = new HashSet<>();
        for (EscrowTransaction t : escrowTransactionRepository.findByOrderIdInOrderById(
                orders.stream().map(Order::getId).toList())) {
            escrowByOrder.merge(t.getOrderId(), t.getStatus(), MarketplaceService::furthestAlong);
            if (t.getStatus() == EscrowStatus.REFUND_FAILED) {
                refundFailed.add(t.getOrderId());
            }
        }
        return orders.stream().map(o -> OrderResponse.from(o, escrowByOrder.get(o.getId()),
                refundFailed.contains(o.getId()), autoReleaseDays)).toList();
    }

    /** With several payment attempts, the one that received money is the one that matters. */
    private static EscrowStatus furthestAlong(EscrowStatus a, EscrowStatus b) {
        for (EscrowStatus s : List.of(EscrowStatus.RELEASED, EscrowStatus.HELD, EscrowStatus.REFUND_FAILED,
                EscrowStatus.REFUND_PENDING, EscrowStatus.REFUNDED)) {
            if (a == s || b == s) {
                return s;
            }
        }
        return b;
    }

    private Listing getListingForUpdate(Long id) {
        return listingRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Listing not found: " + id));
    }

    private void requireOwnListing(Listing listing) {
        if (!listing.getOrganizationId().equals(SecurityUtils.currentTenantId())) {
            throw new AccessDeniedException("This listing does not belong to your organization");
        }
    }
}
