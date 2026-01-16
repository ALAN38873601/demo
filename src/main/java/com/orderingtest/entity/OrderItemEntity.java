package com.orderingtest.entity;

import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
public class OrderItemEntity {
    private Long id;
    private Long orderId;
    private Long productId;
    private int orderNum;
    private BigDecimal price;

}
