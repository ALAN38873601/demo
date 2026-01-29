package com.orderingtest.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class CreateOrderRequest {
    //创建订单请求类
    //用于封装创建订单时的请求参数信息
    //用户ID
    private Long userId;
    //订单项列表
    private List<OrderItem> items;

    @Data
    //订单项类
    public static class OrderItem{
        //订单项类用于封装订单项信息
        private Long productId;
        //商品ID
        private Integer orderNum;
        //商品数量
        //private BigDecimal price;
        //商品价格
    }
}

