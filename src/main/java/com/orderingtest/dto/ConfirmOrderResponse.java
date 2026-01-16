package com.orderingtest.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
// 订单确认响应类
public class ConfirmOrderResponse {
    // 订单确认结果
    //是否成功
    private boolean success;
    //
    private Long orderId;
    //错误信息
    private String message;

    //构造函数
    public ConfirmOrderResponse(boolean success, Long orderId) {
        this.success = success;
        this.orderId = orderId;
    }
    //构造函数
    public ConfirmOrderResponse(boolean success, Long orderId, String message) {
        this.success = success;
        this.orderId = orderId;
        this.message = message;
    }
}
