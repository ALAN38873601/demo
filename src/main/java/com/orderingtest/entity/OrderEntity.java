package com.orderingtest.entity;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.sql.Timestamp;
@Data
@NoArgsConstructor
public class OrderEntity {
        //ID
        private Long id;
        private Long userId;
        private Long productId;
        //唯一订单编码
        private String orderNo;
        //下单总数
        private Integer quantity;
        private BigDecimal price;
        private BigDecimal totalPrice;
        private Integer isTimeout;
        private Integer orderStatus;
        private Integer version;
        private Timestamp createdAt;
        private Timestamp updatedAt;
        private Integer isDeleted;

}
