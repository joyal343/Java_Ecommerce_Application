package com.joyal.catalog_service.service;

import com.joyal.catalog_service.dao.*;
import com.joyal.catalog_service.model.Cart;
import com.joyal.catalog_service.model.CartItem;
import com.joyal.catalog_service.model.CartLine;
import com.joyal.catalog_service.model.Sku;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;


@Service
public class CartService {

    private final UserDao userDao;
    private final CartDao cartDao;
    private final CartItemDao cartItemDao;
    private final ProductDao productDao;
    private final SkuDao skuDao;
    private final StringRedisTemplate redis;
    private static final Duration CART_TTL = Duration.ofDays(7);

    public CartService(UserDao userDao, CartDao cartDao, CartItemDao cartItemDao, ProductDao productDao, SkuDao skuDao, StringRedisTemplate redis ) {
        this.userDao = userDao;
        this.cartDao = cartDao;
        this.cartItemDao = cartItemDao;
        this.productDao = productDao;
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

    public ArrayList<CartLine> getCartRedis(@NotNull UUID customerId, @NotNull UUID cartId) {
        String key = "cart:" + customerId + ":" + cartId;

        Map<Object, Object> entries = redis.opsForHash().entries(key);

        ArrayList<CartLine> lines = new ArrayList<>();
        for (Map.Entry<Object,Object> entry : entries.entrySet()){
            UUID skuId = UUID.fromString(entry.getKey().toString());
            long quantity = Long.parseLong(entry.getValue().toString());
            BigDecimal price = productDao.findPriceById(skuId);
            lines.add(new CartLine(skuId,quantity,price));
        }

        return lines;
    }
}