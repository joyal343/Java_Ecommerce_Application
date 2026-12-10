package com.joyal.catalog_service.service;

import com.joyal.catalog_service.dao.CartDao;
import com.joyal.catalog_service.dao.CartItemDao;
import com.joyal.catalog_service.dao.SkuDao;
import com.joyal.catalog_service.dao.UserDao;
import com.joyal.catalog_service.model.Cart;
import com.joyal.catalog_service.model.CartItem;
import com.joyal.catalog_service.model.Sku;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;


@Service
public class CartService {

    private final UserDao userDao;
    private final CartDao cartDao;
    private final CartItemDao cartItemDao;
    private final SkuDao skuDao;
    private final StringRedisTemplate redis;
    private static final Duration CART_TTL = Duration.ofDays(7);

    public CartService(UserDao userDao, CartDao cartDao, CartItemDao cartItemDao, SkuDao skuDao,StringRedisTemplate redis ) {
        this.userDao = userDao;
        this.cartDao = cartDao;
        this.cartItemDao = cartItemDao;
        this.skuDao = skuDao;
        this.redis = redis;
    }

    public Cart createCart(UUID customerId) {
        if (!userDao.existsById(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        }
        return cartDao.save(new Cart(customerId));
    }

    public CartItem addItem(UUID customerId, UUID cartId, UUID skuId) {
        // 1. cart must exist AND belong to this customer
        if (!cartDao.existsByCartIdAndCustomerId(cartId, customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart not found for this customer");
        }

        // 2. sku must exist and be active
        Sku sku = skuDao.findById(skuId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
        if (!sku.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item is not available");
        }

        // 3. no duplicates (unique constraint on cart_id + sku_id backs this up)
        if (cartItemDao.existsByCartIdAndSkuId(cartId, skuId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item already in cart");
        }

        return cartItemDao.save(new CartItem(cartId, skuId));
    }

    public CartItem addItemRedis(@NotNull UUID customerId, @NotNull UUID cartId, @NotNull UUID itemId) {
        String key = "cart:" + customerId + ":" + cartId;

        // Atomically add 1 to this item's quantity (creates the hash/field if missing)
        redis.opsForHash().increment(key, itemId.toString(), 1);

        // Refresh the cart's expiry so abandoned carts clean themselves up
        redis.expire(key, CART_TTL);

        return new CartItem(cartId, itemId);
    }
}