package com.joyal.catalog_service.service;

import com.joyal.catalog_service.dao.*;
import com.joyal.catalog_service.model.Cart;
import com.joyal.catalog_service.model.CartItem;
import com.joyal.catalog_service.model.CartLine;
import com.joyal.catalog_service.model.Sku;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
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

    private static final int MAX_QUANTITY = 10;

    private static final RedisScript<Long> ADD_ITEM =
            RedisScript.of(new ClassPathResource("scripts/add_item.lua"), Long.class);
    // -- Test V1 --

    public CartItem addItemRedis_v1(UUID customerId, UUID cartId, UUID skuId) {
        String key = "cart:" + customerId + ":" + cartId;
        String field = skuId.toString();

        // Get the current quantity from Redis (null if the item isn't in the cart yet)
        Object value = redis.opsForHash().get(key, field);
        int currentQuantity = value == null ? 0 : Integer.parseInt(value.toString());
        System.out.println(Thread.currentThread().getName());
        if (currentQuantity >= MAX_QUANTITY) {
            throw new IllegalStateException(
                    "Maximum quantity of " + MAX_QUANTITY + " reached for SKU " + skuId);
        }

        redis.opsForHash().increment(key, field, 1);
        redis.expire(key, CART_TTL);

        return new CartItem(cartId, skuId);
    }

    public CartItem addItemRedis_v2(UUID customerId, UUID cartId, UUID skuId) {
        String key = "cart:" + customerId + ":" + cartId;

        Long qty = redis.execute(ADD_ITEM, List.of(key),
                skuId.toString(),
                String.valueOf(MAX_QUANTITY),
                String.valueOf(CART_TTL.toSeconds()));

        if (qty == -1) {
            throw new IllegalStateException("Quantity limit reached for " + skuId);
        }

        return new CartItem(cartId, skuId);
    }

     // -- Version 1.0 (MVP) --
     public CartItem updateItemRedis_v1(UUID customerId, UUID cartId, UUID skuId, long quantity) {
         String key = "cart:" + customerId + ":" + cartId;

         if (quantity <= 0) {
             // delete k v pair in hashmap where k = 2nd Param
             redis.opsForHash().delete(key, skuId.toString());
         } else {
             // sets Value of hashkey - 2nd param to value of 3rd param
             redis.opsForHash().put(key, skuId.toString(), String.valueOf(quantity));
         }

         return new CartItem(cartId, skuId);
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