package com.zari.order.application;

import com.zari.order.application.dto.AddCartItemCommand;
import com.zari.order.application.port.SeatPort;
import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.entity.CartItem;
import com.zari.order.domain.repository.CartRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartServiceTest implements SeatPort, CartRepository {
    private final Clock clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    private final LocalDateTime now = LocalDateTime.now(clock);
    private final CartService service = new CartService(this, this, clock);
    private Cart cart;
    private int occupied;
    private int saves;
    private boolean partial;
    private boolean failRelease;
    private List<HoldKey> released = List.of();

    private final Map<Long, UUID> holdIds = new HashMap<>();

    @Test
    void addAtLimitAndReturnOnlyNewSeats() {
        occupied = 2;
        var added = service.addCartItems(command(10L, 11L));
        check(added.size() == 2 && added.getFirst().cartItemId() == 110L);
        check(added.getFirst().holdExpiresAt().equals(now.plusMinutes(5)));
        check(cart.getItems().getFirst().getHoldStartedAt().equals(now));
        check(cart.getItems().getFirst().getHoldId().equals(holdIds.get(10L)));
    }

    @Test
    void rejectDuplicatesAndEmptyInput() {
        reject(() -> service.addCartItems(command()));
        reject(() -> service.addCartItems(command(10L, 10L)));
        service.addCartItems(command(10L));
        reject(() -> service.addCartItems(command(10L)));
        check(saves == 1);
    }

    @Test
    void rejectOverLimit() {
        occupied = 3;
        reject(() -> service.addCartItems(command(10L, 11L)));
        check(saves == 0);
    }

    @Test
    void rejectPartialHold() {
        partial = true;
        reject(() -> service.addCartItems(command(10L, 11L)));
        check(saves == 0);
    }

    @Test
    void emptyAndOtherMember() {
        check(service.getCart(1L).items().isEmpty());
        service.addCartItems(command(10L));
        check(service.getCart(2L).items().isEmpty());
        reject(() -> service.removeCartItems(2L, List.of(110L)));
        check(released.isEmpty());
    }

    @Test
    void multipleShowsAndExpiryBoundary() {
        service.addCartItems(command(10L));
        service.addCartItems(new AddCartItemCommand(1L, 8L, List.of(11L)));
        var result = service.getCart(1L);
        check(result.items().size() == 2 && result.totalAmount() == 5000);
        check(result.items().getLast().expired());
        check(result.items().getLast().scheduleId() == 8L);
    }

    @Test
    void validateAllBeforeBatchDelete() {
        service.addCartItems(command(10L, 12L, 13L));

        reject(() -> service.removeCartItems(1L, List.of(110L, 999L)));

        check(released.isEmpty() && cart.getItems().size() == 3);

        service.removeCartItems(1L, List.of(110L, 112L));

        check(released.equals(List.of(
            new HoldKey(10L, holdIds.get(10L)),
            new HoldKey(12L, holdIds.get(12L))
        )));

        check(cart.getItems().getFirst().getScheduleSeatId() == 13L);
    }

    @Test
    void releaseErrorStopsDelete() {
        service.addCartItems(command(10L));
        failRelease = true;
        reject(() -> service.removeCartItems(1L, List.of(110L)));
        check(cart.getItems().size() == 1 && saves == 1);
    }

    private AddCartItemCommand command(Long... ids) {
        return new AddCartItemCommand(1L, 7L, List.of(ids));
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void reject(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException expected) {
            return;
        }
        throw new AssertionError("예외가 발생하지 않았습니다.");
    }

    public Optional<Cart> findByUserId(Long user) {
        return Optional.ofNullable(cart).filter(c -> user.equals(c.getUserId()));
    }

    public Cart save(Cart value) {
        saves++;
        cart = value;
        for (var item : cart.getItems()) {
            try {
                var id = CartItem.class.getDeclaredField("id");
                id.setAccessible(true);
                id.set(item, item.getScheduleSeatId() + 100);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }
        return cart;
    }

    public void lockMember(Long user) {}

    public int countOccupied(Long user, Long schedule) {
        return occupied;
    }

    @Override
    public Map<Long, Held> holdAll(Long user, Long schedule, List<Long> ids) {
        Map<Long, Held> result = new HashMap<>();

        for (Long id : ids) {
            UUID holdId = UUID.randomUUID();
            holdIds.put(id, holdId);

            result.put(id, new Held(
                holdId, schedule, user, now,
                now.plusMinutes(5), "A", "VIP", 5000
            ));

            if (partial) break;
        }

        return result;
    }
    public Map<Long, Detail> describe(Long user, List<HoldKey> holds) {
        return Map.of(10L, new Detail(1L, "공연 A", 7L, now.plusDays(2), "A", "VIP",
                5000, now.plusMinutes(5), true),
            11L, new Detail(2L, "공연 B", 8L, now.plusDays(3), "B", "S", 8000, now, true));
    }

    public void releaseMatching(Long user, List<HoldKey> keys) {
        if (failRelease) throw new IllegalStateException("해제 오류");
        released = keys;
    }
}
