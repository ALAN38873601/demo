package com.orderingtest.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
//订单项类
public class OrderItemRequest {
    //
    private Long productId;
    private Integer orderItem;
    private BigDecimal price;
}
