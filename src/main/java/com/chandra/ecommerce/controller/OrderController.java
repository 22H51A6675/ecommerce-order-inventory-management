package com.chandra.ecommerce.controller;

import com.chandra.ecommerce.dto.OrderRequest;
import com.chandra.ecommerce.entity.Order;
import com.chandra.ecommerce.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import com.chandra.ecommerce.entity.OrderStatus;
import org.springframework.web.bind.annotation.PatchMapping;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // Place an order
    @PostMapping
    public ResponseEntity<Order> placeOrder(
            @Valid @RequestBody OrderRequest request, JwtAuthenticationToken auth) {

        Order order = orderService.placeOrder(request, Long.valueOf(auth.getName()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(order);
    }

    // Get all orders
    @GetMapping
    public List<Order> getAllOrders(JwtAuthenticationToken auth) {
        return orderService.getAllOrders(customer(auth));
    }

    // Get order by ID
    @GetMapping("/{id}")
    public Order getOrderById(@PathVariable Long id, JwtAuthenticationToken auth) {
        return orderService.getOrderById(id, customer(auth));
    }

    // Cancel order
    @PutMapping("/{id}/cancel")
    public Order cancelOrder(@PathVariable Long id, JwtAuthenticationToken auth) {
        return orderService.cancelOrder(id, customer(auth));
    }

    // A null filter is reserved for administrators.
    private Long customer(JwtAuthenticationToken auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("SCOPE_admin"))
                ? null : Long.valueOf(auth.getName());
    }

    public record Transition(@jakarta.validation.constraints.NotNull OrderStatus status) {}

    @PatchMapping("/{id}/status")
    public Order advance(@PathVariable Long id, @Valid @RequestBody Transition update) {
        return orderService.advance(id, update.status());
    }
}
