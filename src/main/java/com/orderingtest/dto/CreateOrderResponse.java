package com.orderingtest.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
//创建订单响应类
public class CreateOrderResponse {
    //创建订单的响应结果是否成功
    private boolean success;
    private Long orderId;
    private String message;

    //构造函数
    public CreateOrderResponse(boolean success, Long orderId) {
        this.success = success;
        this.orderId = orderId;
    }
    //构造函数
    public CreateOrderResponse(boolean success, Long orderId, String message) {
        this.success = success;
        this.orderId = orderId;
        this.message = message;
    }
}

