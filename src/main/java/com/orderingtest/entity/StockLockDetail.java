package com.orderingtest.entity;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
@Data
@NoArgsConstructor
public class StockLockDetail {
    private Long id;
    private Long orderId;
    private Long productId;
    private Integer lockNum;
    private Integer lockStatus;
    private Date createTime;


}
