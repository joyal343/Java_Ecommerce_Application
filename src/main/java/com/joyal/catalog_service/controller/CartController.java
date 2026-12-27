package com.joyal.catalog_service.controller;

import com.joyal.catalog_service.model.Cart;
import com.joyal.catalog_service.model.CartItem;
import com.joyal.catalog_service.model.CartLine;
import com.joyal.catalog_service.security.AppUser;
import com.joyal.catalog_service.service.CartService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    // ---- request / response DTOs ----
    public record CreateCartRequest(@NotNull UUID customerId) {}

    public record AddItemRequest(@NotNull UUID customerId,
                                 @NotNull UUID cartId,
                                 @NotNull UUID itemId) {}   // itemId = sku id

    public record CartResponse(UUID customerId, UUID cartId) {}

    public record CartItemResponse(UUID cartId, UUID itemId) {}

    // ---- endpoints ----

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse create(@Valid @RequestBody CreateCartRequest request) {
        Cart cart = cartService.createCart(request.customerId());
        return new CartResponse(cart.getCustomerId(), cart.getCartId());
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.OK)
    public CartItemResponse add(@Valid @RequestBody AddItemRequest request) {
        CartItem item = cartService.addItem(request.customerId(), request.cartId(), request.itemId());
        return new CartItemResponse(item.getCartId(), item.getSkuId());
    }

    public record RedisAddItemRequest(@NotNull UUID cartId, @NotNull UUID itemId, long quantity) {}

    @PostMapping("/test/v1/redis/add")
    @ResponseStatus(HttpStatus.OK)
    public CartItemResponse add_redis_test_v1(@AuthenticationPrincipal AppUser user,
                                      @Valid @RequestBody RedisAddItemRequest request) {
        CartItem item = cartService.addItemRedis_v1(user.customerId(), request.cartId(), request.itemId());
        return new CartItemResponse(item.getCartId(), item.getSkuId());
    }

    @PostMapping("/test/v2/redis/add")
    @ResponseStatus(HttpStatus.OK)
    public CartItemResponse add_redis_test_v2(@AuthenticationPrincipal AppUser user,
                                      @Valid @RequestBody RedisAddItemRequest request) {
        CartItem item = cartService.addItemRedis_v2(user.customerId(), request.cartId(), request.itemId());
        return new CartItemResponse(item.getCartId(), item.getSkuId());
    }


    public record CartLineResponse(UUID itemId, long quantity, BigDecimal price, BigDecimal lineTotal) {}

    public record CartProcessedResponse(UUID cartId, List<CartLineResponse> items, BigDecimal total) {}
    // -- Version 1.0 MVP --
    @PostMapping("/v1/redis/update")
    @ResponseStatus(HttpStatus.OK)
    public CartItemResponse update_redis(@AuthenticationPrincipal AppUser user,
                                         @Valid @RequestBody RedisAddItemRequest request) {
        CartItem item = cartService.updateItemRedis_v1(user.customerId(), request.cartId(), request.itemId(),request.quantity());
        return new CartItemResponse(item.getCartId(), item.getSkuId());
    }

    @GetMapping("/v1/redis/get")
    @ResponseStatus(HttpStatus.OK)
    public CartProcessedResponse get_redis(@AuthenticationPrincipal AppUser user,
                                           @RequestHeader("X-Cart-Id") @NotNull UUID cartId) {
        List<CartLine> lines = cartService.getCartRedis(user.customerId(), cartId);

        List<CartLineResponse> items = lines.stream()
                .map(l -> new CartLineResponse(l.itemId(), l.quantity(), l.price(), l.lineTotal()))
                .toList();

        BigDecimal total = lines.stream()
                .map(CartLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartProcessedResponse(cartId, items, total);
    }

}
