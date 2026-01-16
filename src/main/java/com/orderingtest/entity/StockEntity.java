package com.orderingtest.entity;

import lombok.Data;
import lombok.Getter;

import java.sql.Timestamp;

@Data
public class StockEntity {
    private Long id;
    private Long productId;
    private Integer totalStock;
    private Integer availableStock;
    private Integer lockedStock;
    private Integer version;
    private Timestamp createdAt;
    private Timestamp updatedAt;
    private Integer isDeleted;

}
