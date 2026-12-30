package com.chandra.ecommerce.service;

import com.chandra.ecommerce.dto.OrderRequest;
import com.chandra.ecommerce.entity.Order;
import com.chandra.ecommerce.entity.OrderStatus;
import com.chandra.ecommerce.entity.Product;
import com.chandra.ecommerce.exception.BusinessException;
import com.chandra.ecommerce.exception.ResourceNotFoundException;
import com.chandra.ecommerce.repository.OrderRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final EntityManager entityManager;

    public OrderService(OrderRepository orderRepository,
                        EntityManager entityManager) {

        this.orderRepository = orderRepository;
        this.entityManager = entityManager;
    }

    // Place an order
    @Transactional
    public Order placeOrder(OrderRequest request, Long ownerId) {

        // Validate quantity
        if (request.getQuantity() == null ||
                request.getQuantity() <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }

        // Fetch and lock the product
        Product product = entityManager.find(
                Product.class,
                request.getProductId(),
                LockModeType.PESSIMISTIC_WRITE
        );

        // Check whether the product exists
        if (product == null) {

            throw new ResourceNotFoundException(
                    "Product not found with ID: "
                            + request.getProductId());
        }

        // Check stock availability
        if (product.getQuantity() < request.getQuantity()) {

            throw new BusinessException(
                    "Insufficient stock. Available stock: "
                            + product.getQuantity());
        }

        // Calculate total amount
        BigDecimal totalAmount = product.getPrice()
                .multiply(BigDecimal.valueOf(
                        request.getQuantity()));

        // Reduce inventory
        product.setQuantity(
                product.getQuantity() - request.getQuantity()
        );

        // Create order
        Order order = new Order(
                ownerId,
                product,
                request.getQuantity(),
                totalAmount
        );

        // Save order
        entityManager.flush();
        return orderRepository.save(order);
    }

    // Get all orders
    public List<Order> getAllOrders(Long customer) {
        if (customer != null) return orderRepository.findByOwnerId(customer);

        return orderRepository.findAll();
    }

    // Get order by ID
    public Order getOrderById(Long id, Long customer) {

        return orderRepository.findById(id)
                .filter(o -> customer == null || customer.equals(o.getOwnerId()))
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Order not found with ID: " + id));
    }

    // Cancel order
    @Transactional
    public Order cancelOrder(Long id, Long customer) {

        // Fetch and lock the order
        Order order = entityManager.find(
                Order.class,
                id,
                LockModeType.PESSIMISTIC_WRITE
        );

        // Check whether the order exists
        if (order == null || (customer != null && !customer.equals(order.getOwnerId()))) {

            throw new ResourceNotFoundException(
                    "Order not found with ID: " + id);
        }

        // Validate cancellation
        if (order.getStatus() != OrderStatus.PLACED &&
                order.getStatus() != OrderStatus.CONFIRMED) {

            throw new BusinessException(
                    "Order cannot be cancelled. Current status: "
                            + order.getStatus());
        }

        // Fetch and lock the latest product details
        Product product = order.getProduct();

        entityManager.refresh(
                product,
                LockModeType.PESSIMISTIC_WRITE
        );

        // Restore inventory
        product.setQuantity(
                Math.addExact(
                        product.getQuantity(),
                        order.getQuantity()
                )
        );

        // Update order status
        order.setStatus(OrderStatus.CANCELLED);

        // Save updated order
        entityManager.flush();
        return order;
    }

    @Transactional
    public Order advance(Long id, OrderStatus next) {
        Order order = entityManager.find(Order.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (order == null) throw new ResourceNotFoundException("Order not found");
        boolean allowed = switch (order.getStatus()) {
            case PLACED -> next == OrderStatus.CONFIRMED;
            case CONFIRMED -> next == OrderStatus.SHIPPED;
            case SHIPPED -> next == OrderStatus.DELIVERED;
            default -> false;
        };
        if (!allowed) throw new BusinessException("Invalid transition from " + order.getStatus());
        order.setStatus(next);
        return order;
    }
}