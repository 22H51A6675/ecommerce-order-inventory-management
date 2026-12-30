package com.chandra.ecommerce.repository;

import com.chandra.ecommerce.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    java.util.List<Order> findByOwnerId(Long ownerId);

}