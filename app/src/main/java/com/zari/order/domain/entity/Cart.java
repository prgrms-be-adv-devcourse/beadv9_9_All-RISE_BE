package com.zari.order.domain.entity;

import com.zari.common.exception.BusinessException;
import com.zari.order.domain.exception.OrderErrorCode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;


@Entity
@Table(name = "carts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public Cart(Long userId) {
        this.userId = Objects.requireNonNull(userId);
    }

    public CartItem addItem(Long scheduleSeatId, UUID holdId, LocalDateTime holdStartedAt) {
        if (items.stream().anyMatch(item -> item.getScheduleSeatId().equals(scheduleSeatId))) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_DUPLICATED);
        }
        CartItem item = new CartItem(this, scheduleSeatId, holdId, holdStartedAt);
        items.add(item);
        return item;
    }
    public List<CartItem> removeItems(List<Long> cartItemIds) {
        Set<Long> ids = new HashSet<>(cartItemIds);
        List<CartItem> targets = items.stream()
            .filter(item -> ids.contains(item.getId()))
            .toList();
        if (targets.size() != ids.size()) {
            throw new BusinessException(OrderErrorCode.CART_ITEM_NOT_FOUND);
        }
        items.removeAll(targets);
        return targets;
    }
}
