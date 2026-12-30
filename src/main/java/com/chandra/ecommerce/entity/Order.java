package com.chandra.ecommerce.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orderId;

    // Null only for orders created before account support.
    @Column(name = "owner_id")
    private Long ownerId;

    public Long getOwnerId() { return ownerId; }

    @ManyToOne
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Integer quantity;

    @Column(nullable = false, precision = 22, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    public Order() {
    }

    public Order(Long ownerId, Product product,
                 Integer quantity,
                 BigDecimal totalAmount) {

        this.ownerId = ownerId;
        this.product = product;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PLACED;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Product getProduct() {
        return product;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }
}